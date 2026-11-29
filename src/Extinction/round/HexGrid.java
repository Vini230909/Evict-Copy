package Extinction.round;

import Extinction.round.HexGrid.HexSlot;

import mindustry.Vars;
import mindustry.game.Team;
import mindustry.gen.Building;
import mindustry.gen.Unit;
import mindustry.world.Tile;
import mindustry.world.blocks.storage.CoreBlock.CoreBuild;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Shared hex-grid geometry, measured from the editor reference map. Generation
 * and the round systems must agree on these; if the grid changes, it changes
 * here and nowhere else.
 */
public final class HexGrid {

    /** Columns in the short (even) rows. */
    public static final int SHORT_ROW_COLS = 7;

    /** Columns in the long (odd) rows. */
    public static final int LONG_ROW_COLS = 8;

    /** Number of hex rows. */
    public static final int ROWS = 9;

    /**
     * Radius of one playable hex circle, in tiles. Terrain carves this circle,
     * ore placement is bounded by it, and Extinction converts it to space.
     */
    public static final int HEX_RADIUS = 39;

    /**
     * Extinction converts each collapsed logical hex circle into space without
     * touching the surviving neighbor selected by the nearest-center check.
     */
    private static final int EXTINCTION_HEX_RADIUS_SQUARED =
            HexGrid.HEX_RADIUS * HexGrid.HEX_RADIUS;

    final List<HexSlot> slots = new ArrayList<>();

    /**
     * Every hex on the map (the owned/ownable {@link #slots} plus the filled
     * wall hexes), used only to resolve which hex a unit physically sits in.
     * Filled hexes carry no core and never appear in {@link #slots}, but a unit
     * standing over one must still be recognised as inside that hex - otherwise
     * range attrition snaps it to the nearest normal hex, which can be two grid
     * steps from an adjacent owned core, and kills a unit that is really only
     * one hex away. Never used for ownership, capture or victory.
     */
    private final List<HexSlot> locationHexes = new ArrayList<>();
    final Map<Integer, Integer> maximumOwnedHexesByTeamId =
            new HashMap<>();

    public HexGrid() {
    }

    // A new round's hexes, as the generator handed them over; every one is Fallen's again.
    public void beginRound(List<HexSlot> newSlots, List<HexSlot> filledHexes) {
        slots.clear();
        slots.addAll(newSlots);

        // Location lookup spans every hex (ownable + filled walls); ownership
        // logic keeps using slots alone.
        locationHexes.clear();
        locationHexes.addAll(newSlots);
        if (filledHexes != null) {
            locationHexes.addAll(filledHexes);
        }

        maximumOwnedHexesByTeamId.clear();

        for (HexSlot slot : slots) {
            slot.ownerTeamId = TeamManager.FALLEN_TEAM_ID;
            slot.capturing = false;
            slot.pendingCaptureTeamId = TeamManager.FALLEN_TEAM_ID;
            slot.extinct = false;
        }
    }

    /**
     * True once a team has captured at least one core, counting neutral Fallen
     * cores too. Every personal team starts owning exactly one hex, so any peak
     * above that means it took over another core - the signal that it is
     * actually playing rather than sitting on its start.
     */
    boolean hasCapturedAnyCore(int teamId) {
        return maximumOwnedHexesByTeamId.getOrDefault(teamId, 0) > 1;
    }

    boolean ownsAnyHex(int teamId) {
        return countOwnedHexes(teamId) > 0;
    }

    int countOwnedHexes(int teamId) {
        if (teamId == Team.derelict.id) {
            return 0;
        }

        int count = 0;
        Team team = Team.get(teamId);

        if (team != null) {
            for (CoreBuild core : Vars.state.teams.cores(team)) {
                if (core == null || core.tile == null) {
                    continue;
                }

                HexSlot slot = slotForCore(core);

                if (slot != null && !slot.extinct && !slot.capturing) {
                    count++;
                }
            }
        }

        for (HexSlot slot : slots) {
            if (
                    !slot.extinct
                            && slot.capturing
                            && slot.pendingCaptureTeamId == teamId
            ) {
                count++;
            }
        }

        return count;
    }

    void updateMaximumOwnedHexes(int teamId) {
        if (teamId == TeamManager.FALLEN_TEAM_ID || teamId == Team.derelict.id) {
            return;
        }

        int current = countOwnedHexes(teamId);

        maximumOwnedHexesByTeamId.put(
                teamId,
                Math.max(
                        current,
                        maximumOwnedHexesByTeamId.getOrDefault(teamId, 0)
                )
        );
    }

    int effectiveOwnerTeamId(HexSlot slot) {
        if (slot.extinct) {
            return Team.derelict.id;
        }

        return slot.capturing ? slot.pendingCaptureTeamId : slot.ownerTeamId;
    }

    int effectiveCoreOwnerTeamId(HexSlot slot) {
        if (slot.extinct) {
            return Team.derelict.id;
        }

        if (slot.capturing) {
            return slot.pendingCaptureTeamId;
        }

        CoreBuild core = registeredCoreAtSlot(slot);

        return core == null ? Team.derelict.id : core.team.id;
    }

    private CoreBuild registeredCoreAtSlot(HexSlot slot) {
        Tile tile = Vars.world.tile(slot.x, slot.y);

        if (tile == null || !(tile.build instanceof CoreBuild centerCore)) {
            return null;
        }

        Team team = centerCore.team;

        if (team == null || team == Team.derelict) {
            return null;
        }

        /*
         * Confirm the core covering the hex center is a genuinely registered
         * core for its team (guards against a phantom build that has not joined
         * the team core list yet). Identity is used instead of comparing tile
         * coordinates so an even-sized Foundation, whose origin tile sits
         * off-center, still verifies.
         */
        for (CoreBuild registeredCore : Vars.state.teams.cores(team)) {
            if (registeredCore == centerCore) {
                return registeredCore;
            }
        }

        return null;
    }

    public int gridDistanceFromCenter(HexSlot slot) {
        return HexGeometry.gridDistanceFromCenter(slot);
    }

    public boolean belongsToCollapsedHex(
            int tileX,
            int tileY,
            HexSlot collapsing
    ) {
        HexSlot closest = HexGeometry.closestHexSlotIncludingExtinct(slots, tileX, tileY);

        return closest != null
                && collapsing == closest
                && HexGeometry.squaredDistance(tileX, tileY, closest) <= EXTINCTION_HEX_RADIUS_SQUARED;
    }

    public List<HexSlot> slots() {
        return slots;
    }

    /**
     * Resolves the hex a core belongs to by footprint, not by an exact
     * origin-tile match. Odd-sized cores (Shard 3x3, Nucleus 5x5) anchor their
     * {@code tile} on the center, but the even-sized Foundation (4x4) anchors
     * one tile off-center, so a plain {@code slot.x == core.tile.x} test misses
     * an upgraded core. A core covers exactly one hex center (hexes are 74
     * tiles apart, cores are at most 5 wide), so the slot whose center tile is
     * inside the core footprint is unambiguous.
     */
    HexSlot slotForCore(Building core) {
        if (core == null || core.tile == null || core.block == null) {
            return null;
        }

        int size = core.block.size;
        int minX = core.tile.x - (size - 1) / 2;
        int minY = core.tile.y - (size - 1) / 2;
        int maxX = minX + size - 1;
        int maxY = minY + size - 1;

        for (HexSlot slot : slots) {
            if (
                    !slot.extinct
                            && slot.x >= minX
                            && slot.x <= maxX
                            && slot.y >= minY
                            && slot.y <= maxY
            ) {
                return slot;
            }
        }

        return null;
    }

    /**
     * A unit is protected from recurring range attrition while it remains in
     * an owned core hex or one directly neighboring hex. Entering a hex two
     * graph steps away is the first point at which recurring attrition applies.
     */
    public boolean isWithinOneHexOfOwnedCore(Unit unit) {
        if (unit == null || slots.isEmpty()) {
            return false;
        }

        HexSlot unitHex = HexGeometry.closestHexSlot(locationHexes, unit.tileX(), unit.tileY());

        if (unitHex == null) {
            return false;
        }

        int teamId = unit.team.id;

        for (HexSlot coreHex : slots) {
            /*
             * The adjacency test is pure arithmetic, so it filters first. The
             * effective-owner lookup reads world/core state and runs only for
             * the unit hex and its direct neighbors instead of every slot.
             */
            if (
                    HexGeometry.isSameOrAdjacentHex(unitHex, coreHex)
                            && effectiveCoreOwnerTeamId(coreHex) == teamId
            ) {
                return true;
            }
        }

        return false;
    }

    /**
     * Snapshot of every core that currently exists on a slot. /fullassault
     * builds this once per refresh so each unit reuses the same core positions
     * instead of re-reading the world tile for every slot on every unit.
     */
    public List<CoreBuild> snapshotSlotCores() {
        List<CoreBuild> cores = new ArrayList<>();

        for (HexSlot slot : slots) {
            Tile tile = Vars.world.tile(slot.x, slot.y);

            if (tile != null && tile.build instanceof CoreBuild core) {
                cores.add(core);
            }
        }

        return cores;
    }

    /**
     * /fullassault targets the globally closest currently existing enemy core
     * for each eligible unit. Pending captures are deliberately skipped until
     * their delayed Core Shard actually exists, which is why the snapshot only
     * contains cores that already exist on a slot.
     */
    public CoreBuild closestEnemyCore(Unit unit, List<CoreBuild> coreSnapshot) {
        if (unit == null) {
            return null;
        }

        CoreBuild closest = null;
        float closestDistanceSquared = Float.POSITIVE_INFINITY;

        for (CoreBuild core : coreSnapshot) {
            if (core.team == unit.team) {
                continue;
            }

            float distanceSquared = unit.dst2(core);

            if (distanceSquared < closestDistanceSquared) {
                closest = core;
                closestDistanceSquared = distanceSquared;
            }
        }

        return closest;
    }

    /**
     * One hex cell of the generated map and its live ownership state.
     *
     * <p>The immutable geometry ({@link #col}/{@link #row} grid position,
     * {@link #x}/{@link #y} center tile, {@link #protectedSides}) is set at
     * generation time; the mutable fields track capture and Extinction state during
     * the round. Owned jointly by {@link TeamManager} (assignment, victory),
     * {@link CoreCapture} (capture lifecycle), the terrain generator (creation) and
     * the Extinction system (collapse), so it lives as its own top-level type
     * instead of nested in {@code TeamManager}.
     */
    public static final class HexSlot {

        public final int col;
        public final int row;
        public final int x;
        public final int y;
        public final int protectedSides;

        public int ownerTeamId = TeamManager.FALLEN_TEAM_ID;
        public boolean capturing = false;
        public int pendingCaptureTeamId = TeamManager.FALLEN_TEAM_ID;
        public boolean extinct = false;

        public HexSlot(int col, int row, int x, int y, int protectedSides) {
            this.col = col;
            this.row = row;
            this.x = x;
            this.y = y;
            this.protectedSides = protectedSides;
        }
    }
}

/**
 * Pure offset-grid geometry over {@link HexSlot}s: tile distance, grid distance
 * (BFS on the obstacle-free odd-row offset grid), adjacency, and nearest-slot
 * lookup. Stateless — every method is a function of its arguments and the shared
 * {@link HexGrid} constants — so it is easy to read and to unit-test in
 * isolation, and it keeps this math out of {@link TeamManager}.
 */
final class HexGeometry {

    private static final int SHORT_ROW_COLS = HexGrid.SHORT_ROW_COLS;
    private static final int LONG_ROW_COLS = HexGrid.LONG_ROW_COLS;
    private static final int ROWS = HexGrid.ROWS;
    private static final int CENTER_ROW = ROWS / 2;
    private static final int CENTER_COL = SHORT_ROW_COLS / 2;

    private HexGeometry() {
    }

    /** Squared tile distance from a point to a slot's center tile. */
    static long squaredDistance(int tileX, int tileY, HexSlot slot) {
        long dx = tileX - slot.x;
        long dy = tileY - slot.y;

        return dx * dx + dy * dy;
    }

    /** Grid steps from the center hex to {@code slot}; used to number Extinction rings. */
    static int gridDistanceFromCenter(HexSlot slot) {
        return gridDistance(new HexSlot(CENTER_COL, CENTER_ROW, 0, 0, 0), slot);
    }

    /**
     * Shortest number of hex steps between two slots, found by BFS over the
     * offset-grid neighbours. Returns {@link Integer#MAX_VALUE} if unreachable.
     */
    static int gridDistance(HexSlot first, HexSlot second) {
        GridPos start = new GridPos(first.col, first.row);
        GridPos target = new GridPos(second.col, second.row);

        if (start.equals(target)) {
            return 0;
        }

        ArrayDeque<GridStep> queue = new ArrayDeque<>();
        Set<GridPos> visited = new HashSet<>();

        queue.add(new GridStep(start, 0));
        visited.add(start);

        while (!queue.isEmpty()) {
            GridStep step = queue.removeFirst();

            for (GridPos neighbour : neighbourSlots(step.position)) {
                if (!validGridPos(neighbour) || !visited.add(neighbour)) {
                    continue;
                }

                int distance = step.distance + 1;

                if (neighbour.equals(target)) {
                    return distance;
                }

                queue.addLast(new GridStep(neighbour, distance));
            }
        }

        return Integer.MAX_VALUE;
    }

    /**
     * True when two hex slots are the same hex or share an edge. This matches
     * {@code gridDistance(a, b) <= 1} on the obstacle-free offset grid without
     * the BFS allocations, which matters because range attrition runs this for
     * every unit on a fixed interval.
     */
    static boolean isSameOrAdjacentHex(HexSlot a, HexSlot b) {
        int colDelta = b.col - a.col;
        int rowDelta = b.row - a.row;

        if (rowDelta == 0) {
            return colDelta >= -1 && colDelta <= 1;
        }

        if (rowDelta == 1 || rowDelta == -1) {
            return a.row % 2 == 0
                    ? colDelta == 0 || colDelta == 1
                    : colDelta == 0 || colDelta == -1;
        }

        return false;
    }

    /** Nearest non-extinct slot to a tile, or null if none. */
    static HexSlot closestHexSlot(List<HexSlot> slots, int tileX, int tileY) {
        HexSlot closest = null;
        long closestDistanceSquared = Long.MAX_VALUE;

        for (HexSlot slot : slots) {
            if (slot.extinct) {
                continue;
            }

            long distanceSquared = squaredDistance(tileX, tileY, slot);

            if (distanceSquared < closestDistanceSquared) {
                closest = slot;
                closestDistanceSquared = distanceSquared;
            }
        }

        return closest;
    }

    /** Nearest slot to a tile, extinct slots included, or null if none. */
    static HexSlot closestHexSlotIncludingExtinct(List<HexSlot> slots, int tileX, int tileY) {
        HexSlot closest = null;
        long closestDistanceSquared = Long.MAX_VALUE;

        for (HexSlot slot : slots) {
            long distanceSquared = squaredDistance(tileX, tileY, slot);

            if (distanceSquared < closestDistanceSquared) {
                closest = slot;
                closestDistanceSquared = distanceSquared;
            }
        }

        return closest;
    }

    private static List<GridPos> neighbourSlots(GridPos position) {
        List<GridPos> result = new ArrayList<>();

        result.add(new GridPos(position.col - 1, position.row));
        result.add(new GridPos(position.col + 1, position.row));

        if (position.row % 2 == 0) {
            result.add(new GridPos(position.col, position.row - 1));
            result.add(new GridPos(position.col + 1, position.row - 1));
            result.add(new GridPos(position.col, position.row + 1));
            result.add(new GridPos(position.col + 1, position.row + 1));
        } else {
            result.add(new GridPos(position.col - 1, position.row - 1));
            result.add(new GridPos(position.col, position.row - 1));
            result.add(new GridPos(position.col - 1, position.row + 1));
            result.add(new GridPos(position.col, position.row + 1));
        }

        return result;
    }

    private static boolean validGridPos(GridPos position) {
        return position.row >= 0
                && position.row < ROWS
                && position.col >= 0
                && position.col < colsForRow(position.row);
    }

    private static int colsForRow(int row) {
        return row % 2 == 0 ? SHORT_ROW_COLS : LONG_ROW_COLS;
    }

    private record GridPos(int col, int row) {
    }

    private record GridStep(GridPos position, int distance) {
    }
}
