// The layout turned into wall tiles: every tile's zone, then one template per pair of neighbouring hexes.
package Extinction.map;

import Extinction.map.Layout.Cell;
import Extinction.map.Layout.Edge;
import Extinction.map.Layout.EdgeType;
import Extinction.map.Layout.Point;
import Extinction.round.HexGrid;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class Walls {

    private static final int OUTER_RADIUS = HexGrid.HEX_RADIUS;

    // Width of the open doorway cut across PASSAGE walls.
    // This is independent of the wall thickness. The wall thickness itself
    // is derived automatically from circle radius, core spacing and polygon.
    static final int PASSAGE_WIDTH = 7;

    /**
     * Mirrored inner guaranteed-floor polygon.
     * Reference center: (739, 168)
     * Updated points:
     * - middle left:          (-34,  0)
     * - upper-left side:      (-34, 20)
     * - upper-left top:       ( -4, 38)
     * - middle top:           (  0, 38)
     * These are the former polygon points shifted one tile farther
     * away from the center on each applicable axis.
     */
    private static final Point[] INNER_POLYGON = new Point[]{
            new Point(-34, 0),
            new Point(-34, 20),
            new Point(-4, 38),
            new Point(0, 38),
            new Point(4, 38),
            new Point(34, 20),
            new Point(34, 0),
            new Point(34, -20),
            new Point(4, -38),
            new Point(0, -38),
            new Point(-4, -38),
            new Point(-34, -20)
    };

    private Walls() {
    }

    // The wall map of one layout: true where a tile is wall.
    static boolean[][] build(
            int worldWidth,
            int worldHeight,
            Map<Cell, Point> centers,
            List<Cell> normalCells,
            Map<Edge, EdgeType> edgeTypes
    ) {
        byte[][] zones =
                createZoneMap(worldWidth, worldHeight, centers, normalCells);

        boolean[][] walls =
                createWallMap(worldWidth, worldHeight, zones);

        applyConnectionTemplates(walls, zones, centers, edgeTypes);

        return walls;
    }

    private static byte[][] createZoneMap(
            int width,
            int height,
            Map<Cell, Point> centers,
            List<Cell> normalCells
    ) {
        // 0 = outside all active circles: fixed Dirt Wall
        // 1 = inside a circle, outside all inner polygons: variable gray zone
        // 2 = inside an inner polygon: guaranteed Dark Sand
        byte[][] zones = new byte[height][width];

        for (Cell cell : normalCells) {
            Point center = centers.get(cell);

            int minX = Math.max(0, center.x() - OUTER_RADIUS);
            int maxX = Math.min(width - 1, center.x() + OUTER_RADIUS);
            int minY = Math.max(0, center.y() - OUTER_RADIUS);
            int maxY = Math.min(height - 1, center.y() + OUTER_RADIUS);

            for (int y = minY; y <= maxY; y++) {
                for (int x = minX; x <= maxX; x++) {
                    int dx = x - center.x();
                    int dy = y - center.y();

                    if (dx * dx + dy * dy <= OUTER_RADIUS * OUTER_RADIUS && zones[y][x] == 0) {
                        zones[y][x] = 1;
                    }
                }
            }

            for (int y = minY; y <= maxY; y++) {
                for (int x = minX; x <= maxX; x++) {
                    // Red zone is hard-locked:
                    // tiles outside every outer circle stay Dirt Wall forever.
                    // The inner polygon may only turn a tile into guaranteed
                    // floor when that tile was already reached by a circle.
                    if (
                            zones[y][x] != 0
                                    && pointInsideTranslatedInnerPolygon(x, y, center)
                    ) {
                        zones[y][x] = 2;
                    }
                }
            }
        }

        return zones;
    }

    private static boolean[][] createWallMap(int width, int height, byte[][] zones) {
        boolean[][] walls = new boolean[height][width];

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                // Outside every active outer circle is fixed Dirt Wall.
                // Everything reached by a circle starts as floor. Connection
                // templates add walls only between two normal neighboring hexes.
                // This makes all map-border and full-hex-facing sides perfectly round.
                walls[y][x] = zones[y][x] == 0;
            }
        }

        return walls;
    }

    private static void applyConnectionTemplates(
            boolean[][] walls,
            byte[][] zones,
            Map<Cell, Point> centers,
            Map<Edge, EdgeType> edgeTypes
    ) {
        /*
         * Important raster rule:
         * Mindustry uses square tiles. Several gray edge regions touch each other
         * near the red triangle tips. The previous prototype let multiple edges
         * edit the same tile. The edge processed last could therefore slightly
         * distort a neighboring triangle.
         * Now every editable gray tile is assigned to exactly one edge first.
         * Afterwards each template edits only its own fixed tile mask.
         */
        Map<Edge, Set<TilePoint>> tilesByEdge =
                buildOwnedEdgeMasks(zones, centers, edgeTypes.keySet());

        for (Map.Entry<Edge, EdgeType> entry : edgeTypes.entrySet()) {
            Edge edge = entry.getKey();
            EdgeType edgeType = entry.getValue();
            Set<TilePoint> mask = tilesByEdge.getOrDefault(edge, Collections.emptySet());

            switch (edgeType) {
                case FULL -> {
                    for (TilePoint point : mask) {
                        walls[point.y][point.x] = true;
                    }
                }

                case OPEN -> {
                    for (TilePoint point : mask) {
                        walls[point.y][point.x] = false;
                    }
                }

                case PASSAGE -> applyPassageTemplate(walls, centers, edge, mask);

                case THIN -> applyOneTileThinWallTemplate(walls, centers, edge, mask);
            }
        }
    }

    private static Map<Edge, Set<TilePoint>> buildOwnedEdgeMasks(
            byte[][] zones,
            Map<Cell, Point> centers,
            Set<Edge> edges
    ) {
        int height = zones.length;
        int width = zones[0].length;

        List<Edge> orderedEdges = new ArrayList<>(edges);
        orderedEdges.sort(edgeComparator());

        Map<Edge, Set<TilePoint>> tilesByEdge = new LinkedHashMap<>();
        Map<TilePoint, EdgeOwnership> ownerByTile = new HashMap<>();

        for (Edge edge : orderedEdges) {
            tilesByEdge.put(edge, new LinkedHashSet<>());

            Point a = centers.get(edge.a());
            Point b = centers.get(edge.b());

            double dx = b.x() - a.x();
            double dy = b.y() - a.y();
            double distance = Math.hypot(dx, dy);

            double ux = dx / distance;
            double uy = dy / distance;

            double gapHalf = Math.max(0.0, distance / 2.0 - supportDistance(ux, uy));

            double middleX = (a.x() + b.x()) / 2.0;
            double middleY = (a.y() + b.y()) / 2.0;

            int reach = OUTER_RADIUS + 2;
            int minX = Math.max(0, (int) Math.floor(middleX - reach));
            int maxX = Math.min(width - 1, (int) Math.ceil(middleX + reach));
            int minY = Math.max(0, (int) Math.floor(middleY - reach));
            int maxY = Math.min(height - 1, (int) Math.ceil(middleY + reach));

            for (int y = minY; y <= maxY; y++) {
                for (int x = minX; x <= maxX; x++) {
                    if (zones[y][x] != 1) {
                        continue;
                    }

                    double relX = x - middleX;
                    double relY = y - middleY;
                    double u = relX * ux + relY * uy;

                    if (Math.abs(u) > gapHalf + 0.75) {
                        continue;
                    }

                    boolean insideA =
                            squaredDistance(x, y, a.x(), a.y()) <= OUTER_RADIUS * OUTER_RADIUS;

                    boolean insideB =
                            squaredDistance(x, y, b.x(), b.y()) <= OUTER_RADIUS * OUTER_RADIUS;

                    if (!insideA && !insideB) {
                        continue;
                    }

                    TilePoint tile = new TilePoint(x, y);
                    double score = relX * relX + relY * relY;

                    EdgeOwnership current = ownerByTile.get(tile);

                    if (
                            current == null
                                    || score < current.score - 1e-9
                                    || (
                                    Math.abs(score - current.score) <= 1e-9
                                            && edgeComparator().compare(edge, current.edge) < 0
                            )
                    ) {
                        ownerByTile.put(tile, new EdgeOwnership(edge, score));
                    }
                }
            }
        }

        for (Map.Entry<TilePoint, EdgeOwnership> entry : ownerByTile.entrySet()) {
            tilesByEdge.get(entry.getValue().edge).add(entry.getKey());
        }

        return tilesByEdge;
    }

    private static void applyOneTileThinWallTemplate(
            boolean[][] walls,
            Map<Cell, Point> centers,
            Edge edge,
            Set<TilePoint> mask
    ) {
        /*
         * A mathematically centered line can lie exactly between two tile rows.
         * Selecting every tile with distance <= 0.5 would then create a two-tile
         * wall. Instead, rasterize one digital line with Bresenham's algorithm.
         * This always produces a line exactly one tile thick.
         */
        for (TilePoint point : mask) {
            walls[point.y][point.x] = false;
        }

        if (mask.isEmpty()) {
            return;
        }

        Point a = centers.get(edge.a());
        Point b = centers.get(edge.b());

        double dx = b.x() - a.x();
        double dy = b.y() - a.y();
        double distance = Math.hypot(dx, dy);

        double vx = -dy / distance;
        double vy = dx / distance;

        double middleX = (a.x() + b.x()) / 2.0;
        double middleY = (a.y() + b.y()) / 2.0;

        TilePoint first = null;
        TilePoint last = null;
        double minimumV = Double.POSITIVE_INFINITY;
        double maximumV = Double.NEGATIVE_INFINITY;

        for (TilePoint tile : mask) {
            double v = (tile.x - middleX) * vx + (tile.y - middleY) * vy;

            if (v < minimumV) {
                minimumV = v;
                first = tile;
            }

            if (v > maximumV) {
                maximumV = v;
                last = tile;
            }
        }

        if (first == null || last == null) {
            return;
        }

        int startX = deterministicRound(middleX + minimumV * vx);
        int startY = deterministicRound(middleY + minimumV * vy);
        int endX = deterministicRound(middleX + maximumV * vx);
        int endY = deterministicRound(middleY + maximumV * vy);

        Set<TilePoint> line = rasterizeOneTileLine(startX, startY, endX, endY);

        for (TilePoint tile : line) {
            if (mask.contains(tile)) {
                walls[tile.y][tile.x] = true;
            }
        }
    }

    private static void applyPassageTemplate(
            boolean[][] walls,
            Map<Cell, Point> centers,
            Edge edge,
            Set<TilePoint> mask
    ) {
        Point a = centers.get(edge.a());
        Point b = centers.get(edge.b());

        double dx = b.x() - a.x();
        double dy = b.y() - a.y();
        double distance = Math.hypot(dx, dy);

        double vx = -dy / distance;
        double vy = dx / distance;

        double middleX = (a.x() + b.x()) / 2.0;
        double middleY = (a.y() + b.y()) / 2.0;

        for (TilePoint tile : mask) {
            double v = (tile.x - middleX) * vx + (tile.y - middleY) * vy;

            walls[tile.y][tile.x] = !(Math.abs(v) < PASSAGE_WIDTH / 2.0);
        }
    }

    private static Set<TilePoint> rasterizeOneTileLine(
            int startX,
            int startY,
            int endX,
            int endY
    ) {
        Set<TilePoint> line = new LinkedHashSet<>();

        int x = startX;
        int y = startY;

        int deltaX = Math.abs(endX - startX);
        int deltaY = Math.abs(endY - startY);

        int stepX = startX < endX ? 1 : -1;
        int stepY = startY < endY ? 1 : -1;

        int error = deltaX - deltaY;

        while (true) {
            line.add(new TilePoint(x, y));

            if (x == endX && y == endY) {
                break;
            }

            int doubledError = error * 2;

            if (doubledError > -deltaY) {
                error -= deltaY;
                x += stepX;
            }

            if (doubledError < deltaX) {
                error += deltaX;
                y += stepY;
            }
        }

        return line;
    }

    private static int deterministicRound(double value) {
        /*
         * Java's normal round() would also work most of the time, but this
         * explicitly resolves exact half-tile positions in one consistent way.
         */
        return (int) Math.floor(value + 0.5);
    }

    private static Comparator<Edge> edgeComparator() {
        return Comparator
                .comparingInt((Edge edge) -> edge.a().row())
                .thenComparingInt(edge -> edge.a().col())
                .thenComparingInt(edge -> edge.b().row())
                .thenComparingInt(edge -> edge.b().col());
    }

    private static boolean pointInsideTranslatedInnerPolygon(double x, double y, Point center) {
        double localX = x - center.x();
        double localY = y - center.y();

        boolean inside = false;

        for (int i = 0, j = INNER_POLYGON.length - 1; i < INNER_POLYGON.length; j = i++) {
            Point current = INNER_POLYGON[i];
            Point previous = INNER_POLYGON[j];

            if (pointOnSegment(localX, localY, previous.x(), previous.y(), current.x(), current.y())) {
                return true;
            }

            boolean intersects = (current.y() > localY) != (previous.y() > localY);

            if (intersects) {
                double intersectionX =
                        (previous.x() - current.x()) * (localY - current.y())
                                / (double) (previous.y() - current.y())
                                + current.x();

                if (localX <= intersectionX) {
                    inside = !inside;
                }
            }
        }

        return inside;
    }

    private static boolean pointOnSegment(
            double x,
            double y,
            double x1,
            double y1,
            double x2,
            double y2
    ) {
        double cross = (x - x1) * (y2 - y1) - (y - y1) * (x2 - x1);

        if (Math.abs(cross) > 1e-9) {
            return false;
        }

        return x >= Math.min(x1, x2) - 1e-9
                && x <= Math.max(x1, x2) + 1e-9
                && y >= Math.min(y1, y2) - 1e-9
                && y <= Math.max(y1, y2) + 1e-9;
    }

    private static double supportDistance(double directionX, double directionY) {
        double max = Double.NEGATIVE_INFINITY;

        for (Point point : INNER_POLYGON) {
            max = Math.max(max, point.x() * directionX + point.y() * directionY);
        }

        return max;
    }

    private static int squaredDistance(int x1, int y1, int x2, int y2) {
        int dx = x1 - x2;
        int dy = y1 - y2;
        return dx * dx + dy * dy;
    }

    static int horizontalGreyBandWidth() {
        /*
         * The horizontal variable zone is everything strictly between the
         * guaranteed-floor polygons of two neighboring cores.
         * With the current values:
         *   coordinate distance = 74
         *   inner polygon reaches 34 tiles toward its neighbor on each side
         *   gray band = 74 - 34 - 34 - 1 = 5 tiles
         * The -1 accounts for inclusive tile coordinates.
         */
        return Layout.HORIZONTAL_DX - 2 * supportDistance(1.0, 0.0) < 1.0
                ? 0
                : (int) Math.round(Layout.HORIZONTAL_DX - 2 * supportDistance(1.0, 0.0) - 1.0);
    }

    private record TilePoint(int x, int y) {
    }

    private record EdgeOwnership(Edge edge, double score) {
    }
}
