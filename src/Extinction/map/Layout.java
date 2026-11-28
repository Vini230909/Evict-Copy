// One rolled layout: the hex grid, which hexes are filled, and what stands between two neighbours - wall, thin wall, open or passage.
package Extinction.map;

import Extinction.Config;
import Extinction.round.HexGrid;
import Extinction.round.HexGrid.HexSlot;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

final class Layout {

    // ---------------------------------------------------------------------
    // Geometry measured from the editor reference map
    // ---------------------------------------------------------------------

    static final int SHORT_ROW_COLS = HexGrid.SHORT_ROW_COLS;
    static final int LONG_ROW_COLS = HexGrid.LONG_ROW_COLS;
    static final int ROWS = HexGrid.ROWS;

    static final int OUTER_RADIUS = HexGrid.HEX_RADIUS;

    // Important: "75 tiles from center to center" was counted inclusively
    // in the editor. Tile coordinates differ by 74. Using 75 puts the
    // shared middle exactly between two tile columns and creates a 2-tile
    // center everywhere.
    static final int HORIZONTAL_DX = 74;

    // With 74 horizontal distance, 37 is the exact half-row shift.
    private static final int DIAGONAL_DX = 37;
    private static final int DIAGONAL_DY = 64;

    private static final int OUTER_BUFFER = 10;

    // ---------------------------------------------------------------------
    // Adjustable probabilities
    // ---------------------------------------------------------------------

    private static final double FILLED_HEX_BORDER_CHANCE = 0.11;
    private static final double FILLED_HEX_SECOND_RING_CHANCE = 0.035;
    private static final double FILLED_HEX_INNER_CHANCE = 0.010;

    // Small extra chance near the map center.
    // It fades smoothly to zero before reaching the outer rows.
    // Squared distance is used so no square root is needed.
    static final double CENTER_FILLED_HEX_BONUS = 0.12;
    static final int CENTER_BONUS_RADIUS = 180;
    private static final int CENTER_BONUS_RADIUS_SQUARED =
            CENTER_BONUS_RADIUS * CENTER_BONUS_RADIUS;

    // Keep every map inside a predictable filled-hex range.
    static final int MIN_FILLED_HEXES = 6;
    static final int MAX_FILLED_HEXES = 12;

    private static final double CHAIN_START_CHANCE = 0.22;
    private static final double CHAIN_CONTINUE_CHANCE = 0.48;
    private static final int CHAIN_MAX_LENGTH = 3;

    // What one roll decided. normalCells keeps the grid's order, row by row: it is the order of the round's
    // hex list, of the cores and of the resource passes.
    final Set<Cell> filledCells;
    final List<Cell> normalCells;
    final Map<Edge, EdgeType> edgeTypes;
    final Set<Edge> repairedConnectivityEdges;

    // Every draw of the layout comes from the one generator made here, in this order: the filled hexes, one
    // draw per pair of neighbours, the repair.
    Layout(long seed) {
        Random random = new Random(seed);

        List<Cell> cells = allCells();
        Set<Cell> filledCells =
                chooseFilledCells(random, cells, rawGridCenter(cells));

        List<Cell> normalCells = new ArrayList<>();

        for (Cell cell : cells) {
            if (!filledCells.contains(cell)) {
                normalCells.add(cell);
            }
        }

        Map<Edge, EdgeType> edgeTypes = new LinkedHashMap<>();

        for (Edge edge : uniqueEdges(normalCells)) {
            edgeTypes.put(edge, chooseEdgeType(random));
        }

        Set<Edge> repairedConnectivityEdges =
                ensureTraversableConnectivity(normalCells, edgeTypes, random);

        this.filledCells = filledCells;
        this.normalCells = normalCells;
        this.edgeTypes = edgeTypes;
        this.repairedConnectivityEdges = repairedConnectivityEdges;
    }

    List<HexSlot> startHexSlots(
            Map<Cell, Point> centers,
            List<Cell> normalCells,
            Set<Cell> filledCells
    ) {
        List<HexSlot> slots = new ArrayList<>();

        for (Cell cell : normalCells) {
            Point center = centers.get(cell);
            int protectedSides = protectedStartSides(cell, filledCells);

            slots.add(
                    new HexSlot(
                            cell.col,
                            cell.row,
                            center.x,
                            center.y,
                            protectedSides
                    )
            );
        }

        return slots;
    }

    /**
     * Location-only hex slots for the filled (wall) hexes. They own no core and
     * never take part in ownership or victory; the round system uses them only
     * so a unit sitting over a wall hex is recognised as inside that hex rather
     * than snapped to a possibly-non-adjacent normal hex (see
     * {@code TeamManager.locationHexes}). {@code protectedSides} is irrelevant
     * here, so it is left 0.
     */
    List<HexSlot> filledHexSlots(
            Map<Cell, Point> centers,
            Set<Cell> filledCells
    ) {
        List<HexSlot> slots = new ArrayList<>();

        for (Cell cell : filledCells) {
            Point center = centers.get(cell);
            slots.add(new HexSlot(cell.col, cell.row, center.x, center.y, 0));
        }

        return slots;
    }

    private int protectedStartSides(Cell cell, Set<Cell> filledCells) {
        int protectedSides = 0;

        for (Cell neighbour : neighbourSlots(cell)) {
            if (!validCell(neighbour) || filledCells.contains(neighbour)) {
                protectedSides++;
            }
        }

        return protectedSides;
    }

    private Point rawGridCenter(List<Cell> cells) {
        int sumX = 0;
        int sumY = 0;

        for (Cell cell : cells) {
            Point point = rawCenter(cell);
            sumX += point.x;
            sumY += point.y;
        }

        return new Point(sumX / cells.size(), sumY / cells.size());
    }

    private double centreFilledHexBonus(Cell cell, Point gridCenter) {
        Point point = rawCenter(cell);

        int deltaX = point.x - gridCenter.x;
        int deltaY = point.y - gridCenter.y;
        int distanceSquared = deltaX * deltaX + deltaY * deltaY;

        if (distanceSquared >= CENTER_BONUS_RADIUS_SQUARED) {
            return 0.0;
        }

        double centreFactor =
                1.0 - distanceSquared / (double) CENTER_BONUS_RADIUS_SQUARED;

        return CENTER_FILLED_HEX_BONUS * centreFactor;
    }

    private Set<Cell> chooseFilledCells(
            Random random,
            List<Cell> cells,
            Point gridCenter
    ) {
        Set<Cell> filled = new HashSet<>();

        List<Cell> candidates = new ArrayList<>(cells);
        Collections.shuffle(candidates, random);

        for (Cell cell : candidates) {
            int ring = borderDistance(cell);

            double chance = ring == 0
                    ? FILLED_HEX_BORDER_CHANCE
                    : ring == 1
                      ? FILLED_HEX_SECOND_RING_CHANCE
                      : FILLED_HEX_INNER_CHANCE;

            chance += centreFilledHexBonus(cell, gridCenter);

            if (random.nextDouble() < chance) {
                tryAddFilledCell(filled, cell, cells);
            }
        }

        List<Cell> borderStarts = new ArrayList<>();
        for (Cell cell : filled) {
            if (borderDistance(cell) == 0) {
                borderStarts.add(cell);
            }
        }

        Collections.shuffle(borderStarts, random);

        for (Cell start : borderStarts) {
            if (random.nextDouble() >= CHAIN_START_CHANCE) {
                continue;
            }

            Cell current = start;

            for (int step = 0; step < CHAIN_MAX_LENGTH - 1; step++) {
                List<Cell> inward = new ArrayList<>();

                for (Cell neighbour : neighbors(current)) {
                    if (
                            borderDistance(neighbour) > borderDistance(current)
                                    && !filled.contains(neighbour)
                    ) {
                        inward.add(neighbour);
                    }
                }

                Collections.shuffle(inward, random);

                if (inward.isEmpty() || random.nextDouble() >= CHAIN_CONTINUE_CHANCE) {
                    break;
                }

                boolean accepted = false;

                for (Cell candidate : inward) {
                    if (tryAddFilledCell(filled, candidate, cells)) {
                        current = candidate;
                        accepted = true;
                        break;
                    }
                }

                if (!accepted) {
                    break;
                }
            }
        }

        /*
         * Chance-based generation may occasionally produce too few filled
         * rooms. Add random connectivity-safe candidates until the configured
         * minimum is reached.
         */
        if (filled.size() < MIN_FILLED_HEXES) {
            List<Cell> minimumCandidates = new ArrayList<>(cells);
            Collections.shuffle(minimumCandidates, random);

            boolean added;

            do {
                added = false;

                for (Cell candidate : minimumCandidates) {
                    if (
                            filled.size() >= MIN_FILLED_HEXES
                                    || filled.contains(candidate)
                    ) {
                        continue;
                    }

                    if (tryAddFilledCell(filled, candidate, cells)) {
                        added = true;
                    }
                }
            } while (
                    filled.size() < MIN_FILLED_HEXES
                            && added
            );

            if (filled.size() < MIN_FILLED_HEXES) {
                throw new IllegalStateException(
                        "Could not place the configured minimum of "
                                + MIN_FILLED_HEXES
                                + " filled hexes without disconnecting the map."
                );
            }
        }

        return filled;
    }

    private boolean tryAddFilledCell(Set<Cell> filled, Cell candidate, List<Cell> cells) {
        /*
         * Extinction always ends with the center plus its six neighbors.
         * These seven cells must therefore never become procedural filled
         * rooms during map generation.
         */
        if (isExtinctionFinalCell(candidate)) {
            return false;
        }

        if (filled.contains(candidate)) {
            return true;
        }

        if (filled.size() >= MAX_FILLED_HEXES) {
            return false;
        }

        Set<Cell> proposed = new HashSet<>(filled);
        proposed.add(candidate);

        List<Cell> normal = new ArrayList<>();
        for (Cell cell : cells) {
            if (!proposed.contains(cell)) {
                normal.add(cell);
            }
        }

        if (graphIsConnected(normal)) {
            filled.add(candidate);
            return true;
        }

        return false;
    }

    private boolean isExtinctionFinalCell(Cell candidate) {
        Cell center = new Cell(SHORT_ROW_COLS / 2, ROWS / 2);

        return gridDistance(candidate, center) <= 1;
    }

    private int gridDistance(Cell start, Cell target) {
        if (start.equals(target)) {
            return 0;
        }

        Deque<CellStep> queue = new ArrayDeque<>();
        Set<Cell> visited = new HashSet<>();

        queue.addLast(new CellStep(start, 0));
        visited.add(start);

        while (!queue.isEmpty()) {
            CellStep step = queue.removeFirst();

            for (Cell neighbour : neighbors(step.cell)) {
                if (!visited.add(neighbour)) {
                    continue;
                }

                int distance = step.distance + 1;

                if (neighbour.equals(target)) {
                    return distance;
                }

                queue.addLast(new CellStep(neighbour, distance));
            }
        }

        return Integer.MAX_VALUE;
    }

    private boolean graphIsConnected(List<Cell> cells) {
        if (cells.isEmpty()) {
            return false;
        }

        Set<Cell> cellSet = new HashSet<>(cells);
        Set<Cell> visited = new HashSet<>();
        Deque<Cell> stack = new ArrayDeque<>();

        Cell start = cells.get(0);
        visited.add(start);
        stack.push(start);

        while (!stack.isEmpty()) {
            Cell current = stack.pop();

            for (Cell neighbour : neighbors(current)) {
                if (cellSet.contains(neighbour) && visited.add(neighbour)) {
                    stack.push(neighbour);
                }
            }
        }

        return visited.size() == cellSet.size();
    }

    private Set<Edge> ensureTraversableConnectivity(
            List<Cell> normalCells,
            Map<Edge, EdgeType> edgeTypes,
            Random random
    ) {
        /*
         * First, every normal-normal edge is rolled with the normal 25/25/25/25
         * probabilities. Only if this creates separated sectors do we repair the
         * minimum number of crossing edges by converting them to OPEN or PASSAGE.
         * This keeps the visible result much closer to the requested equal
         * distribution than forcing an entire spanning tree up front.
         */
        Set<Edge> repairedEdges = new HashSet<>();

        while (true) {
            Map<Cell, Integer> componentByCell =
                    traversableComponents(normalCells, edgeTypes);

            int componentCount = 0;
            for (int component : componentByCell.values()) {
                componentCount = Math.max(componentCount, component + 1);
            }

            if (componentCount <= 1) {
                return repairedEdges;
            }

            List<Edge> crossingEdges = new ArrayList<>();

            for (Edge edge : edgeTypes.keySet()) {
                int firstComponent = componentByCell.get(edge.a);
                int secondComponent = componentByCell.get(edge.b);

                if (firstComponent != secondComponent) {
                    crossingEdges.add(edge);
                }
            }

            if (crossingEdges.isEmpty()) {
                throw new IllegalStateException(
                        "Could not repair map connectivity although normal hexes should be connected."
                );
            }

            Edge chosen = crossingEdges.get(random.nextInt(crossingEdges.size()));
            edgeTypes.put(chosen, chooseTraversableEdgeType(random));
            repairedEdges.add(chosen);
        }
    }

    private Map<Cell, Integer> traversableComponents(
            List<Cell> normalCells,
            Map<Edge, EdgeType> edgeTypes
    ) {
        Map<Cell, List<Cell>> traversableNeighbours = new HashMap<>();

        for (Cell cell : normalCells) {
            traversableNeighbours.put(cell, new ArrayList<>());
        }

        for (Map.Entry<Edge, EdgeType> entry : edgeTypes.entrySet()) {
            if (!isTraversable(entry.getValue())) {
                continue;
            }

            Edge edge = entry.getKey();
            traversableNeighbours.get(edge.a).add(edge.b);
            traversableNeighbours.get(edge.b).add(edge.a);
        }

        Map<Cell, Integer> componentByCell = new HashMap<>();
        int nextComponent = 0;

        for (Cell start : normalCells) {
            if (componentByCell.containsKey(start)) {
                continue;
            }

            Deque<Cell> stack = new ArrayDeque<>();
            stack.push(start);
            componentByCell.put(start, nextComponent);

            while (!stack.isEmpty()) {
                Cell current = stack.pop();

                for (Cell neighbour : traversableNeighbours.get(current)) {
                    if (!componentByCell.containsKey(neighbour)) {
                        componentByCell.put(neighbour, nextComponent);
                        stack.push(neighbour);
                    }
                }
            }

            nextComponent++;
        }

        return componentByCell;
    }

    private boolean isTraversable(EdgeType edgeType) {
        return edgeType == EdgeType.OPEN || edgeType == EdgeType.PASSAGE;
    }

    private Set<Edge> uniqueEdges(List<Cell> cells) {
        Set<Cell> cellSet = new HashSet<>(cells);
        Set<Edge> edges = new HashSet<>();

        for (Cell cell : cells) {
            for (Cell neighbour : neighbors(cell)) {
                if (cellSet.contains(neighbour)) {
                    edges.add(Edge.of(cell, neighbour));
                }
            }
        }

        return edges;
    }

    private EdgeType chooseTraversableEdgeType(Random random) {
        double open = openChance();
        double passage = passageChance();
        double total = open + passage;

        /*
         * Connectivity repair always needs a traversable edge. If both
         * traversable weights were intentionally configured to zero, use a
         * passage as the least-open repair fallback.
         */
        if (total <= 0d) {
            return EdgeType.PASSAGE;
        }

        return random.nextDouble() * total < open
                ? EdgeType.OPEN
                : EdgeType.PASSAGE;
    }

    private EdgeType chooseEdgeType(Random random) {
        double value = random.nextDouble();

        if (value < fullWallChance()) {
            return EdgeType.FULL;
        }

        value -= fullWallChance();

        if (value < smallWallChance()) {
            return EdgeType.THIN;
        }

        value -= smallWallChance();

        if (value < openChance()) {
            return EdgeType.OPEN;
        }

        return EdgeType.PASSAGE;
    }

    // The four wall settings as chances between 0 and 1.
    private static double fullWallChance() {
        return Config.fullWallPercent / 100d;
    }

    private static double smallWallChance() {
        return Config.smallWallPercent / 100d;
    }

    private static double openChance() {
        return Config.openPercent / 100d;
    }

    private static double passageChance() {
        return Config.passagePercent / 100d;
    }

    Map<Cell, Point> translatedCenters(int worldWidth, int worldHeight) {
        int minRawX = Integer.MAX_VALUE;
        int maxRawX = Integer.MIN_VALUE;
        int minRawY = Integer.MAX_VALUE;
        int maxRawY = Integer.MIN_VALUE;

        for (Cell cell : allCells()) {
            Point raw = rawCenter(cell);
            minRawX = Math.min(minRawX, raw.x);
            maxRawX = Math.max(maxRawX, raw.x);
            minRawY = Math.min(minRawY, raw.y);
            maxRawY = Math.max(maxRawY, raw.y);
        }

        int gridWidth = maxRawX - minRawX + OUTER_RADIUS * 2 + OUTER_BUFFER * 2 + 1;
        int gridHeight = maxRawY - minRawY + OUTER_RADIUS * 2 + OUTER_BUFFER * 2 + 1;

        int originX = (worldWidth - gridWidth) / 2 + OUTER_BUFFER + OUTER_RADIUS - minRawX;
        int originY = (worldHeight - gridHeight) / 2 + OUTER_BUFFER + OUTER_RADIUS - minRawY;

        Map<Cell, Point> centers = new HashMap<>();

        for (Cell cell : allCells()) {
            Point raw = rawCenter(cell);
            centers.put(cell, new Point(originX + raw.x, originY + raw.y));
        }

        return centers;
    }

    static int minimumWorldWidth() {
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;

        for (Cell cell : allCells()) {
            int x = rawCenter(cell).x;
            min = Math.min(min, x);
            max = Math.max(max, x);
        }

        return max - min + OUTER_RADIUS * 2 + OUTER_BUFFER * 2 + 1;
    }

    static int minimumWorldHeight() {
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;

        for (Cell cell : allCells()) {
            int y = rawCenter(cell).y;
            min = Math.min(min, y);
            max = Math.max(max, y);
        }

        return max - min + OUTER_RADIUS * 2 + OUTER_BUFFER * 2 + 1;
    }

    private static int colsForRow(int row) {
        return row % 2 == 0 ? SHORT_ROW_COLS : LONG_ROW_COLS;
    }

    private static List<Cell> allCells() {
        List<Cell> cells = new ArrayList<>();

        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < colsForRow(row); col++) {
                cells.add(new Cell(col, row));
            }
        }

        return cells;
    }

    private List<Cell> neighbourSlots(Cell cell) {
        List<Cell> slots = new ArrayList<>();

        slots.add(new Cell(cell.col - 1, cell.row));
        slots.add(new Cell(cell.col + 1, cell.row));

        /*
         * Short rows contain 7 cores and are shifted 37 tiles to the right.
         * Long rows contain 8 cores and start 37 tiles further left.
         * This centers the pattern:
         *   7
         *  8
         *   7
         *  8
         */
        if (cell.row % 2 == 0) {
            // Short shifted row -> adjacent long rows.
            slots.add(new Cell(cell.col, cell.row - 1));
            slots.add(new Cell(cell.col + 1, cell.row - 1));
            slots.add(new Cell(cell.col, cell.row + 1));
            slots.add(new Cell(cell.col + 1, cell.row + 1));
        } else {
            // Long unshifted row -> adjacent short rows.
            slots.add(new Cell(cell.col - 1, cell.row - 1));
            slots.add(new Cell(cell.col, cell.row - 1));
            slots.add(new Cell(cell.col - 1, cell.row + 1));
            slots.add(new Cell(cell.col, cell.row + 1));
        }

        return slots;
    }

    private List<Cell> neighbors(Cell cell) {
        List<Cell> neighbors = new ArrayList<>();

        for (Cell candidate : neighbourSlots(cell)) {
            if (validCell(candidate)) {
                neighbors.add(candidate);
            }
        }

        return neighbors;
    }

    private boolean validCell(Cell cell) {
        return cell.row >= 0
                && cell.row < ROWS
                && cell.col >= 0
                && cell.col < colsForRow(cell.row);
    }

    private int borderDistance(Cell cell) {
        return Math.min(
                Math.min(cell.col, colsForRow(cell.row) - 1 - cell.col),
                Math.min(cell.row, ROWS - 1 - cell.row)
        );
    }

    private static Point rawCenter(Cell cell) {
        return new Point(
                cell.col * HORIZONTAL_DX + (cell.row % 2 == 0 ? DIAGONAL_DX : 0),
                cell.row * DIAGONAL_DY
        );
    }

    enum EdgeType {
        FULL,
        THIN,
        OPEN,
        PASSAGE
    }

    // Cell and Edge stay records with exactly these components in this order: two hash sets are walked in the
    // order of their hash, and that order decides which hex starts a chain and which wall gets which draw.
    record Cell(int col, int row) {
    }

    private record CellStep(Cell cell, int distance) {
    }

    record Point(int x, int y) {
    }

    record Edge(Cell a, Cell b) {
        private static Edge of(Cell first, Cell second) {
            if (
                    first.row < second.row
                            || (first.row == second.row && first.col <= second.col)
            ) {
                return new Edge(first, second);
            }

            return new Edge(second, first);
        }
    }
}
