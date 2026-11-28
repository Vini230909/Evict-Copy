// Every finished match: recorded with its counters and ratings, read back for /history, recounted once.
package Extinction.players;

import Extinction.matches.MatchMode;
import Extinction.players.Leaderboard.Elo;

import arc.Core;
import arc.util.Log;
import java.sql.*;
import java.util.*;
import java.util.function.Consumer;

public final class MatchHistory {
    private static final int DEFAULT_ELO = Elo.STARTING_ELO;
    private final PlayerDb db;
    private final Leaderboard leaderboard;

    public MatchHistory(PlayerDb db, Leaderboard leaderboard) {
        this.db = db;
        this.leaderboard = leaderboard;
    }

    public static void createSchema(Statement statement) throws SQLException {
        // History rows retain their original mode, roster names and ratings.
        statement.executeUpdate(
                "CREATE TABLE IF NOT EXISTS duel_matches ("
                        + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                        + "played_at_ms INTEGER NOT NULL,"
                        + "winner_uuid TEXT NOT NULL,"
                        + "winner_name TEXT NOT NULL,"
                        + "loser_uuid TEXT NOT NULL,"
                        + "loser_name TEXT NOT NULL,"
                        + "winner_elo_before INTEGER NOT NULL DEFAULT 0,"
                        + "winner_elo_after INTEGER NOT NULL DEFAULT 0,"
                        + "loser_elo_before INTEGER NOT NULL DEFAULT 0,"
                        + "loser_elo_after INTEGER NOT NULL DEFAULT 0,"
                        + "mode TEXT NOT NULL DEFAULT '1v1',"
                        + "participant_uuids TEXT NOT NULL DEFAULT '',"
                        + "participant_names TEXT NOT NULL DEFAULT ''"
                        + ")"
        );

        addColumnIfMissing(statement, "duel_matches", "outcome TEXT NOT NULL DEFAULT 'decided'");

        // Databases created before the FFA history feature miss the new
        // columns; ALTER fails harmlessly where they already exist.
        addColumnIfMissing(
                statement, "duel_matches",
                "mode TEXT NOT NULL DEFAULT '1v1'"
        );
        addColumnIfMissing(
                statement, "duel_matches",
                "participant_uuids TEXT NOT NULL DEFAULT ''"
        );
        addColumnIfMissing(
                statement, "duel_matches",
                "participant_names TEXT NOT NULL DEFAULT ''"
        );

        statement.executeUpdate(
                "CREATE INDEX IF NOT EXISTS idx_duel_matches_winner "
                        + "ON duel_matches(winner_uuid)"
        );

        statement.executeUpdate(
                "CREATE INDEX IF NOT EXISTS idx_duel_matches_loser "
                        + "ON duel_matches(loser_uuid)"
        );
    }

    private static final int STATS_REPAIR_VERSION = 1;

    public static void repairStatsIfNeeded(PlayerDb db) throws SQLException {
        try (
                Connection connection = db.connectForWrite();
                Statement statement = connection.createStatement()
        ) {
            int version = 0;

            try (ResultSet rows = statement.executeQuery("PRAGMA user_version")) {
                if (rows.next()) {
                    version = rows.getInt(1);
                }
            }

            if (version >= STATS_REPAIR_VERSION) {
                return;
            }

            recountStatsFromHistory(connection);
            statement.executeUpdate(
                    "PRAGMA user_version = " + STATS_REPAIR_VERSION
            );

            Log.info(
                    "[EvictMapGenerator] One-time stats repair done: normal/ranked "
                            + "counters recounted and ELO replayed from match history."
            );
        }
    }

    private static void recountStatsFromHistory(Connection connection)
            throws SQLException {
        record MatchRow(
                long id,
                String mode,
                String winnerUuids,
                String loserUuids,
                String participantUuids
        ) {
        }

        List<MatchRow> matchRows = new ArrayList<>();

        try (
                PreparedStatement select = connection.prepareStatement(
                        "SELECT id, mode, winner_uuid, loser_uuid, "
                                + "participant_uuids FROM duel_matches WHERE outcome <> 'no-contest' "
                                + "ORDER BY played_at_ms, id"
                );
                ResultSet rows = select.executeQuery()
        ) {
            while (rows.next()) {
                matchRows.add(new MatchRow(
                        rows.getLong("id"),
                        rows.getString("mode"),
                        rows.getString("winner_uuid"),
                        rows.getString("loser_uuid"),
                        rows.getString("participant_uuids")
                ));
            }
        }

        boolean autoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);

        try {
            Map<String, StatTally> tallies = new HashMap<>();

            try (
                    PreparedStatement updateRankedRow = connection.prepareStatement(
                            "UPDATE duel_matches SET "
                                    + "winner_elo_before = ?, winner_elo_after = ?, "
                                    + "loser_elo_before = ?, loser_elo_after = ? "
                                    + "WHERE id = ?"
                    )
            ) {
                for (MatchRow row : matchRows) {
                    switch (row.mode()) {
                        case "1v1", "teams" -> {
                            for (String uuid : splitUuids(row.winnerUuids())) {
                                tally(tallies, uuid).normalWins++;
                            }
                            for (String uuid : splitUuids(row.loserUuids())) {
                                tally(tallies, uuid).normalLosses++;
                            }
                        }
                        case "ffa" -> {
                            tally(tallies, row.winnerUuids()).normalWins++;
                            for (String uuid : splitUuids(row.participantUuids())) {
                                if (!uuid.equals(row.winnerUuids())) {
                                    tally(tallies, uuid).normalLosses++;
                                }
                            }
                        }
                        case "ranked" -> {
                            StatTally winner = tally(tallies, row.winnerUuids());
                            StatTally loser = tally(tallies, row.loserUuids());
                            Extinction.players.Leaderboard.Elo.Result result =
                                    Extinction.players.Leaderboard.Elo.apply(winner.elo, loser.elo);

                            winner.rankedWins++;
                            loser.rankedLosses++;
                            winner.elo = result.winnerAfter();
                            loser.elo = result.loserAfter();
                            winner.peakElo =
                                    Math.max(winner.peakElo, winner.elo);
                            loser.peakElo = Math.max(loser.peakElo, loser.elo);

                            updateRankedRow.setInt(1, result.winnerBefore());
                            updateRankedRow.setInt(2, result.winnerAfter());
                            updateRankedRow.setInt(3, result.loserBefore());
                            updateRankedRow.setInt(4, result.loserAfter());
                            updateRankedRow.setLong(5, row.id());
                            updateRankedRow.executeUpdate();
                        }
                        default -> {
                            // Unknown mode: leave the row alone.
                        }
                    }
                }
            }

            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate(
                        "UPDATE players SET "
                                + "normal_wins = 0, normal_losses = 0, "
                                + "normal_matches_played = 0, "
                                + "ranked_wins = 0, ranked_losses = 0, "
                                + "ranked_matches_played = 0, "
                                + "elo = " + DEFAULT_ELO + ", "
                                + "peak_elo = " + DEFAULT_ELO
                );
            }

            try (
                    PreparedStatement updatePlayer = connection.prepareStatement(
                            "UPDATE players SET "
                                    + "normal_wins = ?, normal_losses = ?, "
                                    + "normal_matches_played = ?, "
                                    + "ranked_wins = ?, ranked_losses = ?, "
                                    + "ranked_matches_played = ?, "
                                    + "elo = ?, peak_elo = ? "
                                    + "WHERE uuid = ?"
                    )
            ) {
                for (Map.Entry<String, StatTally> entry : tallies.entrySet()) {
                    StatTally tallied = entry.getValue();

                    updatePlayer.setInt(1, tallied.normalWins);
                    updatePlayer.setInt(2, tallied.normalLosses);
                    updatePlayer.setInt(
                            3, tallied.normalWins + tallied.normalLosses
                    );
                    updatePlayer.setInt(4, tallied.rankedWins);
                    updatePlayer.setInt(5, tallied.rankedLosses);
                    updatePlayer.setInt(
                            6, tallied.rankedWins + tallied.rankedLosses
                    );
                    updatePlayer.setInt(7, tallied.elo);
                    updatePlayer.setInt(8, tallied.peakElo);
                    updatePlayer.setString(9, entry.getKey());
                    updatePlayer.executeUpdate();
                }
            }

            connection.commit();
        } catch (SQLException exception) {
            connection.rollback();
            throw exception;
        } finally {
            connection.setAutoCommit(autoCommit);
        }
    }

    // One player's recounted stats while replaying the match history.
    private static final class StatTally {
        int normalWins;
        int normalLosses;
        int rankedWins;
        int rankedLosses;
        // Peak ELO can never sit below the starting rating - a player who only
        // ever lost still peaked at their starting 1000.
        int elo = DEFAULT_ELO;
        int peakElo = DEFAULT_ELO;
    }

    private static StatTally tally(Map<String, StatTally> tallies, String uuid) {
        return tallies.computeIfAbsent(uuid, ignored -> new StatTally());
    }

    public static List<String> splitUuids(String packed) {
        List<String> uuids = new ArrayList<>();

        if (packed == null || packed.isEmpty()) {
            return uuids;
        }

        for (String uuid : packed.split(",")) {
            if (!uuid.isEmpty()) {
                uuids.add(uuid);
            }
        }

        return uuids;
    }

    private static void addColumnIfMissing(
            Statement statement,
            String table,
            String columnDefinition
    ) {
        try {
            statement.executeUpdate(
                    "ALTER TABLE " + table + " ADD COLUMN " + columnDefinition
            );
        } catch (SQLException ignored) {
            // Column already exists.
        }
    }

    /**
     * Records a finished ranked 1v1: a win for the winner, a loss for the loser,
     * a played match for both, the ELO swing on both profiles (see
     * {@link Leaderboard.Elo}) and one ranked row in the match history carrying the
     * before/after ratings. Called on the hub once a worker reports its result;
     * no-op if either UUID is missing (e.g. the worker could not identify a
     * winner). Only the Ranked mode reaches this path; casual 1v1 goes through
     * {@link #recordCasualDuelResult}.
     */
    public void recordRankedResult(
            String winnerUuid,
            String winnerName,
            String loserUuid,
            String loserName
    ) {
        recordRankedResult(winnerUuid, winnerName, loserUuid, loserName, null);
    }

    /**
     * Same as {@link #recordRankedResult(String, String, String, String)}, but
     * also hands the applied ELO movement (both players' before/after ratings)
     * back on the main thread - the Discord chat log's match-end entry shows
     * it. A null callback is simply not called.
     */
    public void recordRankedResult(
            String winnerUuid,
            String winnerName,
            String loserUuid,
            String loserName,
            Consumer<Extinction.players.Leaderboard.Elo.Result> outcome
    ) {
        if (
                winnerUuid == null
                        || winnerUuid.isEmpty()
                        || loserUuid == null
                        || loserUuid.isEmpty()
        ) {
            return;
        }

        long playedAtMillis = System.currentTimeMillis();

        db.enqueue(() -> {
            Extinction.players.Leaderboard.Elo.Result elo = applyRankedResult(
                    winnerUuid,
                    safeName(winnerName),
                    loserUuid,
                    safeName(loserName),
                    playedAtMillis
            );

            if (outcome != null) {
                deliver(outcome, elo);
            }
        });

        leaderboard.eloChangeListener.run();
    }

    /**
     * Records a finished casual 1v1 as an unranked history entry: one row with
     * win/lose and no ELO, and no ranked counters or rating change touched. The
     * unranked counterpart to {@link #recordRankedResult}, called on the hub
     * once a worker reports a casual 1v1 result.
     */
    public void recordCasualDuelResult(
            String winnerUuid,
            String winnerName,
            String loserUuid,
            String loserName
    ) {
        if (
                winnerUuid == null
                        || winnerUuid.isEmpty()
                        || loserUuid == null
                        || loserUuid.isEmpty()
        ) {
            return;
        }

        long playedAtMillis = System.currentTimeMillis();

        db.enqueue(() -> applyCasualResult(
                winnerUuid,
                safeName(winnerName),
                loserUuid,
                safeName(loserName),
                playedAtMillis
        ));
    }

    /**
     * Records a finished /play FFA: one history row listing every participant
     * plus a normal win for the winner and a normal loss for everyone else.
     * Never touches ranked counters or ELO. Called on the hub once a worker
     * reports an FFA result.
     */
    public void recordFfaMatch(
            String winnerUuid,
            String winnerName,
            List<String> participantUuids,
            List<String> participantNames
    ) {
        if (
                winnerUuid == null
                        || winnerUuid.isEmpty()
                        || participantUuids == null
                        || participantUuids.isEmpty()
        ) {
            return;
        }

        long playedAtMillis = System.currentTimeMillis();
        String safeWinnerName = safeName(winnerName);
        String uuidsPacked = String.join(",", participantUuids);
        String namesPacked = String.join("\n", participantNames);

        db.enqueue(() -> applyFfaResult(
                playedAtMillis,
                winnerUuid,
                safeWinnerName,
                uuidsPacked,
                namesPacked
        ));
    }

    /**
     * Records a finished Teams match: one history row with the two rosters and
     * who won, plus a normal win for every winner and a normal loss for every
     * loser. Never touches ranked counters or ELO. Called on the hub once a
     * worker reports a Teams result.
     */
    public void recordTeamsMatch(
            List<String> winnerUuids,
            String winnerTeamLabel,
            List<String> loserUuids,
            String loserTeamLabel
    ) {
        if (
                winnerUuids == null
                        || winnerUuids.isEmpty()
                        || loserUuids == null
                        || loserUuids.isEmpty()
        ) {
            return;
        }

        long playedAtMillis = System.currentTimeMillis();
        String winnersPacked = String.join(",", winnerUuids);
        String losersPacked = String.join(",", loserUuids);
        String winnerLabel = safeName(winnerTeamLabel);
        String loserLabel = safeName(loserTeamLabel);

        db.enqueue(() -> applyTeamsResult(
                playedAtMillis,
                winnersPacked,
                winnerLabel,
                losersPacked,
                loserLabel
        ));
    }

    private Extinction.players.Leaderboard.Elo.Result applyRankedResult(
            String winnerUuid,
            String winnerName,
            String loserUuid,
            String loserName,
            long playedAtMillis
    ) throws SQLException {
        try (Connection connection = db.connect()) {
            // Read both ratings before either is written, so the calculation
            // uses the pre-match ratings for both players.
            Extinction.players.Leaderboard.Elo.Result elo = Extinction.players.Leaderboard.Elo.apply(
                    Leaderboard.currentElo(connection, winnerUuid),
                    Leaderboard.currentElo(connection, loserUuid)
            );

            updateRankedOutcome(connection, winnerUuid, true);
            updateRankedOutcome(connection, loserUuid, false);
            Leaderboard.writeElo(connection, winnerUuid, elo.winnerAfter());
            Leaderboard.writeElo(connection, loserUuid, elo.loserAfter());
            insertDuelMatch(
                    connection,
                    playedAtMillis,
                    "ranked",
                    winnerUuid,
                    winnerName,
                    loserUuid,
                    loserName,
                    elo.winnerBefore(),
                    elo.winnerAfter(),
                    elo.loserBefore(),
                    elo.loserAfter()
            );

            return elo;
        }
    }

    /**
     * Records a finished casual 1v1: one unranked /history row (win/lose, no
     * ELO) plus the normal win/loss counters - never the ranked counters and
     * no rating change. The casual counterpart to {@link #applyRankedResult}.
     */
    private void applyCasualResult(
            String winnerUuid,
            String winnerName,
            String loserUuid,
            String loserName,
            long playedAtMillis
    ) throws SQLException {
        try (Connection connection = db.connect()) {
            updateOutcome(connection, winnerUuid, true, "normal");
            updateOutcome(connection, loserUuid, false, "normal");
            insertDuelMatch(
                    connection,
                    playedAtMillis,
                    "1v1",
                    winnerUuid,
                    winnerName,
                    loserUuid,
                    loserName,
                    0,
                    0,
                    0,
                    0
            );
        }
    }

    /**
     * Inserts one 1v1-shaped history row. mode is the wire id ("ranked" or
     * "1v1", mirroring {@code MatchMode}); the elo columns carry the rating
     * swing for ranked rows and are passed as 0 for unranked casual rows.
     */
    private void insertDuelMatch(
            Connection connection,
            long playedAtMillis,
            String mode,
            String winnerUuid,
            String winnerName,
            String loserUuid,
            String loserName,
            int winnerEloBefore,
            int winnerEloAfter,
            int loserEloBefore,
            int loserEloAfter
    ) throws SQLException {
        try (
                PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO duel_matches "
                                + "(played_at_ms, winner_uuid, winner_name, "
                                + "loser_uuid, loser_name, mode, "
                                + "winner_elo_before, winner_elo_after, "
                                + "loser_elo_before, loser_elo_after) "
                                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)"
                )
        ) {
            statement.setLong(1, playedAtMillis);
            statement.setString(2, winnerUuid);
            statement.setString(3, winnerName);
            statement.setString(4, loserUuid);
            statement.setString(5, loserName);
            statement.setString(6, mode);
            statement.setInt(7, winnerEloBefore);
            statement.setInt(8, winnerEloAfter);
            statement.setInt(9, loserEloBefore);
            statement.setInt(10, loserEloAfter);
            statement.executeUpdate();
        }
    }

    /**
     * Applies a finished /play FFA on the writer thread: normal win for the
     * winner, normal loss for every other participant, one history row.
     */
    private void applyFfaResult(
            long playedAtMillis,
            String winnerUuid,
            String winnerName,
            String participantUuidsPacked,
            String participantNamesPacked
    ) throws SQLException {
        try (Connection connection = db.connect()) {
            updateOutcome(connection, winnerUuid, true, "normal");

            for (String uuid : Extinction.players.MatchHistory.splitUuids(participantUuidsPacked)) {
                if (!uuid.equals(winnerUuid)) {
                    updateOutcome(connection, uuid, false, "normal");
                }
            }

            insertFfaMatch(
                    connection,
                    playedAtMillis,
                    winnerUuid,
                    winnerName,
                    participantUuidsPacked,
                    participantNamesPacked
            );
        }
    }

    private void insertFfaMatch(
            Connection connection,
            long playedAtMillis,
            String winnerUuid,
            String winnerName,
            String participantUuidsPacked,
            String participantNamesPacked
    ) throws SQLException {
        try (
                PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO duel_matches "
                                + "(played_at_ms, winner_uuid, winner_name, "
                                + "loser_uuid, loser_name, mode, "
                                + "participant_uuids, participant_names) "
                                + "VALUES (?, ?, ?, '', '', 'ffa', ?, ?)"
                )
        ) {
            statement.setLong(1, playedAtMillis);
            statement.setString(2, winnerUuid);
            statement.setString(3, winnerName);
            statement.setString(4, participantUuidsPacked);
            statement.setString(5, participantNamesPacked);
            statement.executeUpdate();
        }
    }

    /**
     * Applies a finished Teams match on the writer thread: normal win for
     * every winning-roster player, normal loss for every losing-roster
     * player, one history row.
     */
    private void applyTeamsResult(
            long playedAtMillis,
            String winnerUuidsPacked,
            String winnerTeamLabel,
            String loserUuidsPacked,
            String loserTeamLabel
    ) throws SQLException {
        try (Connection connection = db.connect()) {
            for (String uuid : Extinction.players.MatchHistory.splitUuids(winnerUuidsPacked)) {
                updateOutcome(connection, uuid, true, "normal");
            }

            for (String uuid : Extinction.players.MatchHistory.splitUuids(loserUuidsPacked)) {
                updateOutcome(connection, uuid, false, "normal");
            }

            insertTeamsMatch(
                    connection,
                    playedAtMillis,
                    winnerUuidsPacked,
                    winnerTeamLabel,
                    loserUuidsPacked,
                    loserTeamLabel
            );
        }
    }

    /**
     * Teams rows pack the whole winning/losing rosters into the winner/loser
     * uuid columns (comma-joined) so /history can tell which side the picked
     * player was on; the name columns hold the ready-made team labels.
     */
    private void insertTeamsMatch(
            Connection connection,
            long playedAtMillis,
            String winnerUuidsPacked,
            String winnerTeamLabel,
            String loserUuidsPacked,
            String loserTeamLabel
    ) throws SQLException {
        try (
                PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO duel_matches "
                                + "(played_at_ms, winner_uuid, winner_name, "
                                + "loser_uuid, loser_name, mode, "
                                + "participant_uuids, participant_names) "
                                + "VALUES (?, ?, ?, ?, ?, 'teams', ?, ?)"
                )
        ) {
            statement.setLong(1, playedAtMillis);
            statement.setString(2, winnerUuidsPacked);
            statement.setString(3, winnerTeamLabel);
            statement.setString(4, loserUuidsPacked);
            statement.setString(5, loserTeamLabel);
            statement.setString(
                    6,
                    winnerUuidsPacked + "," + loserUuidsPacked
            );
            statement.setString(
                    7,
                    winnerTeamLabel + "\n" + loserTeamLabel
            );
            statement.executeUpdate();
        }
    }

    private static String safeName(String name) {
        return name == null || name.isBlank() ? "?" : name;
    }

    private void updateRankedOutcome(
            Connection connection,
            String uuid,
            boolean won
    ) throws SQLException {
        updateOutcome(connection, uuid, won, "ranked");
    }

    /**
     * Bumps one player's win-or-loss and matches-played counters for one
     * counter set: "ranked" (rated matches only) or "normal" (casual 1v1).
     */
    private void updateOutcome(
            Connection connection,
            String uuid,
            boolean won,
            String counterPrefix
    ) throws SQLException {
        String wins = counterPrefix + "_wins";
        String losses = counterPrefix + "_losses";
        String played = counterPrefix + "_matches_played";

        try (
                PreparedStatement statement = connection.prepareStatement(
                        "UPDATE players SET "
                                + (won ? wins + " = " + wins + " + 1, "
                                : losses + " = " + losses + " + 1, ")
                                + played + " = " + played + " + 1 "
                                + "WHERE uuid = ?"
                )
        ) {
            statement.setString(1, uuid);
            statement.executeUpdate();
        }
    }

    // No contest writes history only; on a match server connectForWrite() is null and nothing is opened.
    public void recordNoContest(MatchMode mode, List<String> uuids, List<String> names) {
        if (mode.solo() || uuids.isEmpty()) return;
        long playedAt = System.currentTimeMillis();
        String packedUuids = String.join(",", uuids), packedNames = String.join("\n", names);
        db.enqueue(() -> {
            try (Connection connection = db.connectForWrite()) {
                if (connection == null) return;
                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO duel_matches (played_at_ms, mode, outcome, winner_uuid, winner_name, "
                        + "loser_uuid, loser_name, participant_uuids, participant_names) "
                        + "VALUES (?, ?, 'no-contest', '', '', '', '', ?, ?)")) {
                    statement.setLong(1, playedAt);
                    statement.setString(2, mode.id());
                    statement.setString(3, packedUuids);
                    statement.setString(4, packedNames);
                    statement.executeUpdate();
                }
            }
        });
    }

    public void findDuelHistory(
            String uuid,
            Consumer<List<DuelMatch>> callback
    ) {
        db.enqueue(() -> deliver(callback, loadDuelHistory(uuid)));
    }

    private List<DuelMatch> loadDuelHistory(String uuid) throws SQLException {
        List<DuelMatch> result = new ArrayList<>();

        // UUIDs are fixed-length base64 without commas, so instr() matches a whole element.
        try (
                Connection connection = db.connect();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT played_at_ms, winner_uuid, winner_name, "
                                + "loser_uuid, loser_name, mode, outcome, "
                                + "participant_names, "
                                + "winner_elo_before, winner_elo_after, "
                                + "loser_elo_before, loser_elo_after "
                                + "FROM duel_matches "
                                + "WHERE winner_uuid = ? OR loser_uuid = ? "
                                + "OR instr(participant_uuids, ?) > 0 "
                                + "ORDER BY played_at_ms DESC"
                )
        ) {
            statement.setString(1, uuid);
            statement.setString(2, uuid);
            statement.setString(3, uuid);

            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    result.add(new DuelMatch(
                            rows.getLong("played_at_ms"),
                            rows.getString("winner_uuid"),
                            rows.getString("winner_name"),
                            rows.getString("loser_uuid"),
                            rows.getString("loser_name"),
                            rows.getString("mode"),
                            rows.getString("outcome"),
                            rows.getString("participant_names"),
                            rows.getInt("winner_elo_before"),
                            rows.getInt("winner_elo_after"),
                            rows.getInt("loser_elo_before"),
                            rows.getInt("loser_elo_after")
                    ));
                }
            }
        }

        return result;
    }

    private <T> void deliver(Consumer<T> callback, T value) {
        if (Core.app == null) {
            callback.accept(value);
            return;
        }

        Core.app.post(() -> callback.accept(value));
    }

    public record DuelMatch(
            long playedAtMillis,
            String winnerUuid,
            String winnerName,
            String loserUuid,
            String loserName,
            String mode,
            String outcome,
            String participantNamesPacked,
            int winnerEloBefore,
            int winnerEloAfter,
            int loserEloBefore,
            int loserEloAfter
    ) {
    }
}
