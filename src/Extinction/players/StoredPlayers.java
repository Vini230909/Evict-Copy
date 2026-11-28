// A stored player, found by name or UUID: playtime, results and rating as one PlayerInfo.
package Extinction.players;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class StoredPlayers {

    private final PlayerDb db;
    private final Playtime playtime;

    public StoredPlayers(PlayerDb db, Playtime playtime) {
        this.db = db;
        this.playtime = playtime;
    }

    public void searchPlayerInfo(
            String query,
            Consumer<List<PlayerInfo>> callback
    ) {
        db.enqueue(() -> db.deliver(callback, searchPlayerInfo(query)));
    }

    /**
     * The stored player with this exact UUID, or null if none is stored yet.
     * Used by /info once a player has been picked from the online list.
     */
    public void findPlayerInfoByUuid(
            String uuid,
            Consumer<PlayerInfo> callback
    ) {
        db.enqueue(() -> db.deliver(callback, loadPlayerInfoByUuid(uuid)));
    }

    private List<PlayerInfo> searchPlayerInfo(String query)
            throws SQLException {
        List<PlayerInfo> result = new ArrayList<>();
        String trimmedQuery = query == null ? "" : query.trim();

        if (trimmedQuery.isEmpty()) {
            try (
                    Connection connection = db.connect();
                    PreparedStatement statement = connection.prepareStatement(
                            "SELECT * FROM players ORDER BY last_seen_ms DESC"
                    );
                    ResultSet rows = statement.executeQuery()
            ) {
                while (rows.next()) {
                    result.add(playerInfo(connection, rows));
                }
            }

            return result;
        }

        String likeQuery =
                "%" + trimmedQuery.toLowerCase().replace("\\", "\\\\")
                        .replace("%", "\\%")
                        .replace("_", "\\_") + "%";

        try (Connection connection = db.connect()) {
            result.addAll(
                    searchRows(
                            connection,
                            "SELECT * FROM players "
                                    + "WHERE lower(last_name) LIKE ? ESCAPE '\\' "
                                    + "ORDER BY last_seen_ms DESC",
                            likeQuery
                    )
            );

            if (!result.isEmpty()) {
                return result;
            }

            result.addAll(
                    searchRows(
                            connection,
                            "SELECT * FROM players "
                                    + "WHERE lower(uuid) LIKE ? ESCAPE '\\' "
                                    + "OR EXISTS ("
                                    + "SELECT 1 FROM player_names "
                                    + "WHERE player_names.uuid = players.uuid "
                                    + "AND lower(player_names.name) LIKE ? ESCAPE '\\'"
                                    + ") "
                                    + "ORDER BY last_seen_ms DESC",
                            likeQuery,
                            likeQuery
                    )
            );
        }

        return result;
    }

    private PlayerInfo loadPlayerInfoByUuid(String uuid) throws SQLException {
        if (uuid == null || uuid.isBlank()) {
            return null;
        }

        try (Connection connection = db.connect()) {
            List<PlayerInfo> rows = searchRows(
                    connection,
                    "SELECT * FROM players WHERE uuid = ?",
                    uuid
            );

            return rows.isEmpty() ? null : rows.get(0);
        }
    }

    private List<PlayerInfo> searchRows(
            Connection connection,
            String sql,
            String... parameters
    ) throws SQLException {
        List<PlayerInfo> result = new ArrayList<>();

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int index = 0; index < parameters.length; index++) {
                statement.setString(index + 1, parameters[index]);
            }

            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    result.add(playerInfo(connection, rows));
                }
            }
        }

        return result;
    }

    PlayerInfo playerInfo(
            Connection connection,
            ResultSet result
    ) throws SQLException {
        String uuid = result.getString("uuid");

        /*
          Stored playtime is only flushed at round starts, on leave and on
          shutdown, so an online player's ongoing session has not reached the
          database yet. Add the live unpersisted session time here, otherwise
          /info reports a stale total that never appears to count their current
          play. Offline players have no active session and read straight from
          the database.
         */
        long liveTotalMillis = playtime.liveSessionMillis(uuid);

        return new PlayerInfo(
                uuid,
                result.getString("last_name"),
                playerNames(connection, uuid),
                result.getLong("first_seen_ms"),
                result.getLong("last_seen_ms"),
                result.getLong("total_playtime_ms") + liveTotalMillis,
                result.getInt("ranked_wins"),
                result.getInt("ranked_losses"),
                result.getInt("ranked_matches_played"),
                result.getInt("normal_wins"),
                result.getInt("normal_losses"),
                result.getInt("normal_matches_played"),
                result.getInt("elo"),
                result.getInt("peak_elo")
        );
    }

    private List<String> playerNames(
            Connection connection,
            String uuid
    ) throws SQLException {
        List<String> names = new ArrayList<>();

        try (
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT name FROM player_names "
                                + "WHERE uuid = ? "
                                + "ORDER BY last_seen_ms DESC"
                )
        ) {
            statement.setString(1, uuid);

            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    names.add(rows.getString("name"));
                }
            }
        }

        return names;
    }

    public record PlayerInfo(
            String uuid,
            String lastName,
            List<String> knownNames,
            long firstSeenMillis,
            long lastSeenMillis,
            long totalPlaytimeMillis,
            int rankedWins,
            int rankedLosses,
            int rankedMatchesPlayed,
            int normalWins,
            int normalLosses,
            int normalMatchesPlayed,
            int elo,
            int peakElo
    ) {
    }
}
