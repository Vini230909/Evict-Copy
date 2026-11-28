// The ranked ladder: the rating math, the stored ratings, and /top.
package Extinction.players;

import Extinction.shared.Text;

import mindustry.gen.Player;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class Leaderboard {

    public static final int DEFAULT_COUNT = 10;
    private static final int MAX_COUNT = 25;

    private final PlayerDb db;
    private final StoredPlayers storedPlayers;

    /** Fired on the caller's thread whenever a stored rating changes. */
    volatile Runnable eloChangeListener = () -> {
    };

    public Leaderboard(PlayerDb db, StoredPlayers storedPlayers) {
        this.db = db;
        this.storedPlayers = storedPlayers;
    }

    // Sends the top `requested` players (clamped to 1-25) to the viewer.
    public void show(Player viewer, int requested) {
        int limit = Math.max(1, Math.min(requested, MAX_COUNT));

        topRankedByElo(limit, rows -> {
            if (rows.isEmpty()) {
                viewer.sendMessage(Text.of().accent("No 1v1 matches have been played yet.").str());
                return;
            }

            Text out = Text.of().gold("=== 1v1 Leaderboard (Top " + rows.size() + ") ===");
            int rank = 1;
            for (StoredPlayers.PlayerInfo info : rows) {
                out.add("\n")
                        .lightGray(medal(rank) + " ")
                        .white(info.lastName())
                        .add("  ")
                        .accent(info.elo()).lightGray(" ELO  ")
                        .green(info.rankedWins() + "W")
                        .lightGray("/")
                        .scarlet(info.rankedLosses() + "L");
                rank++;
            }

            viewer.sendMessage(out.str());
        });
    }

    private static String medal(int rank) {
        switch (rank) {
            case 1: return "[gold]1.[]";
            case 2: return "[lightgray]2.[]";
            case 3: return "[orange]3.[]";
            default: return rank + ".";
        }
    }

    /**
     * The top ranked players by ELO (only those who have played a ranked match),
     * highest first, for the /top command. Delivered on the main thread.
     */
    public void topRankedByElo(
            int limit,
            Consumer<List<StoredPlayers.PlayerInfo>> callback
    ) {
        db.enqueue(() -> db.deliver(callback, loadTopRankedByElo(limit)));
    }

    /**
     * Overwrites a stored player's current ELO (peak ELO is only ever raised, so
     * a manual correction never lowers the historical peak). Console admin tool.
     * The callback reports whether a stored row was actually changed - false
     * means no player with that exact UUID exists yet.
     */
    public void setElo(String uuid, int newElo, Consumer<Boolean> callback) {
        if (db.readOnly() || uuid == null || uuid.isBlank()) {
            db.deliver(callback, false);
            return;
        }

        String trimmedUuid = uuid.trim();
        int clampedElo = Math.max(0, newElo);

        db.enqueue(() -> {
            try (Connection connection = db.connect()) {
                db.deliver(callback, writeElo(connection, trimmedUuid, clampedElo) > 0);
            }
        });

        eloChangeListener.run();
    }

    /**
     * The stored current ELO for a UUID, or {@link Elo#STARTING_ELO}
     * if the player has no row yet (they are treated as an unrated newcomer).
     */
    static int currentElo(Connection connection, String uuid)
            throws SQLException {
        try (
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT elo FROM players WHERE uuid = ?"
                )
        ) {
            statement.setString(1, uuid);

            try (ResultSet rows = statement.executeQuery()) {
                if (rows.next()) {
                    return rows.getInt("elo");
                }
            }
        }

        return Extinction.players.Leaderboard.Elo.STARTING_ELO;
    }

    /**
     * Sets a player's current ELO and raises their peak ELO to match if the new
     * rating is a new high. Returns the number of rows changed (0 if no such
     * player is stored). Shared by ranked results and the console override.
     */
    static int writeElo(
            Connection connection,
            String uuid,
            int newElo
    ) throws SQLException {
        try (
                PreparedStatement statement = connection.prepareStatement(
                        "UPDATE players SET "
                                + "elo = ?, "
                                + "peak_elo = MAX(peak_elo, ?) "
                                + "WHERE uuid = ?"
                )
        ) {
            statement.setInt(1, newElo);
            statement.setInt(2, newElo);
            statement.setString(3, uuid);
            return statement.executeUpdate();
        }
    }

    private List<StoredPlayers.PlayerInfo> loadTopRankedByElo(int limit) throws SQLException {
        int clamped = Math.max(1, Math.min(limit, 100));
        List<StoredPlayers.PlayerInfo> result = new ArrayList<>();

        try (
                Connection connection = db.connect();
                PreparedStatement statement = connection.prepareStatement(
                        "SELECT * FROM players WHERE ranked_matches_played > 0 "
                                + "ORDER BY elo DESC, ranked_wins DESC LIMIT ?"
                )
        ) {
            statement.setInt(1, clamped);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    result.add(storedPlayers.playerInfo(connection, rows));
                }
            }
        }

        return result;
    }

    /**
     * Registers a callback for every stored rating change (a ranked result or a
     * manual {@code elo}). The Discord ladder uses it to drop its cache
     * instead of showing pre-match ratings until its slow refresh comes round.
     */
    public void setEloChangeListener(Runnable listener) {
        eloChangeListener = listener == null ? () -> {
        } : listener;
    }

    // Elo rating math for ranked matches: pure arithmetic, no state; MatchHistory stores the results.
    public static final class Elo {

        // Rating a player is assumed to have before their first ranked match.
        public static final int STARTING_ELO = 1000;

        // The most points one match can move a rating; the classic chess K (an even win is +16).
        private static final double K_FACTOR = 32.0;

        private Elo() {
        }

        // Chance on the standard 400-point logistic curve that `rating` beats `opponentRating`.
        public static double expectedScore(int rating, int opponentRating) {
            return 1.0 / (1.0 + Math.pow(10.0, (opponentRating - rating) / 400.0));
        }

        // Both players' new ratings after a decisive ranked match; ratings never fall below zero.
        public static Result apply(int winnerRating, int loserRating) {
            int winnerAfter = shifted(winnerRating, 1.0, expectedScore(winnerRating, loserRating));
            int loserAfter = shifted(loserRating, 0.0, expectedScore(loserRating, winnerRating));

            return new Result(winnerRating, winnerAfter, loserRating, loserAfter);
        }

        private static int shifted(int rating, double actualScore, double expected) {
            int updated = (int) Math.round(rating + K_FACTOR * (actualScore - expected));
            return Math.max(0, updated);
        }

        // Before/after ratings for both players, so the exact swing can be stored and shown in /history.
        public record Result(int winnerBefore, int winnerAfter, int loserBefore, int loserAfter) {
            public int winnerDelta() {
                return winnerAfter - winnerBefore;
            }

            public int loserDelta() {
                return loserAfter - loserBefore;
            }
        }
    }
}
