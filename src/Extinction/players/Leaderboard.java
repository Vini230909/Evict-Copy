// /top: the ranked ELO ladder, read from the player DB.
package Extinction.players;

import Extinction.shared.Text;
import Extinction.players.PlayerDataManager;

import mindustry.gen.Player;

public final class Leaderboard {

    public static final int DEFAULT_COUNT = 10;
    private static final int MAX_COUNT = 25;

    private final PlayerDataManager playerData;

    public Leaderboard(PlayerDataManager playerData) {
        this.playerData = playerData;
    }

    // Sends the top `requested` players (clamped to 1-25) to the viewer.
    public void show(Player viewer, int requested) {
        int limit = Math.max(1, Math.min(requested, MAX_COUNT));

        playerData.topRankedByElo(limit, rows -> {
            if (rows.isEmpty()) {
                viewer.sendMessage(Text.of().accent("No 1v1 matches have been played yet.").str());
                return;
            }

            Text out = Text.of().gold("=== 1v1 Leaderboard (Top " + rows.size() + ") ===");
            int rank = 1;
            for (PlayerDataManager.PlayerInfo info : rows) {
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

    // Elo rating math for ranked matches: pure arithmetic, no state; PlayerDataManager stores the results.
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
