// How a round ends: the last team standing, the early end with /over, a surrender with /die, Extinction's last hex; and the map the next round is hosted on.
package Extinction.round;

import Extinction.Config;
import Extinction.matches.worker.Referee;
import Extinction.shared.PluginLog;
import Extinction.round.TeamManager;
import Extinction.round.HexGrid.HexSlot;
import Extinction.discord.chatlog.ChatLogReporter;
import Extinction.map.EvictRuntimeState;
import Extinction.server.Restart;

import arc.func.Cons;
import arc.util.Log;
import arc.util.Time;
import arc.Events;
import mindustry.Vars;
import mindustry.game.Team;
import mindustry.gen.Call;
import mindustry.gen.Player;
import mindustry.maps.Map;
import mindustry.game.EventType.GameOverEvent;

import java.util.ArrayList;
import java.util.List;

public final class RoundEnd {

    private static final long SURRENDER_UNLOCK_DELAY_MILLIS = 10L * 60L * 1000L;
    private static final float SURRENDER_UNLOCK_DELAY_TICKS = 10f * 60f * 60f;

    private final RoundTime roundTime;
    private final HexGrid hexGrid;
    private final TeamManager teamManager;
    private final Elimination elimination;
    private final Referee referee;

    /**
     * How the last finished round was won, in one sentence. Every victory
     * path writes it just before calling the victory handler; the hub's
     * round-end report reads it there.
     */
    private String lastVictoryDescription = "";
    private final Cons<Team> victoryHandler;

    /**
     * In duel mode: how many personal teams must exist before a victory can be
     * decided. 2 for 1v1/Teams, the participant count for FFA, and effectively
     * infinite for Training/Sandbox so those matches only end through /die.
     */
    private int duelMinimumTeams = 2;

    // On a worker /die has no leader or opening-period gate and /over is off: a match ends by owning every core.
    private final boolean duelWorker = "true".equals(System.getProperty("evict.duelWorker"));

    public RoundEnd(RoundTime roundTime, HexGrid hexGrid, TeamManager teamManager, Elimination elimination, Referee referee, Cons<Team> victoryHandler) {
        this.roundTime = roundTime;
        this.hexGrid = hexGrid;
        this.teamManager = teamManager;
        this.elimination = elimination;
        this.referee = referee;
        this.victoryHandler = victoryHandler;
    }

    public void setDuelMinimumTeams(int duelMinimumTeams) {
        this.duelMinimumTeams = Math.max(1, duelMinimumTeams);
    }

    public void beginRound() {
        long scheduledRoundSerial = roundTime.roundSerial();
        Time.run(SURRENDER_UNLOCK_DELAY_TICKS, () -> announceOpeningPeriodEnded(scheduledRoundSerial));
    }

    // /die on the hub or a match server.
    public void surrender(Player player) {
        if (!roundTime.isRoundActiveForSystems()) {
            player.sendMessage("[scarlet]No active Evict round.[]");
            return;
        }

        // Sandbox /die is owner-only and ends the room; it must not surrender the shared sandbox team.
        if (duelWorker && referee.sandbox.handleDie(player)) {
            return;
        }

        if (!duelWorker) {
            if (!teamManager.isLeader(player)) {
                player.sendMessage("[scarlet]Only your team's original leader can surrender.[]");
                return;
            }

            long remainingMillis = SURRENDER_UNLOCK_DELAY_MILLIS - roundTime.roundRuntimeMillis();
            if (remainingMillis > 0L) {
                player.sendMessage("[scarlet]Your team cannot surrender during the opening 10 minutes.[]");
                return;
            }
        }

        if (!elimination.surrenderTeam(player.team())) {
            player.sendMessage("[scarlet]Your team can no longer surrender right now.[]");
            return;
        }

        // Training has no opponent left to win: the referee ends the session, nothing is recorded.
        if (duelWorker) {
            referee.handleParticipantSurrender(player);
        }
    }

    // /over: anyone may call a decided round; see docs/GAMEPLAY.md "/over" for why.
    public void endEarly(Player player) {
        if (duelWorker) {
            player.sendMessage("[scarlet]/over is not available in duels.[]");
            return;
        }

        if (!roundTime.isRoundActiveForSystems()) {
            player.sendMessage("[scarlet]No active Evict round.[]");
            return;
        }

        Team team = player.team();

        // A personal team asks about itself; Fallen and newcomers ask about whoever qualifies.
        if (team == TeamManager.FALLEN_TEAM || !elimination.isActivePersonalTeam(team.id)) {
            team = eligibleEarlyEndTeam();
            if (team == null) {
                player.sendMessage("[scarlet]No team meets the conditions to end the round early yet.[]");
                return;
            }
        }

        EarlyEndStatus status = earlyEndStatus(team);
        if (!status.eligible()) {
            showEarlyEndProblems(player, status);
            return;
        }

        if (!endRoundEarly(team)) {
            player.sendMessage(
                    "[scarlet]The early round-end conditions changed. Use /over again after checking the remaining requirements.[]"
            );
        }
    }

    private void showEarlyEndProblems(Player player, EarlyEndStatus status) {
        StringBuilder message = new StringBuilder("[scarlet]You cannot end the round early yet.[]");

        if (status.additionalCoresNeededForHalf() > 0) {
            message.append("\n[lightgray]You need ")
                    .append(status.additionalCoresNeededForHalf())
                    .append(" more core");
            if (status.additionalCoresNeededForHalf() != 1) {
                message.append("s");
            }
            message.append(" to control at least 50% of the map.[]");
        }

        if (!status.blockers().isEmpty()) {
            message.append("\n[lightgray]You still need to eliminate:[]");
            for (EarlyEndBlocker blocker : status.blockers()) {
                message.append("\n[lightgray]- []")
                        .append(teamManager.displayTeam(blocker.team()))
                        .append("[lightgray]: destroy ")
                        .append(blocker.remainingCores())
                        .append(" remaining core");
                if (blocker.remainingCores() != 1) {
                    message.append("s");
                }
                message.append(".[]");
            }
        }

        player.sendMessage(message.toString());
    }

    // Ten minutes in: list the active match players (no counts, no mention of /die).
    private void announceOpeningPeriodEnded(long scheduledRoundSerial) {
        if (!roundTime.isRoundActiveForSystems() || scheduledRoundSerial != roundTime.roundSerial()) {
            return;
        }

        String activeMatchPlayers = activeMatchPlayerNamesSummary();
        if (activeMatchPlayers.isBlank()) {
            return;
        }

        Call.sendMessage("[lightgray]Playing: []" + activeMatchPlayers);
    }

    public EarlyEndStatus earlyEndStatus(Team candidate) {
        if (
                candidate == null
                        || candidate == TeamManager.FALLEN_TEAM
                        || candidate == Team.derelict
                        || !elimination.isActivePersonalTeam(candidate.id)
                        || hexGrid.slots.isEmpty()
        ) {
            return new EarlyEndStatus(false, 0, 0, List.of());
        }

        int owned = hexGrid.countOwnedHexes(candidate.id);
        int requiredForHalf = (hexGrid.slots.size() + 1) / 2;
        int additionalNeeded = Math.max(0, requiredForHalf - owned);
        List<EarlyEndBlocker> blockers = new ArrayList<>();

        /*
         * A one-core team is ignored only when it never expanded beyond its
         * original starting core. A previously established enemy must be
         * eliminated completely, even if it has already been reduced back to
         * one remaining core.
         */
        for (int teamId : teamManager.personalTeamCreationOrder) {
            if (
                    teamId == candidate.id
                            || !elimination.isActivePersonalTeam(teamId)
            ) {
                continue;
            }

            int remainingCores = hexGrid.countOwnedHexes(teamId);
            int maximumCores =
                    hexGrid.maximumOwnedHexesByTeamId.getOrDefault(teamId, remainingCores);

            if (maximumCores > 1) {
                blockers.add(
                        new EarlyEndBlocker(
                                Team.get(teamId),
                                remainingCores
                        )
                );
            }
        }

        return new EarlyEndStatus(
                additionalNeeded == 0 && blockers.isEmpty(),
                owned,
                additionalNeeded,
                blockers
        );
    }

    /**
     * The one personal team that could end the round early right now, or
     * {@code null} if none can.
     *
     * <p>This is what lets a player who is not on that team - Fallen, or
     * someone who has not taken a hex yet - call the round with {@code /over}:
     * the conditions are a property of the map, not of who is looking at it.
     *
     * <p>Two eligible teams cannot happen while both need more than half the
     * cores, but if it ever did, nothing here would be entitled to pick the
     * winner - so it declines instead.
     */
    public Team eligibleEarlyEndTeam() {
        Team eligible = null;

        for (int teamId : teamManager.personalTeamCreationOrder) {
            if (!elimination.isActivePersonalTeam(teamId)) {
                continue;
            }

            Team team = Team.get(teamId);

            if (!earlyEndStatus(team).eligible()) {
                continue;
            }

            if (eligible != null) {
                return null;
            }

            eligible = team;
        }

        return eligible;
    }

    public boolean endRoundEarly(Team winner) {
        EarlyEndStatus status = earlyEndStatus(winner);

        if (!roundTime.roundActive || roundTime.resetting || !status.eligible()) {
            return false;
        }

        roundTime.resetting = true;
        roundTime.roundActive = false;
        lastVictoryDescription =
                "Ended the round early with at least 50% of all cores (/over).";

        Call.sendMessage(
                "[accent]"
                        + teamManager.displayTeam(winner)
                        + "'s team[] ended the round early after securing at least "
                        + "50% of all cores with no remaining established enemy team "
                        + "to conquer."
        );

        Log.info(
                "[EvictMapGenerator] Early round end: @ owns @/@ cores and has no remaining established enemy team to conquer.",
                teamManager.displayTeam(winner),
                status.ownedCores(),
                hexGrid.slots.size()
        );

        victoryHandler.get(winner);
        return true;
    }

    public void checkVictory() {
        if (
                !roundTime.roundActive
                        || roundTime.resetting
                        || hexGrid.slots.isEmpty()
        ) {
            return;
        }

        /*
         * In a duel the result can only be decided once every roster team has
         * taken a start core. Otherwise, while only some have joined, ignoring
         * Fallen would make an early joiner an instant "winner". Training and
         * Sandbox set an unreachable minimum so they never end by victory.
         */
        if (elimination.duelMode && teamManager.personalTeamCreationOrder.size() < duelMinimumTeams) {
            return;
        }

        /*
         * Pending captures count as ownership immediately. The delayed Core
         * Shard is only the visible replacement block, not the moment at which
         * the round result is decided.
         */
        Integer winnerTeamId = singleSurvivingOwnerTeamId();

        if (winnerTeamId == null) {
            return;
        }

        /*
         * Fallen owns every neutral core immediately after generation. It may
         * win only after the round has actually started through at least one
         * personal start-core assignment.
         */
        if (winnerTeamId == TeamManager.FALLEN_TEAM_ID && !teamManager.roundActivated) {
            return;
        }

        finishRound(Team.get(winnerTeamId));
    }

    private Integer singleSurvivingOwnerTeamId() {
        Integer winnerTeamId = null;

        for (HexSlot slot : hexGrid.slots) {
            /*
             * Extinction removes hexes logically before their terrain finishes
             * streaming to space. Those removed hexes no longer block victory.
             */
            if (slot.extinct) {
                continue;
            }

            int ownerTeamId = hexGrid.effectiveCoreOwnerTeamId(slot);

            if (ownerTeamId == Team.derelict.id) {
                continue;
            }

            // In a duel, Fallen cores are neutral scenery: they neither block
            // the winner nor count as a survivor.
            if (elimination.duelMode && ownerTeamId == TeamManager.FALLEN_TEAM_ID) {
                continue;
            }

            if (winnerTeamId == null) {
                winnerTeamId = ownerTeamId;
            } else if (winnerTeamId != ownerTeamId) {
                return null;
            }
        }

        return winnerTeamId;
    }

    private void finishRound(Team winner) {
        roundTime.resetting = true;
        roundTime.roundActive = false;
        lastVictoryDescription = "Conquered every remaining hex.";

        String victoryReason = " has conquered every hex and won the round.";

        Call.sendMessage(
                "[accent]" + teamManager.displayTeam(winner) + "[]" + victoryReason
        );

        Log.info(
                "[EvictMapGenerator] Victory: @ won the round@ Starting guarded post-game reset.",
                teamManager.displayTeam(winner),
                "."
        );

        victoryHandler.get(winner);
    }

    /**
     * How the last finished round was won, for outside reporting (the Discord
     * chat log's round-end entry). Set by every victory path right before the
     * victory handler fires, so the handler can read it.
     */
    public String lastVictoryDescription() {
        return lastVictoryDescription;
    }

    public String activeMatchPlayerNamesSummary() {
        List<String> playerNames = new ArrayList<>();

        for (int teamId : teamManager.personalTeamCreationOrder) {
            if (
                    !elimination.isActivePersonalTeam(teamId)
                            || !hexGrid.hasCapturedAnyCore(teamId)
            ) {
                continue;
            }

            playerNames.add(teamManager.displayTeam(Team.get(teamId)));
        }

        return String.join("[lightgray], []", playerNames);
    }

    public void finishExtinction(Team winner) {
        if (
                !roundTime.roundActive
                        || roundTime.resetting
                        || winner == null
                        || winner == Team.derelict
        ) {
            return;
        }

        roundTime.resetting = true;
        roundTime.roundActive = false;
        lastVictoryDescription = winner == TeamManager.FALLEN_TEAM
                ? "No personal team survived Extinction."
                : "Held the center core through Extinction's final phase.";

        if (winner == TeamManager.FALLEN_TEAM) {
            Call.sendMessage(
                    "[scarlet]Fallen[] won EXTINCTION because no active personal team controlled the final center core."
            );

            Log.info(
                    "[EvictMapGenerator] Extinction winner: Fallen. No active personal team controlled the final center core. Starting guarded post-game reset."
            );
        } else {
            Call.sendMessage(
                    "[accent]"
                            + teamManager.displayTeam(winner)
                            + "[] won EXTINCTION by controlling the center core"
                            + " after the 4-minute final hold."
            );

            Log.info(
                    "[EvictMapGenerator] Extinction winner: @. Starting guarded post-game reset.",
                    teamManager.displayTeam(winner)
            );
        }

        victoryHandler.get(winner);
    }

    public void handleRoundVictory(Team winner, EvictRuntimeState runtime, ChatLogReporter chatLogReporter, Restart restart) {
        runtime.nextSeed = runtime.randomSeed();

        Log.info(
                "[EvictMapGenerator] Round winner: team #@. Prepared random seed @ for the next generated round.",
                winner.id,
                runtime.nextSeed
        );

        reportRoundEnd(winner, chatLogReporter);

        Events.fire(new GameOverEvent(winner));

        // Best moment for a queued update restart: the fresh process will
        // generate the next round, so no player loses progress.
        restart.onRoundEnded();
    }

    /**
     * The chat mirror's round-end entry: who won, with whom, how, and how
     * long the round ran. Read here, before the reset tears the round state
     * down.
     */
    private void reportRoundEnd(Team winner, ChatLogReporter chatLogReporter) {
        boolean fallenWon = winner == TeamManager.FALLEN_TEAM;
        String leaderUuid = teamManager.leaderUuidOf(winner);
        StringBuilder members = new StringBuilder();

        if (!fallenWon) {
            for (String uuid : teamManager.playerUuidsForTeam(winner)) {
                if (!members.isEmpty()) {
                    members.append('\n');
                }

                members.append(
                        Extinction.discord.DiscordFormat.playerName(
                                storedPlayerName(uuid)
                        )
                );

                if (uuid.equals(leaderUuid)) {
                    members.append(" 👑");
                }
            }
        }

        chatLogReporter.roundEnded(
                Extinction.discord.DiscordFormat.playerName(
                        teamManager.displayTeam(winner)
                ),
                members.toString(),
                roundTime.roundRuntimeMillis() / 1000L,
                lastVictoryDescription(),
                fallenWon
        );
    }

    /**
     * A round participant's name for the round-end entry: the live name when
     * connected, the admin store's last name otherwise.
     */
    private static String storedPlayerName(String uuid) {
        Player online = Extinction.players.Players.byUuid(uuid);

        if (online != null) {
            return online.name;
        }

        mindustry.net.Administration.PlayerInfo info =
                Vars.netServer == null
                        ? null
                        : Vars.netServer.admins.getInfoOptional(uuid);

        return info == null || info.lastName == null || info.lastName.isBlank()
                ? uuid
                : info.lastName;
    }

    // Hub start-up pins the next round to the Extinction map; with another map in config/maps the
    // server's shuffle would rotate onto it and the round would be generated at that map's size.
    public static void pinNextMap() {
        Map extinction = null;

        for (Map map : Vars.maps.customMaps()) {
            if (isExtinctionMap(map)) {
                extinction = map;
            }
        }

        if (extinction != null) {
            Map pinned = extinction;
            Vars.maps.setMapProvider((mode, previous) -> pinned);
        } else {
            PluginLog.warn("The Extinction map '@' is not in config/maps; the next round follows the server's map shuffle.", Config.duelWorkerMap);
        }
    }

    // The map the hub plays and every match server hosts.
    private static boolean isExtinctionMap(Map map) {
        return map.plainName().replace('_', ' ')
                .equalsIgnoreCase(Config.duelWorkerMap.replace('_', ' '));
    }

    public record EarlyEndStatus(
            boolean eligible,
            int ownedCores,
            int additionalCoresNeededForHalf,
            List<EarlyEndBlocker> blockers
    ) {
    }

    public record EarlyEndBlocker(
            Team team,
            int remainingCores
    ) {
    }
}
