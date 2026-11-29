// Player counts on the hub: one log line a minute, and the count the server list shows.
package Extinction.server;

import Extinction.matches.Matches;
import Extinction.shared.PluginLog;

import arc.util.Time;
import arc.Core;
import mindustry.gen.Groups;

public final class Metrics {

    private static final long INTERVAL_MS = 60_000L;
    // How often the count for the server list is worked out anew. That call is also the status poll that
    // brings worker chat, playtime and ban requests across, so this paces them too.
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

    // The player count the server list shows: the hub plus every match server. It runs from the update
    // trigger, not from a Time.run chain: such a chain dies on every map reload.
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
