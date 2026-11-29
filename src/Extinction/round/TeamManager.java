package Extinction.round;

import Extinction.round.StartLoadout;

import Extinction.players.Players.PlayerNames;

import Extinction.round.HexGrid;
import Extinction.round.HexGrid.HexSlot;
import Extinction.map.EvictRuntimeState;

import arc.graphics.Color;
import arc.util.Log;
import arc.util.Time;
import mindustry.Vars;
import mindustry.game.Team;
import mindustry.gen.Groups;
import mindustry.gen.Player;
import mindustry.world.Tile;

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
    private static final float CONNECTED_PLAYER_SCAN_INITIAL_DELAY_TICKS = 1f;
    private static final float CONNECTED_PLAYER_SCAN_INTERVAL_TICKS = 15f;
    private static final int CONNECTED_PLAYER_SCAN_ATTEMPTS = 120;

    final Map<String, Integer> teamIdByPlayerUuid = new HashMap<>();
    private final Map<Integer, String> playerNameByTeamId = new HashMap<>();
    private final Map<Integer, String> leaderUuidByTeamId = new HashMap<>();
    final List<Integer> personalTeamCreationOrder = new ArrayList<>();
    private final Set<Integer> usedPersonalTeamIds = new HashSet<>();

    private final RoundTime roundTime;
    private final HexGrid hexGrid;
    private final CoreCapture coreCapture;
    private Elimination elimination;

    private Random random = new Random();
    boolean roundActivated = false;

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

    // The scan for connected players: generation's switch, and whom it leaves out - the plugin decides that by role.
    private final EvictRuntimeState runtime;
    private final Predicate<Player> scanSpectator;
    private final Predicate<Player> scanLocked;
    private long connectedPlayerScanSerial = 0L;

    public TeamManager(
            EvictRuntimeState runtime,
            RoundTime roundTime,
            HexGrid hexGrid,
            CoreCapture coreCapture,
            Predicate<Player> scanSpectator,
            Predicate<Player> scanLocked
    ) {
        this.runtime = runtime;
        this.roundTime = roundTime;
        this.hexGrid = hexGrid;
        this.coreCapture = coreCapture;
        this.scanSpectator = scanSpectator;
        this.scanLocked = scanLocked;
    }

    public void setElimination(Elimination elimination) {
        this.elimination = elimination;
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

    public void beginRound(long seed) {
        teamIdByPlayerUuid.clear();
        playerNameByTeamId.clear();
        leaderUuidByTeamId.clear();
        personalTeamCreationOrder.clear();
        usedPersonalTeamIds.clear();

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

    public void scheduleConnectedPlayerAssignmentScan() {
        long scanSerial = ++connectedPlayerScanSerial;

        scheduleConnectedPlayerAssignmentScan(
                scanSerial,
                CONNECTED_PLAYER_SCAN_ATTEMPTS,
                CONNECTED_PLAYER_SCAN_INITIAL_DELAY_TICKS
        );

        Log.info(
                "[EvictMapGenerator] Scheduled connected-player start assignment scan for up to 30 seconds."
        );
    }

    private void scheduleConnectedPlayerAssignmentScan(
            long scanSerial,
            int attemptsRemaining,
            float delayTicks
    ) {
        Time.run(
                delayTicks,
                () -> {
                    if (
                            !runtime.autoGenerate
                                    || scanSerial != connectedPlayerScanSerial
                                    || attemptsRemaining <= 0
                    ) {
                        return;
                    }

                    assignConnectedPlayersAndRecordStats();

                    if (attemptsRemaining > 1) {
                        scheduleConnectedPlayerAssignmentScan(
                                scanSerial,
                                attemptsRemaining - 1,
                                CONNECTED_PLAYER_SCAN_INTERVAL_TICKS
                        );
                    }
                }
        );
    }

    public void assignConnectedPlayersAndRecordStats() {
        roundTime.rememberConnectedPlayers();
        assignConnectedPlayers(scanSpectator, scanLocked);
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
                Integer claimantTeamId = elimination.claimTeamIdByPlayerUuid.get(uuid);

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
                            && !elimination.eliminatedTeamIds.contains(teamId)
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
            if (!elimination.eliminatedTeamIds.contains(usedId)) {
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
        boolean previousSuppression = coreCapture.suppressCoreChangeEvents;
        coreCapture.suppressCoreChangeEvents = true;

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
            coreCapture.suppressCoreChangeEvents = previousSuppression;
        }

        slot.ownerTeamId = personalTeam.id;
        hexGrid.updateMaximumOwnedHexes(personalTeam.id);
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
     * True for a player parked on derelict as a match spectator.
     */
    boolean isSpectatorPlayer(Player player) {
        if (player == null) {
            return false;
        }

        Integer teamId = teamIdByPlayerUuid.get(player.uuid());

        return teamId != null && teamId == Team.derelict.id;
    }

    Player onlinePlayer(String uuid) {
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

    void assignPlayerToTeam(Player player, Team team) {
        player.team(team);

        /*
         * Force a clean spawn request at the assigned team's core.
         * This avoids keeping a unit that was briefly created for a previous
         * default team during the connection process.
         */
        player.clearUnit();
        player.checkSpawn();
    }
}

/**
 * Keeps teams distinguishable by colour. A team's colour is a fixed function of
 * its id on every client, so the server's only lever is refusing an id whose
 * colour lands too close to one already in play.
 */
final class TeamColors {

    /**
     * Minimum straight-line distance, in normalized RGB space (each channel
     * 0..1, so the whole cube spans sqrt(3) ~ 1.73), that a new team's colour
     * must keep from every colour already in play. Calibrated against the real
     * id palette: genuine near-duplicates measure <= ~0.31 and clearly distinct
     * colours >= ~0.52, so 0.40 sits in the gap between them.
     */
    private static final float MIN_TEAM_COLOR_DISTANCE = 0.40f;

    private TeamColors() {
    }

    /**
     * Picks a team id from {@code availableTeamIds} whose colour is far enough
     * from every colour in {@code coloursInPlay}.
     * <p>
     * Candidates are tried in random order (via {@code random}) and the first
     * one that clears {@link #MIN_TEAM_COLOR_DISTANCE} wins; each id is tested at
     * most once. When no candidate can clear the bar - a crowded round where
     * every remaining colour is close to one already in play - the least-similar
     * candidate is returned instead so the caller still gets the roomiest colour
     * left rather than nothing. Returns {@code null} only when {@code
     * availableTeamIds} is empty.
     */
    static Integer chooseDistinctTeamId(
            List<Integer> availableTeamIds,
            List<Color> coloursInPlay,
            Random random
    ) {
        if (availableTeamIds.isEmpty()) {
            return null;
        }

        List<Integer> candidates = new ArrayList<>(availableTeamIds);
        Collections.shuffle(candidates, random);

        Integer bestFallback = null;
        double bestFallbackDistance = -1;

        for (int teamId : candidates) {
            double nearest =
                    nearestColorDistance(Team.get(teamId).color, coloursInPlay);

            if (nearest >= MIN_TEAM_COLOR_DISTANCE) {
                return teamId;
            }

            if (nearest > bestFallbackDistance) {
                bestFallbackDistance = nearest;
                bestFallback = teamId;
            }
        }

        return bestFallback;
    }

    /**
     * The distance from {@code candidate} to the nearest colour in {@code
     * others}, or {@link Double#MAX_VALUE} when {@code others} is empty (nothing
     * to clash with yet).
     */
    private static double nearestColorDistance(Color candidate, List<Color> others) {
        double nearest = Double.MAX_VALUE;

        for (Color other : others) {
            nearest = Math.min(nearest, colorDistance(candidate, other));
        }

        return nearest;
    }

    /** Straight-line distance between two colours in normalized RGB space. */
    private static double colorDistance(Color a, Color b) {
        double dr = a.r - b.r;
        double dg = a.g - b.g;
        double db = a.b - b.b;
        return Math.sqrt(dr * dr + dg * dg + db * db);
    }
}
