// Sessions and playtime: who is connected since when, and what a session writes into a player's row.
package Extinction.players;

import mindustry.gen.Player;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

public final class Playtime {

    private final PlayerDb db;

    private final Map<String, ActiveSession> activeSessionsByUuid =
            new HashMap<>();

    /**
     * Playtime this process has already closed off, per UUID. Only a read-only
     * worker keeps it: the hub persists every finished session immediately,
     * while the worker has to report a running total the hub can diff.
     */
    private final Map<String, Long> processPlaytimeByUuid = new HashMap<>();

    public Playtime(PlayerDb db) {
        this.db = db;

        // At shutdown the open sessions are written before the queue is closed.
        db.beforeShutdown(this::endAllSessions);
    }

    /**
     * Flushes every connected player's session playtime at a round start, so
     * stored totals stay fresh across rounds.
     */
    public void beginRound() {
        synchronized (this) {
            long now = System.currentTimeMillis();
            flushActiveSessions(now);

            for (ActiveSession session : activeSessionsByUuid.values()) {
                session.startedAtMillis = now;
            }
        }
    }

    public void handlePlayerJoin(Player player) {
        if (player == null) {
            return;
        }

        String uuid = player.uuid();
        String name = player.plainName();
        long now = System.currentTimeMillis();

        synchronized (this) {
            activeSessionsByUuid.putIfAbsent(
                    uuid,
                    new ActiveSession(name, now)
            );
        }

        if (db.readOnly()) {
            return;
        }

        db.enqueue(() -> upsertPlayer(uuid, name, now));
    }

    public void handlePlayerLeave(Player player) {
        if (player == null) {
            return;
        }

        synchronized (this) {
            ActiveSession session =
                    activeSessionsByUuid.remove(player.uuid());

            if (session != null) {
                persistSession(
                        player.uuid(),
                        session,
                        System.currentTimeMillis()
                );
            }
        }
    }

    // Shutdown: every open session is written and closed.
    private void endAllSessions() {
        synchronized (this) {
            flushActiveSessions(System.currentTimeMillis());
            activeSessionsByUuid.clear();
        }
    }

    private void flushActiveSessions(long now) {
        for (Map.Entry<String, ActiveSession> entry :
                activeSessionsByUuid.entrySet()) {
            persistSession(entry.getKey(), entry.getValue(), now);
        }
    }

    private void persistSession(
            String uuid,
            ActiveSession session,
            long finishedAtMillis
    ) {
        long playedMillis =
                Math.max(0L, finishedAtMillis - session.startedAtMillis);
        String name = session.lastName;

        session.startedAtMillis = finishedAtMillis;

        if (db.readOnly()) {
            // A worker has no database of its own; the closed-off time stays in
            // memory until the hub has read it out of status.properties.
            processPlaytimeByUuid.merge(uuid, playedMillis, Long::sum);
            return;
        }

        db.enqueue(
                () -> addPlaytime(
                        uuid,
                        name,
                        finishedAtMillis,
                        playedMillis
                )
        );
    }

    private void upsertPlayer(
            String uuid,
            String name,
            long seenAtMillis
    ) throws SQLException {
        try (
                Connection connection = db.connect();
                PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO players "
                                + "(uuid, last_name, first_seen_ms, last_seen_ms) "
                                + "VALUES (?, ?, ?, ?) "
                                + "ON CONFLICT(uuid) DO UPDATE SET "
                                + "last_name = excluded.last_name, "
                                + "last_seen_ms = excluded.last_seen_ms"
                )
        ) {
            statement.setString(1, uuid);
            statement.setString(2, name);
            statement.setLong(3, seenAtMillis);
            statement.setLong(4, seenAtMillis);
            statement.executeUpdate();

            upsertPlayerName(connection, uuid, name, seenAtMillis);
        }
    }

    private void addPlaytime(
            String uuid,
            String name,
            long seenAtMillis,
            long totalMillis
    ) throws SQLException {
        upsertPlayer(uuid, name, seenAtMillis);

        try (
                Connection connection = db.connect();
                PreparedStatement statement = connection.prepareStatement(
                        "UPDATE players SET "
                                + "last_name = ?, "
                                + "last_seen_ms = ?, "
                                + "total_playtime_ms = total_playtime_ms + ? "
                                + "WHERE uuid = ?"
                )
        ) {
            statement.setString(1, name);
            statement.setLong(2, seenAtMillis);
            statement.setLong(3, totalMillis);
            statement.setString(4, uuid);
            statement.executeUpdate();
        }
    }

    /**
     * Adds playtime to an already stored profile without touching its name.
     * Never inserts: a player the hub has no row for cannot have reached a
     * duel worker in the first place.
     */
    private void addPlaytimeOnly(
            String uuid,
            long seenAtMillis,
            long totalMillis
    ) throws SQLException {
        try (
                Connection connection = db.connect();
                PreparedStatement statement = connection.prepareStatement(
                        "UPDATE players SET "
                                + "last_seen_ms = ?, "
                                + "total_playtime_ms = total_playtime_ms + ? "
                                + "WHERE uuid = ?"
                )
        ) {
            statement.setLong(1, seenAtMillis);
            statement.setLong(2, totalMillis);
            statement.setString(3, uuid);
            statement.executeUpdate();
        }
    }

    // What a connected player has played since the last write; 0 for anyone else. Asked by the writer thread.
    long liveSessionMillis(String uuid) {
        long now = System.currentTimeMillis();
        long liveTotalMillis;

        synchronized (this) {
            ActiveSession session = activeSessionsByUuid.get(uuid);

            liveTotalMillis = session == null
                    ? 0L
                    : Math.max(0L, now - session.startedAtMillis);
        }

        return liveTotalMillis;
    }

    private void upsertPlayerName(
            Connection connection,
            String uuid,
            String name,
            long seenAtMillis
    ) throws SQLException {
        try (
                PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO player_names "
                                + "(uuid, name, first_seen_ms, last_seen_ms) "
                                + "VALUES (?, ?, ?, ?) "
                                + "ON CONFLICT(uuid, name) DO UPDATE SET "
                                + "last_seen_ms = excluded.last_seen_ms"
                )
        ) {
            statement.setString(1, uuid);
            statement.setString(2, name);
            statement.setLong(3, seenAtMillis);
            statement.setLong(4, seenAtMillis);
            statement.executeUpdate();
        }
    }

    /**
     * Worker-side running playtime totals per UUID for this process - closed
     * sessions plus the live one - for status.properties. The hub diffs
     * successive snapshots and credits the growth, so a match server's time
     * lands in the same total playtime as lobby time.
     */
    public synchronized Map<String, Long> sessionPlaytimeSnapshot() {
        long now = System.currentTimeMillis();
        Map<String, Long> snapshot = new HashMap<>(processPlaytimeByUuid);

        for (Map.Entry<String, ActiveSession> entry
                : activeSessionsByUuid.entrySet()) {
            snapshot.merge(
                    entry.getKey(),
                    Math.max(0L, now - entry.getValue().startedAtMillis),
                    Long::sum
            );
        }

        return snapshot;
    }

    /**
     * Hub-side: credits playtime a player spent somewhere this process cannot
     * see - i.e. inside a duel worker, reported through its status file. The
     * caller is responsible for only passing the growth since its last credit.
     */
    public void addExternalPlaytime(String uuid, String name, long millis) {
        if (db.readOnly() || uuid == null || uuid.isBlank() || millis <= 0L) {
            return;
        }

        long seenAtMillis = System.currentTimeMillis();

        if (name == null || name.isBlank()) {
            // No name to go with it (a spectator who has already left the
            // worker). Credit the time without overwriting the stored name.
            db.enqueue(() -> addPlaytimeOnly(uuid, seenAtMillis, millis));
            return;
        }

        db.enqueue(() -> addPlaytime(uuid, name, seenAtMillis, millis));
    }

    private static final class ActiveSession {
        String lastName;
        long startedAtMillis;

        ActiveSession(String lastName, long startedAtMillis) {
            this.lastName = lastName;
            this.startedAtMillis = startedAtMillis;
        }
    }
}
