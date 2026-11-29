// The round's clock: which round it is, whether it is running and for how long; /time, console 'round', each player's first-join timer.
package Extinction.round;

import Extinction.shared.Text;
import Extinction.shared.PluginLog;

import mindustry.Vars;
import mindustry.gen.Groups;
import mindustry.gen.Player;

import java.util.HashMap;
import java.util.Map;

public final class RoundTime {

    // When the player first joined this round, plus the paused time back then, so pauses never count for them.
    private record FirstJoin(long joinedAtMillis, long pausedMillisAtJoin) {
    }

    private final Map<String, FirstJoin> firstJoinByPlayerUuid = new HashMap<>();
    boolean roundActive = false;
    boolean resetting = false;
    private long roundSerial = 0L;
    private long roundStartedAtMillis = 0L;

    /**
     * Wall-clock time this round has spent paused. Subtracted from
     * {@link #roundRuntimeMillis()} so a paused game accumulates no round
     * time (/time, the surrender gate, attack and extinction schedules).
     */
    private long roundPausedMillis = 0L;

    /**
     * When the currently running pause began, or 0 while unpaused.
     */
    private long pauseStartedAtMillis = 0L;

    // A new round: the next number, the clock at zero, running. Called before anything asks for the round number.
    public void startRound() {
        roundSerial++;
        roundStartedAtMillis = System.currentTimeMillis();
        roundPausedMillis = 0L;
        pauseStartedAtMillis = 0L;
        resetting = false;
        roundActive = true;
    }

    // Forgets every first-join time and notes whoever is connected as joined now. Runs with the other parts'
    // beginRound, after startRound().
    public void beginRound() {
        firstJoinByPlayerUuid.clear();
        rememberConnectedPlayers();
    }

    public void handlePlayerJoin(Player player) {
        if (player != null) {
            firstJoinByPlayerUuid.putIfAbsent(
                    player.uuid(),
                    new FirstJoin(System.currentTimeMillis(), roundPausedMillis())
            );
        }
    }

    public void rememberConnectedPlayers() {
        long currentMillis = System.currentTimeMillis();
        long pausedMillis = roundPausedMillis();

        Groups.player.each(player -> {
            if (player != null) {
                firstJoinByPlayerUuid.putIfAbsent(player.uuid(), new FirstJoin(currentMillis, pausedMillis));
            }
        });
    }

    // /time: the round's runtime and the player's connected time since first joining this round.
    public Text show(Player player) {
        long currentMillis = System.currentTimeMillis();
        long pausedMillis = roundPausedMillis();
        FirstJoin firstJoin = firstJoinByPlayerUuid.get(player.uuid());

        if (firstJoin == null) {
            firstJoin = fallbackFirstJoin(currentMillis, pausedMillis);
            firstJoinByPlayerUuid.put(player.uuid(), firstJoin);
        }

        String roundTime = !isRoundActiveForSystems()
                ? "not running"
                : formatDuration(roundRuntimeMillis());

        long personalMillis = Math.max(
                0L,
                (currentMillis - firstJoin.joinedAtMillis()) - (pausedMillis - firstJoin.pausedMillisAtJoin())
        );

        return Text.of()
                .accent("Round time: ").white(roundTime)
                .add("\n")
                .accent("Your first-join time: ").white(formatDuration(personalMillis));
    }

    public void logElapsed() {
        PluginLog.info("time = @", roundRuntimeMillis() / 1000);
    }

    // Console 'round time <seconds>': sets the elapsed time.
    public void setElapsed(String seconds) {
        long parsedTime;
        try {
            parsedTime = Long.parseLong(seconds);
        } catch (NumberFormatException e) {
            PluginLog.err("time must be a long");
            return;
        }

        PluginLog.info("setting time to @", parsedTime);
        setElapsedTimeMillis(parsedTime * 1000);
    }

    // Unknown join time: present since round start, whose pause counter was zero back then.
    private FirstJoin fallbackFirstJoin(long currentMillis, long pausedMillis) {
        long roundStartedAtMillis = roundStartedAtMillis();

        if (isRoundActiveForSystems() && roundStartedAtMillis > 0L) {
            return new FirstJoin(roundStartedAtMillis, 0L);
        }

        return new FirstJoin(currentMillis, pausedMillis);
    }

    public long roundSerial() {
        return roundSerial;
    }

    public boolean isRoundActiveForSystems() {
        return roundActive && !resetting;
    }

    public long roundRuntimeMillis() {
        if (roundStartedAtMillis == 0L) {
            return 0L;
        }

        return Math.max(
                0L,
                System.currentTimeMillis()
                        - roundStartedAtMillis
                        - roundPausedMillis()
        );
    }

    /**
     * Track pause transitions. Called on every game update, which Mindustry
     * fires even while the game is paused, so pause and unpause are both
     * observed within a frame.
     */
    public void updatePauseTracking() {
        if (Vars.state.isPaused()) {
            if (pauseStartedAtMillis == 0L) {
                pauseStartedAtMillis = System.currentTimeMillis();
            }
        } else if (pauseStartedAtMillis != 0L) {
            roundPausedMillis +=
                    System.currentTimeMillis() - pauseStartedAtMillis;
            pauseStartedAtMillis = 0L;
        }
    }

    /**
     * Wall-clock milliseconds this round has spent paused, including the
     * currently running pause.
     */
    public long roundPausedMillis() {
        if (pauseStartedAtMillis == 0L) {
            return roundPausedMillis;
        }

        return roundPausedMillis
                + Math.max(
                        0L,
                        System.currentTimeMillis() - pauseStartedAtMillis
                );
    }

    public long roundStartedAtMillis() {
        return roundStartedAtMillis;
    }

    public void setElapsedTimeMillis(long time) {
        long now = System.currentTimeMillis();
        roundStartedAtMillis = now - time;

        // The requested elapsed time is taken literally: past pauses no
        // longer count, and a currently running pause counts from now.
        roundPausedMillis = 0L;
        if (pauseStartedAtMillis != 0L) {
            pauseStartedAtMillis = now;
        }
    }

    // "1h 2m 3s"; hours and minutes only once they are non-zero.
    public static String formatDuration(long durationMillis) {
        long totalSeconds = Math.max(0L, durationMillis / 1000L);
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;

        StringBuilder result = new StringBuilder();

        if (hours > 0L) {
            result.append(hours).append("h ");
        }

        if (hours > 0L || minutes > 0L) {
            result.append(minutes).append("m ");
        }

        result.append(seconds).append("s");
        return result.toString();
    }
}
