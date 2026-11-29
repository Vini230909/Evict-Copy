// A team is out: it lost its last core, surrendered, or Extinction took its cores; and which team claims its players.
package Extinction.round;

import Extinction.round.HexGrid.HexSlot;

import arc.func.Cons;
import arc.util.Log;
import mindustry.Vars;
import mindustry.content.Blocks;
import mindustry.game.Team;
import mindustry.gen.Call;
import mindustry.gen.Groups;
import mindustry.gen.Player;
import mindustry.gen.Unit;
import mindustry.world.Tile;
import mindustry.world.blocks.storage.CoreBlock.CoreBuild;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class Elimination {

    private final RoundTime roundTime;
    private final HexGrid hexGrid;
    private final CoreCapture coreCapture;
    private final TeamManager teamManager;

    final Map<String, Integer> claimTeamIdByPlayerUuid = new HashMap<>();
    private final Map<Integer, Map<Integer, Integer>>
            capturesByDefenderTeamId = new HashMap<>();
    final Set<Integer> eliminatedTeamIds = new HashSet<>();
    private InviteManager inviteManager;
    private RoundEnd roundEnd;

    /**
     * Duel-worker mode. In a duel only the participants matter: Fallen cores
     * neither block nor win (they are not a playable team), elimination never
     * moves the loser to Fallen, and the match ends the instant only one
     * roster is left. Whether a surrender restores Fallen backup cores depends
     * on the match mode - see {@link #duelSurrenderRestoresFallenCores}.
     */
    boolean duelMode = false;

    /**
     * In duel mode: whether surrendered hexes get Fallen backup cores like on
     * the hub. FFA and Teams workers need them because the match continues
     * after a surrender; 1v1/Training/Sandbox end right away, so their
     * surrendered hexes just go derelict.
     */
    private boolean duelSurrenderRestoresFallenCores = false;

    /**
     * In duel mode: called with a team that was just eliminated or
     * surrendered (in place of the normal move-to-Fallen). An FFA worker
     * uses it to demote knocked-out players to spectators.
     */
    private Cons<Team> duelEliminationHandler;

    public Elimination(RoundTime roundTime, HexGrid hexGrid, CoreCapture coreCapture, TeamManager teamManager) {
        this.roundTime = roundTime;
        this.hexGrid = hexGrid;
        this.coreCapture = coreCapture;
        this.teamManager = teamManager;
    }

    public void setInviteManager(InviteManager inviteManager) {
        this.inviteManager = inviteManager;
    }

    public void setDuelMode(boolean duelMode) {
        this.duelMode = duelMode;
    }

    public void setRoundEnd(RoundEnd roundEnd) {
        this.roundEnd = roundEnd;
    }

    public void setDuelSurrenderRestoresFallenCores(
            boolean duelSurrenderRestoresFallenCores
    ) {
        this.duelSurrenderRestoresFallenCores =
                duelSurrenderRestoresFallenCores;
    }

    public void setDuelEliminationHandler(Cons<Team> duelEliminationHandler) {
        this.duelEliminationHandler = duelEliminationHandler;
    }

    public void beginRound() {
        claimTeamIdByPlayerUuid.clear();
        capturesByDefenderTeamId.clear();
        eliminatedTeamIds.clear();
    }

    void announceEliminationIfNeeded(
            Team defenderTeam,
            Team attackerTeam
    ) {
        if (
                defenderTeam == TeamManager.FALLEN_TEAM
                        || defenderTeam == attackerTeam
                        || eliminatedTeamIds.contains(defenderTeam.id)
                        || hexGrid.ownsAnyHex(defenderTeam.id)
        ) {
            return;
        }

        eliminatedTeamIds.add(defenderTeam.id);

        Team claimantTeam = determineClaimantTeam(defenderTeam, attackerTeam);
        List<String> newlyEliminatedPlayerUuids =
                moveEliminatedTeamPlayersToFallen(defenderTeam, claimantTeam);

        transferExistingClaims(defenderTeam, claimantTeam);

        if (inviteManager != null) {
            inviteManager.handleTeamEliminated(
                    defenderTeam,
                    claimantTeam,
                    newlyEliminatedPlayerUuids
            );
        }

        String message =
                "[accent]"
                        + teamManager.displayTeam(defenderTeam)
                        + "[] has been eliminated by [scarlet]"
                        + teamManager.displayTeam(attackerTeam)
                        + "[].";

        Call.sendMessage(message);

        Log.info(
                "[EvictMapGenerator] Elimination: @ was eliminated by @. claimant=@.",
                teamManager.displayTeam(defenderTeam),
                teamManager.displayTeam(attackerTeam),
                claimantTeam == null ? "none" : teamManager.displayTeam(claimantTeam)
        );
    }

    void recordCoreDestruction(
            Team defenderTeam,
            Team attackerTeam
    ) {
        if (
                defenderTeam == null
                        || attackerTeam == null
                        || defenderTeam == TeamManager.FALLEN_TEAM
                        || attackerTeam == TeamManager.FALLEN_TEAM
                        || defenderTeam == attackerTeam
                        || attackerTeam == Team.derelict
        ) {
            return;
        }

        Map<Integer, Integer> counts =
                capturesByDefenderTeamId.computeIfAbsent(
                        defenderTeam.id,
                        ignored -> new HashMap<>()
                );

        counts.put(
                attackerTeam.id,
                counts.getOrDefault(attackerTeam.id, 0) + 1
        );
    }

    private Team determineClaimantTeam(
            Team defenderTeam,
            Team lastCoreAttacker
    ) {
        Map<Integer, Integer> counts =
                capturesByDefenderTeamId.get(defenderTeam.id);

        if (counts == null || counts.isEmpty()) {
            return validClaimant(lastCoreAttacker) ? lastCoreAttacker : null;
        }

        int bestCount = Integer.MIN_VALUE;
        List<Integer> tiedTeamIds = new ArrayList<>();

        for (Map.Entry<Integer, Integer> entry : counts.entrySet()) {
            Team candidate = Team.get(entry.getKey());

            if (!validClaimant(candidate)) {
                continue;
            }

            if (entry.getValue() > bestCount) {
                bestCount = entry.getValue();
                tiedTeamIds.clear();
                tiedTeamIds.add(entry.getKey());
            } else if (entry.getValue() == bestCount) {
                tiedTeamIds.add(entry.getKey());
            }
        }

        if (tiedTeamIds.isEmpty()) {
            return null;
        }

        if (
                validClaimant(lastCoreAttacker)
                        && tiedTeamIds.contains(lastCoreAttacker.id)
        ) {
            return lastCoreAttacker;
        }

        return Team.get(tiedTeamIds.get(0));
    }

    private Team determineSurrenderClaimantTeam(Team defenderTeam) {
        Map<Integer, Integer> counts =
                capturesByDefenderTeamId.get(defenderTeam.id);

        if (counts == null || counts.isEmpty()) {
            // No team ever destroyed this team's cores, so no one earned a
            // claim by attacking them. Surrender leaves the players as free
            // Fallen spectators instead of handing them to the map-wide
            // core-kill leader, which could be a team that never reached them.
            return null;
        }

        int bestCount = Integer.MIN_VALUE;
        Team bestTeam = null;
        boolean tied = false;

        for (Map.Entry<Integer, Integer> entry : counts.entrySet()) {
            Team candidate = Team.get(entry.getKey());

            if (!validClaimant(candidate)) {
                continue;
            }

            int count = entry.getValue();

            if (count > bestCount) {
                bestCount = count;
                bestTeam = candidate;
                tied = false;
            } else if (count == bestCount) {
                tied = true;
            }
        }

        return tied ? null : bestTeam;
    }

    private boolean validClaimant(Team team) {
        return team != null
                && team != TeamManager.FALLEN_TEAM
                && team != Team.derelict
                && isActivePersonalTeam(team.id);
    }

    private List<String> moveEliminatedTeamPlayersToFallen(
            Team defenderTeam,
            Team claimantTeam
    ) {
        return moveTeamPlayersToFallen(
                defenderTeam,
                claimantTeam,
                "[scarlet]Your team was eliminated. You are now Fallen.[]"
        );
    }

    private List<String> moveTeamPlayersToFallen(
            Team previousTeam,
            Team claimantTeam,
            String playerMessage
    ) {
        List<String> affectedUuids = new ArrayList<>();

        // In a duel the loser stays on their own (now core-less) team rather
        // than becoming Fallen, which is not a playable team. The elimination
        // handler lets an FFA worker demote the knocked-out players instead.
        if (duelMode) {
            if (duelEliminationHandler != null) {
                duelEliminationHandler.get(previousTeam);
            }

            return affectedUuids;
        }

        for (Map.Entry<String, Integer> entry : teamManager.teamIdByPlayerUuid.entrySet()) {
            if (entry.getValue() != previousTeam.id) {
                continue;
            }

            String uuid = entry.getKey();
            affectedUuids.add(uuid);
            entry.setValue(TeamManager.FALLEN_TEAM_ID);

            if (claimantTeam == null) {
                claimTeamIdByPlayerUuid.remove(uuid);
            } else {
                claimTeamIdByPlayerUuid.put(uuid, claimantTeam.id);
            }

            Player player = teamManager.onlinePlayer(uuid);

            if (player != null) {
                teamManager.assignPlayerToTeam(player, TeamManager.FALLEN_TEAM);
                player.sendMessage(playerMessage);

                if (claimantTeam != null) {
                    player.sendMessage(
                            "[accent]You were claimed by "
                                    + teamManager.displayTeam(claimantTeam)
                                    + "'s team.[]"
                    );
                }
            }
        }

        return affectedUuids;
    }

    private void transferExistingClaims(
            Team eliminatedClaimant,
            Team replacementClaimant
    ) {
        List<String> affectedUuids = new ArrayList<>();

        for (Map.Entry<String, Integer> entry : claimTeamIdByPlayerUuid.entrySet()) {
            if (entry.getValue() == eliminatedClaimant.id) {
                affectedUuids.add(entry.getKey());
            }
        }

        for (String uuid : affectedUuids) {
            if (replacementClaimant == null) {
                claimTeamIdByPlayerUuid.remove(uuid);
            } else {
                claimTeamIdByPlayerUuid.put(uuid, replacementClaimant.id);
            }
        }
    }

    public boolean surrenderTeam(Team team) {
        if (
                !roundTime.roundActive
                        || roundTime.resetting
                        || team == null
                        || team == TeamManager.FALLEN_TEAM
                        || team == Team.derelict
                        || !isActivePersonalTeam(team.id)
        ) {
            return false;
        }

        String surrenderName = teamManager.displayTeam(team);
        Team claimantTeam = determineSurrenderClaimantTeam(team);

        /*
         * Logical ownership changes before building destruction so CoreChange
         * events triggered by the surrender cannot create captures.
         * Keep the surrendered slots so each one receives a Fallen Core Shard
         * immediately after the surrendered team's buildings are removed.
         */
        List<HexSlot> surrenderedSlots = new ArrayList<>();

        /*
         * A surrender in a match that keeps running (hub FFA, or an FFA/Teams
         * worker) restores Fallen backup cores so the remaining teams can
         * still capture the hexes. In 1v1/Training/Sandbox the session ends
         * right after the surrender, so the hexes just go derelict.
         */
        boolean restoreFallenCores =
                !duelMode || duelSurrenderRestoresFallenCores;
        int surrenderedOwnerId =
                restoreFallenCores ? TeamManager.FALLEN_TEAM_ID : Team.derelict.id;

        for (HexSlot slot : hexGrid.slots) {
            if (hexGrid.effectiveOwnerTeamId(slot) == team.id) {
                surrenderedSlots.add(slot);
                slot.ownerTeamId = surrenderedOwnerId;
                slot.pendingCaptureTeamId = surrenderedOwnerId;
                slot.capturing = false;
            }
        }

        coreCapture.suppressCoreChangeEvents = true;

        try {
            clearSurrenderedTeamAssets(team);

            if (restoreFallenCores) {
                placeFallenCoresAfterSurrender(surrenderedSlots);
            }
        } finally {
            coreCapture.suppressCoreChangeEvents = false;
        }

        eliminatedTeamIds.add(team.id);

        List<String> surrenderedPlayerUuids =
                moveTeamPlayersToFallen(
                        team,
                        claimantTeam,
                        "[scarlet]Your team surrendered. You are now Fallen.[]"
                );

        /*
         * If this team lost cores before surrendering, use core-kill scores
         * to find a claimant. Surrender has no final-core attacker tie-breaker,
         * so tied or missing scores leave players as free Fallen spectators.
         */
        transferExistingClaims(team, claimantTeam);

        if (inviteManager != null) {
            inviteManager.handleTeamEliminated(
                    team,
                    claimantTeam,
                    surrenderedPlayerUuids
            );
        }

        String surrenderMessage =
                "[scarlet]"
                        + surrenderName
                        + "[] has surrendered.";

        if (claimantTeam != null) {
            surrenderMessage +=
                    " [lightgray]Their players were claimed by []"
                            + teamManager.displayTeam(claimantTeam)
                            + "[lightgray].[]";
        }

        Call.sendMessage(surrenderMessage);

        Log.info(
                "[EvictMapGenerator] Surrender: @ gave up. Buildings and units removed. claimant=@.",
                surrenderName,
                claimantTeam == null ? "none" : teamManager.displayTeam(claimantTeam)
        );

        roundEnd.checkVictory();
        return true;
    }

    private void placeFallenCoresAfterSurrender(
            List<HexSlot> surrenderedSlots
    ) {
        for (HexSlot slot : surrenderedSlots) {
            Tile centerTile = Vars.world.tile(slot.x, slot.y);

            if (centerTile == null) {
                Log.err(
                        "[EvictMapGenerator] Cannot place Fallen surrender core: missing center tile for hex (@,@).",
                        slot.col,
                        slot.row
                );
                continue;
            }

            if (
                    !coreCapture.placeCore(
                            slot,
                            Blocks.coreNucleus,
                            TeamManager.FALLEN_TEAM,
                            "surrender"
                    )
            ) {
                slot.ownerTeamId = Team.derelict.id;
                slot.pendingCaptureTeamId = Team.derelict.id;
            }
        }

        Log.info(
                "[EvictMapGenerator] Restored @ surrendered hexes with Fallen Nucleus cores.",
                surrenderedSlots.size()
        );
    }

    private void clearSurrenderedTeamAssets(Team team) {
        // Find the team's cores by scanning the world (like the old wipe did for
        // all buildings), not the team core registry: the registry can come back
        // empty here, which left the cores and their buildings untouched.
        List<Tile> coreTiles = new ArrayList<>();
        List<Unit> unitsToKill = new ArrayList<>();

        for (Tile tile : Vars.world.tiles) {
            if (
                    tile != null
                            && tile.build != null
                            && tile.isCenter()
                            && tile.build.team == team
                            && tile.build instanceof CoreBuild
            ) {
                coreTiles.add(tile);
            }
        }

        Groups.unit.each(unit -> {
            if (unit != null && unit.team == team) {
                unitsToKill.add(unit);
            }
        });

        // Resolve each hex center now, while the cores still exist: removing a
        // core below clears core.build, which slotForCore needs.
        List<int[]> explosionCenters = new ArrayList<>();
        for (Tile coreTile : coreTiles) {
            HexSlot slot = hexGrid.slotForCore(coreTile.build);
            int centerX = slot != null ? slot.x : coreTile.x;
            int centerY = slot != null ? slot.y : coreTile.y;
            explosionCenters.add(new int[]{centerX, centerY});
        }

        coreCapture.suppressCoreChangeEvents = true;

        try {
            // Core dies first: remove each core silently and under suppression so
            // it is not read as a capture. Cores are not rebuilt from blueprints,
            // so nothing is saved and no explosion is needed - a big core boom
            // would just damage the buildings we are about to ripple out in order.
            for (Tile coreTile : coreTiles) {
                if (
                        coreTile.build instanceof CoreBuild
                                && coreTile.build.team == team
                ) {
                    coreTile.removeNet();
                }
            }

            // Then the buildings ripple outward from each former core (~0.33s),
            // each destroyed for real (kill) so it leaves a rebuild blueprint.
            // Restricted to this team so a neighbour's overlapping buildings are
            // left untouched; all cores fade in parallel (one call each).
            for (int[] center : explosionCenters) {
                coreCapture.explodeCore(center[0], center[1], true, team);
            }

            for (Unit unit : unitsToKill) {
                if (unit.isAdded()) {
                    unit.kill();
                }
            }
        } finally {
            coreCapture.suppressCoreChangeEvents = false;
        }
    }

    public boolean isActivePersonalTeam(int teamId) {
        return teamId != TeamManager.FALLEN_TEAM_ID
                && !eliminatedTeamIds.contains(teamId)
                && hexGrid.ownsAnyHex(teamId);
    }

    Integer claimTeamId(String playerUuid) {
        return claimTeamIdByPlayerUuid.get(playerUuid);
    }

    public void eliminateCorelessTeamsThroughExtinction() {
        List<Integer> teamIds = new ArrayList<>(teamManager.personalTeamCreationOrder);

        for (int teamId : teamIds) {
            if (
                    eliminatedTeamIds.contains(teamId)
                            || hexGrid.ownsAnyHex(teamId)
            ) {
                continue;
            }

            eliminateTeamThroughExtinction(Team.get(teamId));
        }

        if (!hasActivePersonalTeam()) {
            roundEnd.finishExtinction(TeamManager.FALLEN_TEAM);
        }
    }

    private void eliminateTeamThroughExtinction(Team team) {
        if (
                team == null
                        || team == TeamManager.FALLEN_TEAM
                        || team == Team.derelict
                        || eliminatedTeamIds.contains(team.id)
        ) {
            return;
        }

        eliminatedTeamIds.add(team.id);

        List<String> eliminatedPlayerUuids =
                moveTeamPlayersToFallen(
                        team,
                        null,
                        "[scarlet]Your team was consumed by EXTINCTION. You are now Fallen.[]"
                );

        /*
         * Extinction has no conquering team. Existing claims held by the
         * eliminated team are released instead of transferred.
         */
        transferExistingClaims(team, null);

        if (inviteManager != null) {
            inviteManager.handleTeamEliminated(
                    team,
                    null,
                    eliminatedPlayerUuids
            );
        }

        Call.sendMessage(
                "[scarlet]"
                        + teamManager.displayTeam(team)
                        + "[] was eliminated by EXTINCTION."
        );

        Log.info(
                "[EvictMapGenerator] Extinction elimination: @ lost every surviving core.",
                teamManager.displayTeam(team)
        );
    }

    private boolean hasActivePersonalTeam() {
        for (int teamId : teamManager.personalTeamCreationOrder) {
            if (
                    !eliminatedTeamIds.contains(teamId)
                            && hexGrid.ownsAnyHex(teamId)
            ) {
                return true;
            }
        }

        return false;
    }
}
