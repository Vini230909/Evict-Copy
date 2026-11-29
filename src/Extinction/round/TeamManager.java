package Extinction.round;

import Extinction.round.StartLoadout;

import Extinction.players.Players.PlayerNames;

import Extinction.round.HexGrid;
import Extinction.round.HexGrid.HexSlot;

import arc.func.Cons;
import arc.graphics.Color;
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
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Phase 1 of the Evict round system.
 * Implemented:
 * - every generated neutral core belongs to Fallen team #14
 * - a first-time player receives a random unique team ID from #1..#128,
 * excluding #14
 * - a safe unclaimed start hex is selected with two complete hexes between
 * player starts
 * - edge / filled-wall protection is preferred
 * - reconnecting during the same round returns to the same team
 * - if no safe start hex exists, the player remains playable in Fallen team
 * Implemented in the current phase:
 * - exact one-time starting resources on personal-core claim
 * - the Evict start schematic, anchored to the centered Nucleus
 * Implemented in the current phase:
 * - destroyed registered cores leave an empty hex center for five seconds
 * - every synthetic building in the captured hex is removed
 * - the attacker receives a centered 3x3 Core Shard without bonus items
 * - existing attacker resources remain untouched because Mindustry cores
 * intentionally share one team inventory
 * - personal-team elimination messages
 * - elimination and victory detection immediately after the successful
 * destruction, before the delayed replacement Core Shard appears
 * - Fallen can win only after at least one personal start core was assigned
 * - one guarded automatic random-seed round reset
 */
public final class TeamManager {

    static final int FALLEN_TEAM_ID = 14;
    public static final Team FALLEN_TEAM = Team.get(FALLEN_TEAM_ID);

    private static final int FIRST_PERSONAL_TEAM_ID = 1;
    private static final int LAST_PERSONAL_TEAM_ID = 128;

    /**
     * Start A -> hex -> hex -> Start B
     * This means graph distance 3 is the minimum allowed distance between
     * two claimed start hexes.
     */
    private static final int DEFAULT_MINIMUM_START_DISTANCE = 3;

    /**
     * Start A -> hex -> Start B. FFA has no cap on participants, so on a
     * duel-worker FFA the normal distance of 3 could run every safe hex out
     * before everyone got a start, leaving late joiners stuck on Fallen. One
     * less hex between starts (still never adjacent) fits more players.
     */
    private static final int FFA_DUEL_MINIMUM_START_DISTANCE = 2;

    private static final long TEAM_RANDOM_XOR = 0x5445414d2d455649L;

    private final Map<String, Integer> teamIdByPlayerUuid = new HashMap<>();
    private final Map<Integer, String> playerNameByTeamId = new HashMap<>();
    private final Map<Integer, String> leaderUuidByTeamId = new HashMap<>();

    /**
     * How the last finished round was won, in one sentence. Every victory
     * path writes it just before calling the victory handler; the hub's
     * round-end report reads it there.
     */
    private String lastVictoryDescription = "";
    private final List<Integer> personalTeamCreationOrder = new ArrayList<>();
    private final Map<String, Integer> claimTeamIdByPlayerUuid = new HashMap<>();
    private final Map<Integer, Map<Integer, Integer>>
            capturesByDefenderTeamId = new HashMap<>();
    private final Set<Integer> usedPersonalTeamIds = new HashSet<>();
    private final Set<Integer> eliminatedTeamIds = new HashSet<>();

    private final RoundTime roundTime;
    private final HexGrid hexGrid;
    private final Cons<Team> victoryHandler;
    private InviteManager inviteManager;

    /**
     * All core-capture and core-placement logic lives in its own file.
     */
    private final CoreCapture coreCapture;

    private Random random = new Random();
    private boolean roundActivated = false;
    private boolean suppressCoreChangeEvents = false;

    /**
     * Duel-worker mode. In a duel only the participants matter: Fallen cores
     * neither block nor win (they are not a playable team), elimination never
     * moves the loser to Fallen, and the match ends the instant only one
     * roster is left. Whether a surrender restores Fallen backup cores depends
     * on the match mode - see {@link #duelSurrenderRestoresFallenCores}.
     */
    private boolean duelMode = false;

    /**
     * In duel mode: how many personal teams must exist before a victory can be
     * decided. 2 for 1v1/Teams, the participant count for FFA, and effectively
     * infinite for Training/Sandbox so those matches only end through /die.
     */
    private int duelMinimumTeams = 2;

    /**
     * In duel mode: whether surrendered hexes get Fallen backup cores like on
     * the hub. FFA and Teams workers need them because the match continues
     * after a surrender; 1v1/Training/Sandbox end right away, so their
     * surrendered hexes just go derelict.
     */
    private boolean duelSurrenderRestoresFallenCores = false;

    /**
     * Minimum allowed graph distance between two claimed start hexes for the
     * current round. {@link #DEFAULT_MINIMUM_START_DISTANCE} everywhere
     * except a duel-worker FFA, which relaxes it to
     * {@link #FFA_DUEL_MINIMUM_START_DISTANCE}.
     */
    private int minimumStartDistance = DEFAULT_MINIMUM_START_DISTANCE;

    /**
     * On a worker hosting a Teams match this maps a joining player to the
     * teammates named in the hub handshake, so the whole roster shares one
     * Mindustry team instead of each member claiming their own hex.
     */
    private Function<String, List<String>> teammateUuidsResolver;

    /**
     * In duel mode: called with a team that was just eliminated or
     * surrendered (in place of the normal move-to-Fallen). An FFA worker
     * uses it to demote knocked-out players to spectators.
     */
    private Cons<Team> duelEliminationHandler;

    public TeamManager(RoundTime roundTime, HexGrid hexGrid, Cons<Team> victoryHandler) {
        this.roundTime = roundTime;
        this.hexGrid = hexGrid;
        this.victoryHandler = victoryHandler;
        this.coreCapture = new CoreCapture(this, roundTime, hexGrid);
    }

    public void setInviteManager(InviteManager inviteManager) {
        this.inviteManager = inviteManager;
    }

    public void setDuelMode(boolean duelMode) {
        this.duelMode = duelMode;
    }

    public void setDuelMinimumTeams(int duelMinimumTeams) {
        this.duelMinimumTeams = Math.max(1, duelMinimumTeams);
    }

    public void setDuelSurrenderRestoresFallenCores(
            boolean duelSurrenderRestoresFallenCores
    ) {
        this.duelSurrenderRestoresFallenCores =
                duelSurrenderRestoresFallenCores;
    }

    /**
     * Only for a duel-worker FFA: relaxes the minimum start-hex distance by
     * one hex so more players can claim a safe start before the map runs out
     * of hexes far enough from everyone else already playing.
     */
    public void setDuelFfaReducedStartDistance(boolean reduced) {
        this.minimumStartDistance = reduced
                ? FFA_DUEL_MINIMUM_START_DISTANCE
                : DEFAULT_MINIMUM_START_DISTANCE;
    }

    public void setTeammateResolver(
            Function<String, List<String>> teammateUuidsResolver
    ) {
        this.teammateUuidsResolver = teammateUuidsResolver;
    }

    public void setDuelEliminationHandler(Cons<Team> duelEliminationHandler) {
        this.duelEliminationHandler = duelEliminationHandler;
    }

    public void beginRound(long seed) {
        teamIdByPlayerUuid.clear();
        playerNameByTeamId.clear();
        leaderUuidByTeamId.clear();
        personalTeamCreationOrder.clear();
        claimTeamIdByPlayerUuid.clear();
        capturesByDefenderTeamId.clear();
        usedPersonalTeamIds.clear();
        eliminatedTeamIds.clear();

        random = new Random(seed ^ TEAM_RANDOM_XOR);
        roundActivated = false;

        Log.info(
                "[EvictMapGenerator] Team round initialized. Fallen team=#@, neutralHexes=@, allowedPersonalTeams=#@..#@ except #@.",
                FALLEN_TEAM_ID,
                hexGrid.slots.size(),
                FIRST_PERSONAL_TEAM_ID,
                LAST_PERSONAL_TEAM_ID,
                FALLEN_TEAM_ID
        );
    }

    /**
     * Assigns every not-yet-registered connected player. Players the optional
     * spectator predicate accepts are parked on derelict instead of claiming a
     * personal team; duel workers use this so /spectate spectators are kept out of
     * the match across a regenerate.
     */
    public void assignConnectedPlayers(Predicate<Player> spectator) {
        assignConnectedPlayers(spectator, null);
    }

    /**
     * As above, plus a second predicate for players the lock holds: they are
     * parked on the Fallen team instead, so a round reset never hands a
     * locked (or not-yet-checked) account a personal team and a hex.
     */
    public void assignConnectedPlayers(Predicate<Player> spectator, Predicate<Player> locked) {
        if (!roundTime.roundActive || roundTime.resetting) {
            return;
        }

        /*
         * This method may run both during generation and one tick after
         * PlayEvent. Only process players not yet registered in this round so
         * an already assigned player is never spawned or messaged twice.
         */
        Groups.player.each(player -> {
            if (
                    player == null
                            || teamIdByPlayerUuid.containsKey(player.uuid())
            ) {
                return;
            }

            if (spectator != null && spectator.test(player)) {
            assignSpectator(player);
            } else if (locked != null && locked.test(player)) {
            assignLocked(player);
            } else {
            handlePlayerJoin(player);
            }
        });
    }

    /**
     * Parks a player on `Team.derelict` so they spectate without a starting hex
     * or core. Registering them in teamIdByPlayerUuid keeps the connected-player
     * assignment scan from later handing them a personal team. Used on duel
     * workers for /spectate spectators.
     */
    public void assignSpectator(Player player) {
        if (player == null) {
            return;
        }

        teamIdByPlayerUuid.put(player.uuid(), Team.derelict.id);
        assignPlayerToTeam(player, Team.derelict);
    }

    /**
     * Parks a player on the Fallen team without a starting hex: the lock's
     * home for a locked account, and for a first join still waiting for its
     * VPN verdict. Registered like a spectator, so the connected-player scan
     * leaves them there. Fallen rather than derelict because Fallen has cores
     * to spawn at - a locked player still flies, only slowly.
     */
    public void assignLocked(Player player) {
        if (player == null) {
            return;
        }

        teamIdByPlayerUuid.put(player.uuid(), FALLEN_TEAM_ID);
        assignPlayerToTeam(player, FALLEN_TEAM);
    }

    /**
     * The opposite: forgets the Fallen parking and onboards the player as a
     * fresh join would - a personal team and a starting hex when the round is
     * running, or nothing yet, in which case the next round's scan does it.
     */
    public void releaseLocked(Player player) {
        if (player == null) {
            return;
        }

        Integer teamId = teamIdByPlayerUuid.get(player.uuid());

        if (teamId != null && teamId == FALLEN_TEAM_ID) {
            teamIdByPlayerUuid.remove(player.uuid());
        }

        handlePlayerJoin(player);
    }

    public void handlePlayerJoin(Player player) {
        if (!roundTime.roundActive || roundTime.resetting || player == null) {
            return;
        }

        String uuid = player.uuid();
        Integer existingTeamId = teamIdByPlayerUuid.get(uuid);

        if (existingTeamId != null) {
            if (
                    existingTeamId != FALLEN_TEAM_ID
                            && uuid.equals(leaderUuidByTeamId.get(existingTeamId))
            ) {
                playerNameByTeamId.put(
                        existingTeamId,
                        PlayerNames.displayName(player)
                );
            }

            assignPlayerToTeam(player, Team.get(existingTeamId));

            if (existingTeamId == FALLEN_TEAM_ID) {
                Integer claimantTeamId = claimTeamIdByPlayerUuid.get(uuid);

                if (claimantTeamId == null) {
                    player.sendMessage(
                            "[accent]Reconnected as Fallen. Use /invite to view available teams.[]"
                    );
                } else {
                    player.sendMessage(
                            "[accent]Reconnected as Fallen. You were claimed by "
                                    + displayTeam(Team.get(claimantTeamId))
                                    + "'s team.[]"
                    );
                }
            } else {
                player.sendMessage(
                        "[accent]Reconnected to your previous team: #"
                                + existingTeamId
                                + "."
                );
            }

            return;
        }

        /*
         * On a worker hosting a Teams match: if a handshake teammate already
         * claimed a personal team, join it instead of claiming a second hex.
         * The first roster member to arrive becomes the team's leader.
         */
        Team teammateTeam = registeredTeammateTeam(uuid);

        if (teammateTeam != null) {
            teamIdByPlayerUuid.put(uuid, teammateTeam.id);
            assignPlayerToTeam(player, teammateTeam);

            player.sendMessage(
                    "[accent]You joined "
                            + displayTeam(teammateTeam)
                            + "[accent]'s team.[]"
            );

            Log.info(
                    "[EvictMapGenerator] Player '@' joined teammate team #@.",
                    player.name,
                    teammateTeam.id
            );

            return;
        }

        HexSlot startHex = chooseSafeStartHex();
        Integer teamId = chooseUnusedPersonalTeamId();

        if (startHex == null || teamId == null) {
            teamIdByPlayerUuid.put(uuid, FALLEN_TEAM_ID);
            assignPlayerToTeam(player, FALLEN_TEAM);

            player.sendMessage(
                    "[scarlet]No safe starting hex is available. "
                            + "You joined the Fallen team without a starting bonus."
            );

            Log.info(
                    "[EvictMapGenerator] Player '@' joined Fallen team #@ because no safe personal start was available.",
                    player.name,
                    FALLEN_TEAM_ID
            );

            return;
        }

        Team personalTeam = Team.get(teamId);

        claimCore(startHex, personalTeam);
        usedPersonalTeamIds.add(teamId);
        teamIdByPlayerUuid.put(uuid, teamId);
        playerNameByTeamId.put(
                teamId,
                PlayerNames.displayName(player)
        );
        leaderUuidByTeamId.put(teamId, uuid);
        personalTeamCreationOrder.add(teamId);
        activateRound();

        assignPlayerToTeam(player, personalTeam);

        player.sendMessage(
                "[accent]You claimed a protected starting hex as team #"
                        + teamId
                        + "."
        );

        Log.info(
                "[EvictMapGenerator] Player '@' claimed hex (@,@) as team #@. protectionScore=@.",
                player.name,
                startHex.col,
                startHex.row,
                teamId,
                startHex.protectedSides
        );
    }

    /**
     * The already-registered personal team of a handshake teammate, or null
     * when the player has no teammates or none of them claimed a team yet.
     */
    private Team registeredTeammateTeam(String uuid) {
        if (teammateUuidsResolver == null) {
            return null;
        }

        List<String> teammateUuids = teammateUuidsResolver.apply(uuid);

        if (teammateUuids == null) {
            return null;
        }

        for (String teammateUuid : teammateUuids) {
            Integer teamId = teamIdByPlayerUuid.get(teammateUuid);

            if (
                    teamId != null
                            && teamId != FALLEN_TEAM_ID
                            && teamId != Team.derelict.id
                            && !eliminatedTeamIds.contains(teamId)
            ) {
                return Team.get(teamId);
            }
        }

        return null;
    }

    public void logStatus() {
        Log.info("[EvictMapGenerator] Team assignment status: @", compactStatus());

        for (HexSlot slot : hexGrid.slots) {
            if (slot.ownerTeamId != FALLEN_TEAM_ID) {
                Log.info(
                        "[EvictMapGenerator] claimed hex (@,@) -> team #@, protectionScore=@",
                        slot.col,
                        slot.row,
                        slot.ownerTeamId,
                        slot.protectedSides
                );
            }
        }
    }

    public String compactStatus() {
        int claimed = 0;
        int neutral = 0;
        int capturing = 0;

        for (HexSlot slot : hexGrid.slots) {
            if (slot.capturing) {
                capturing++;
            } else if (slot.ownerTeamId == FALLEN_TEAM_ID) {
                neutral++;
            } else {
                claimed++;
            }
        }

        return "Fallen=#" + FALLEN_TEAM_ID
                + ", neutralHexes=" + neutral
                + ", claimedHexes=" + claimed
                + ", capturingHexes=" + capturing
                + ", rememberedPlayers=" + teamIdByPlayerUuid.size()
                + ", roundActivated=" + roundActivated
                + ", resetting=" + roundTime.resetting;
    }

    private HexSlot chooseSafeStartHex() {
        List<HexSlot> candidates = new ArrayList<>();

        for (HexSlot slot : hexGrid.slots) {
            if (
                    !slot.extinct
                            && slot.ownerTeamId == FALLEN_TEAM_ID
                            && !slot.capturing
                            && farEnoughFromClaimedTeamHexes(slot)
            ) {
                candidates.add(slot);
            }
        }

        if (candidates.isEmpty()) {
            return null;
        }

        int bestProtectionScore = Integer.MIN_VALUE;

        for (HexSlot slot : candidates) {
            bestProtectionScore = Math.max(
                    bestProtectionScore,
                    slot.protectedSides
            );
        }

        List<HexSlot> bestCandidates = new ArrayList<>();

        for (HexSlot slot : candidates) {
            if (slot.protectedSides == bestProtectionScore) {
                bestCandidates.add(slot);
            }
        }

        Collections.shuffle(bestCandidates, random);
        return bestCandidates.get(0);
    }

    private boolean farEnoughFromClaimedTeamHexes(HexSlot candidate) {
        for (HexSlot occupied : hexGrid.slots) {
            if (
                    hexGrid.effectiveOwnerTeamId(occupied) != FALLEN_TEAM_ID
                            && HexGeometry.gridDistance(candidate, occupied)
                            < minimumStartDistance
            ) {
                return false;
            }
        }

        return true;
    }

    private Integer chooseUnusedPersonalTeamId() {
        List<Integer> available = new ArrayList<>();

        for (
                int teamId = FIRST_PERSONAL_TEAM_ID;
                teamId <= LAST_PERSONAL_TEAM_ID;
                teamId++
        ) {
            if (
                    teamId != FALLEN_TEAM_ID
                            && !usedPersonalTeamIds.contains(teamId)
            ) {
                available.add(teamId);
            }
        }

        // Colours already on the map that the new team must be distinguishable
        // from: every personal team still in play, plus Fallen. Eliminated teams
        // are excluded - their cores are gone, so reusing a near colour is fine.
        // TeamColors owns the actual "far enough?" decision.
        List<Color> coloursInPlay = new ArrayList<>();
        coloursInPlay.add(FALLEN_TEAM.color);

        for (int usedId : usedPersonalTeamIds) {
            if (!eliminatedTeamIds.contains(usedId)) {
                coloursInPlay.add(Team.get(usedId).color);
            }
        }

        return TeamColors.chooseDistinctTeamId(available, coloursInPlay, random);
    }

    private void claimCore(HexSlot slot, Team personalTeam) {
        Tile tile = Vars.world.tile(slot.x, slot.y);

        if (tile == null) {
            throw new IllegalStateException(
                    "Cannot claim missing core tile at "
                            + slot.x + "," + slot.y + "."
            );
        }

        /*
         * The schematic includes its own centered Nucleus. StartLoadout
         * anchors that Nucleus exactly onto the neutral core tile, places all
         * buildings as the new personal team and fills the core once.
         * Reconnects never reach this method, so the package cannot be claimed
         * twice by the same player.
         * The chosen hex still belongs to Fallen, which may have raised
         * buildings (or a stray neutral structure may sit) inside it. Wipe the
         * whole hex first so nothing survives under or beside the fresh core,
         * mirroring the capture cleanup. Suppression keeps the live Fallen
         * Nucleus removal from being mistaken for a capture.
         */
        boolean previousSuppression = suppressCoreChangeEvents;
        suppressCoreChangeEvents = true;

        try {
            int clearedBuildings = coreCapture.clearBuildingsInHex(slot);

            if (clearedBuildings > 0) {
                Log.info(
                        "[EvictMapGenerator] Cleared @ building(s) from starting hex (@,@) before placing team #@'s core.",
                        clearedBuildings,
                        slot.col,
                        slot.row,
                        personalTeam.id
                );
            }

            StartLoadout.place(slot.x, slot.y, personalTeam);
        } finally {
            suppressCoreChangeEvents = previousSuppression;
        }

        slot.ownerTeamId = personalTeam.id;
        hexGrid.updateMaximumOwnedHexes(personalTeam.id);
    }

    void announceEliminationIfNeeded(
            Team defenderTeam,
            Team attackerTeam
    ) {
        if (
                defenderTeam == FALLEN_TEAM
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
                        + displayTeam(defenderTeam)
                        + "[] has been eliminated by [scarlet]"
                        + displayTeam(attackerTeam)
                        + "[].";

        Call.sendMessage(message);

        Log.info(
                "[EvictMapGenerator] Elimination: @ was eliminated by @. claimant=@.",
                displayTeam(defenderTeam),
                displayTeam(attackerTeam),
                claimantTeam == null ? "none" : displayTeam(claimantTeam)
        );
    }

    void recordCoreDestruction(
            Team defenderTeam,
            Team attackerTeam
    ) {
        if (
                defenderTeam == null
                        || attackerTeam == null
                        || defenderTeam == FALLEN_TEAM
                        || attackerTeam == FALLEN_TEAM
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
                && team != FALLEN_TEAM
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

        for (Map.Entry<String, Integer> entry : teamIdByPlayerUuid.entrySet()) {
            if (entry.getValue() != previousTeam.id) {
                continue;
            }

            String uuid = entry.getKey();
            affectedUuids.add(uuid);
            entry.setValue(FALLEN_TEAM_ID);

            if (claimantTeam == null) {
                claimTeamIdByPlayerUuid.remove(uuid);
            } else {
                claimTeamIdByPlayerUuid.put(uuid, claimantTeam.id);
            }

            Player player = onlinePlayer(uuid);

            if (player != null) {
                assignPlayerToTeam(player, FALLEN_TEAM);
                player.sendMessage(playerMessage);

                if (claimantTeam != null) {
                    player.sendMessage(
                            "[accent]You were claimed by "
                                    + displayTeam(claimantTeam)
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
                        || team == FALLEN_TEAM
                        || team == Team.derelict
                        || !isActivePersonalTeam(team.id)
        ) {
            return false;
        }

        String surrenderName = displayTeam(team);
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
                restoreFallenCores ? FALLEN_TEAM_ID : Team.derelict.id;

        for (HexSlot slot : hexGrid.slots) {
            if (hexGrid.effectiveOwnerTeamId(slot) == team.id) {
                surrenderedSlots.add(slot);
                slot.ownerTeamId = surrenderedOwnerId;
                slot.pendingCaptureTeamId = surrenderedOwnerId;
                slot.capturing = false;
            }
        }

        suppressCoreChangeEvents = true;

        try {
            clearSurrenderedTeamAssets(team);

            if (restoreFallenCores) {
                placeFallenCoresAfterSurrender(surrenderedSlots);
            }
        } finally {
            suppressCoreChangeEvents = false;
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
                            + displayTeam(claimantTeam)
                            + "[lightgray].[]";
        }

        Call.sendMessage(surrenderMessage);

        Log.info(
                "[EvictMapGenerator] Surrender: @ gave up. Buildings and units removed. claimant=@.",
                surrenderName,
                claimantTeam == null ? "none" : displayTeam(claimantTeam)
        );

        checkVictory();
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
                            FALLEN_TEAM,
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

        suppressCoreChangeEvents = true;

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
            suppressCoreChangeEvents = false;
        }
    }

    public EarlyEndStatus earlyEndStatus(Team candidate) {
        if (
                candidate == null
                        || candidate == FALLEN_TEAM
                        || candidate == Team.derelict
                        || !isActivePersonalTeam(candidate.id)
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
        for (int teamId : personalTeamCreationOrder) {
            if (
                    teamId == candidate.id
                            || !isActivePersonalTeam(teamId)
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

        for (int teamId : personalTeamCreationOrder) {
            if (!isActivePersonalTeam(teamId)) {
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
                        + displayTeam(winner)
                        + "'s team[] ended the round early after securing at least "
                        + "50% of all cores with no remaining established enemy team "
                        + "to conquer."
        );

        Log.info(
                "[EvictMapGenerator] Early round end: @ owns @/@ cores and has no remaining established enemy team to conquer.",
                displayTeam(winner),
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
        if (duelMode && personalTeamCreationOrder.size() < duelMinimumTeams) {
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
        if (winnerTeamId == FALLEN_TEAM_ID && !roundActivated) {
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
            if (duelMode && ownerTeamId == FALLEN_TEAM_ID) {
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
                "[accent]" + displayTeam(winner) + "[]" + victoryReason
        );

        Log.info(
                "[EvictMapGenerator] Victory: @ won the round@ Starting guarded post-game reset.",
                displayTeam(winner),
                "."
        );

        victoryHandler.get(winner);
    }

    boolean isFallenPlayer(Player player) {
        return player != null
                && teamIdByPlayerUuid.getOrDefault(
                player.uuid(),
                FALLEN_TEAM_ID
        ) == FALLEN_TEAM_ID;
    }

    public boolean isPersonalRoundPlayer(Player player) {
        if (player == null) {
            return false;
        }

        Integer teamId = teamIdByPlayerUuid.get(player.uuid());

        return teamId != null
                && teamId != FALLEN_TEAM_ID
                && teamId != Team.derelict.id;
    }

    public List<String> playerUuidsForTeam(Team team) {
        List<String> result = new ArrayList<>();

        if (team == null) {
            return result;
        }

        for (Map.Entry<String, Integer> entry : teamIdByPlayerUuid.entrySet()) {
            if (entry.getValue() == team.id) {
                result.add(entry.getKey());
            }
        }

        return result;
    }

    @SuppressWarnings("BooleanMethodIsAlwaysInverted")
    public boolean isLeader(Player player) {
        if (player == null || player.team() == FALLEN_TEAM) {
            return false;
        }

        return player.uuid().equals(
                leaderUuidByTeamId.get(player.team().id)
        );
    }

    public boolean isActivePersonalTeam(int teamId) {
        return teamId != FALLEN_TEAM_ID
                && !eliminatedTeamIds.contains(teamId)
                && hexGrid.ownsAnyHex(teamId);
    }

    Player onlineLeader(Team team) {
        if (team == null) {
            return null;
        }

        String leaderUuid = leaderUuidByTeamId.get(team.id);

        return leaderUuid == null ? null : onlinePlayer(leaderUuid);
    }

    /** The uuid of the team's leader, or null. For outside reporting. */
    public String leaderUuidOf(Team team) {
        return team == null ? null : leaderUuidByTeamId.get(team.id);
    }

    /**
     * How the last finished round was won, for outside reporting (the Discord
     * chat log's round-end entry). Set by every victory path right before the
     * victory handler fires, so the handler can read it.
     */
    public String lastVictoryDescription() {
        return lastVictoryDescription;
    }

    List<Team> activeTeamsWithOnlineLeader() {
        List<Team> result = new ArrayList<>();

        for (int teamId : personalTeamCreationOrder) {
            Team team = Team.get(teamId);

            if (
                    isActivePersonalTeam(teamId)
                            && onlineLeader(team) != null
            ) {
                result.add(team);
            }
        }

        return result;
    }

    public String activeMatchPlayerNamesSummary() {
        List<String> playerNames = new ArrayList<>();

        for (int teamId : personalTeamCreationOrder) {
            if (
                    !isActivePersonalTeam(teamId)
                            || !hexGrid.hasCapturedAnyCore(teamId)
            ) {
                continue;
            }

            playerNames.add(displayTeam(Team.get(teamId)));
        }

        return String.join("[lightgray], []", playerNames);
    }

    Integer claimTeamId(String playerUuid) {
        return claimTeamIdByPlayerUuid.get(playerUuid);
    }

    boolean joinFallenPlayerToTeam(Player player, Team targetTeam) {
        if (
                targetTeam == null
                        || !isFallenPlayer(player)
                        || !isActivePersonalTeam(targetTeam.id)
        ) {
            return false;
        }

        Integer claimantTeamId =
                claimTeamIdByPlayerUuid.get(player.uuid());

        if (
                claimantTeamId != null
                        && claimantTeamId != targetTeam.id
        ) {
            return false;
        }

        teamIdByPlayerUuid.put(player.uuid(), targetTeam.id);
        claimTeamIdByPlayerUuid.remove(player.uuid());
        assignPlayerToTeam(player, targetTeam);

        player.sendMessage(
                "[green]You joined "
                        + displayTeam(targetTeam)
                        + "'s team.[]"
        );

        return true;
    }

    /**
     * True for a player parked on derelict as a match spectator.
     */
    boolean isSpectatorPlayer(Player player) {
        if (player == null) {
            return false;
        }

        Integer teamId = teamIdByPlayerUuid.get(player.uuid());

        return teamId != null && teamId == Team.derelict.id;
    }

    /**
     * Moves a derelict spectator into an active personal team. Used on a
     * sandbox worker when the sandbox owner accepts a spectator's /invite
     * join request.
     */
    boolean joinSpectatorToTeam(Player player, Team targetTeam) {
        if (
                targetTeam == null
                        || !isSpectatorPlayer(player)
                        || !isActivePersonalTeam(targetTeam.id)
        ) {
            return false;
        }

        teamIdByPlayerUuid.put(player.uuid(), targetTeam.id);
        assignPlayerToTeam(player, targetTeam);

        player.sendMessage(
                "[green]You joined "
                        + displayTeam(targetTeam)
                        + "'s team.[]"
        );

        return true;
    }

    private Player onlinePlayer(String uuid) {
        for (Player player : Groups.player) {
            if (player != null && player.uuid().equals(uuid)) {
                return player;
            }
        }

        return null;
    }

    public String displayTeam(Team team) {
        if (team == FALLEN_TEAM) {
            return "Fallen";
        }

        String playerName = playerNameByTeamId.get(team.id);

        return playerName == null || playerName.isBlank()
                ? "Team #" + team.id
                : playerName;
    }

    private void activateRound() {
        if (!roundActivated) {
            roundActivated = true;
        }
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
        lastVictoryDescription = winner == FALLEN_TEAM
                ? "No personal team survived Extinction."
                : "Held the center core through Extinction's final phase.";

        if (winner == FALLEN_TEAM) {
            Call.sendMessage(
                    "[scarlet]Fallen[] won EXTINCTION because no active personal team controlled the final center core."
            );

            Log.info(
                    "[EvictMapGenerator] Extinction winner: Fallen. No active personal team controlled the final center core. Starting guarded post-game reset."
            );
        } else {
            Call.sendMessage(
                    "[accent]"
                            + displayTeam(winner)
                            + "[] won EXTINCTION by controlling the center core"
                            + " after the 4-minute final hold."
            );

            Log.info(
                    "[EvictMapGenerator] Extinction winner: @. Starting guarded post-game reset.",
                    displayTeam(winner)
            );
        }

        victoryHandler.get(winner);
    }

    public void eliminateCorelessTeamsThroughExtinction() {
        List<Integer> teamIds = new ArrayList<>(personalTeamCreationOrder);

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
            finishExtinction(FALLEN_TEAM);
        }
    }

    private void eliminateTeamThroughExtinction(Team team) {
        if (
                team == null
                        || team == FALLEN_TEAM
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
                        + displayTeam(team)
                        + "[] was eliminated by EXTINCTION."
        );

        Log.info(
                "[EvictMapGenerator] Extinction elimination: @ lost every surviving core.",
                displayTeam(team)
        );
    }

    private boolean hasActivePersonalTeam() {
        for (int teamId : personalTeamCreationOrder) {
            if (
                    !eliminatedTeamIds.contains(teamId)
                            && hexGrid.ownsAnyHex(teamId)
            ) {
                return true;
            }
        }

        return false;
    }

    // --- accessed by CoreCapture (the core-capture/placement file) ---

    public CoreCapture coreCapture() {
        return coreCapture;
    }

    public boolean isCaptureSuppressed() {
        return suppressCoreChangeEvents;
    }

    public void setCaptureSuppressed(boolean suppressed) {
        suppressCoreChangeEvents = suppressed;
    }

    private void assignPlayerToTeam(Player player, Team team) {
        player.team(team);

        /*
         * Force a clean spawn request at the assigned team's core.
         * This avoids keeping a unit that was briefly created for a previous
         * default team during the connection process.
         */
        player.clearUnit();
        player.checkSpawn();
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
