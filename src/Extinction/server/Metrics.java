// Player counts on the hub: one log line a minute, and the count the server list shows.
package Extinction.server;

import Extinction.matches.Matches;
import Extinction.shared.PluginLog;

import arc.util.Time;
import arc.Core;
import mindustry.gen.Groups;

public final class Metrics {

    private static final long INTERVAL_MS = 60_000L;
    // Worker chat, playtime and ban requests share this background status poll.
    private static final long ADVERTISED_COUNT_REFRESH_MILLIS = 1000L;

    private final Matches matches;

    private long lastReportMillis;
    private int advertisedPlayerCount = -1;
    private long advertisedPlayerCountRefreshedAtMillis = 0L;

    public Metrics(Matches matches) {
        this.matches = matches;
    }

    // Called every frame from the hub's update loop; the wall-clock gate keeps the cost negligible.
    public void update() {
        if (Time.timeSinceMillis(lastReportMillis) < INTERVAL_MS) {
            return;
        }
        lastReportMillis = Time.millis();

        int hub = Groups.player.size();
        int inMatches = matches.connectedMatchPlayers();

        PluginLog.info(
                "metrics hubPlayers=@ duelPlayers=@ totalPlayers=@ activeMatches=@",
                hub, inMatches, hub + inMatches, matches.activeMatches().size()
        );
    }

    /**
     * Keeps the hub's advertised player count in sync with the FFA hub plus the
     * players in every duel worker. Mindustry's server ping reports the
     * "totalPlayers" setting, falling back to the live hub count, so folding the
     * duel players in makes the multiplayer menu show everyone online.
     *
     * <p>Driven from the persistent {@link Trigger#update} hook rather than a
     * self-rescheduling {@link Time#run} chain: {@code Logic.reset()} calls
     * {@code Time.clear()} on every map/round reload, which would silently
     * destroy such a chain and freeze the count at its last (hub-only) value.
     * The wall-clock throttle keeps the per-frame work cheap.
     */
    public void refreshAdvertisedPlayerCount() {
        if (Time.timeSinceMillis(advertisedPlayerCountRefreshedAtMillis)
                < ADVERTISED_COUNT_REFRESH_MILLIS) {
            return;
        }

        advertisedPlayerCountRefreshedAtMillis = Time.millis();

        int total =
                Groups.player.size() + matches.connectedMatchPlayers();

        if (total != advertisedPlayerCount) {
            advertisedPlayerCount = total;
            Core.settings.put("totalPlayers", total);
        }
    }
}
