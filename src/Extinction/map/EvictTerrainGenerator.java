package Extinction.map;

import Extinction.map.Layout.Cell;
import Extinction.map.Layout.Point;
import Extinction.round.CoreCapture.CoreMarkerFloor;
import Extinction.round.TeamManager;
import Extinction.round.HexGrid.HexSlot;

import Extinction.Config;

import arc.util.Log;
import arc.Events;
import mindustry.Vars;
import mindustry.content.Blocks;
import mindustry.game.Team;
import mindustry.gen.Call;
import mindustry.world.Tile;
import mindustry.world.Block;
import mindustry.game.EventType.WorldLoadEvent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Procedural Evict terrain generation.
 * This class owns geometry, wall templates, resources and neutral core
 * placement. It deliberately does not manage players, captures or round resets.
 */
public final class EvictTerrainGenerator {

    public boolean refreshingWorldIndexes = false;

    /**
     * Generates a round onto the currently loaded world.
     *
     * @param syncToClients when {@code true}, the freshly generated terrain is
     *                      pushed to connected clients tile-by-tile via {@code Call.setTile*}.
     *                      Pass {@code false} when generation runs inside a world (re)load: the
     *                      server's own world snapshot already carries the generated terrain to
     *                      clients, so the extra per-tile flood is redundant and - layered on top
     *                      of the snapshot stream - is what overflows client connections and
     *                      drops them with "(error)" at match end. Only in-place regeneration
     *                      (oregen gen on a live map) needs the per-tile push,
     *                      because no fresh snapshot is sent there.
     */
    public GeneratedRound generate(long seed, boolean syncToClients) {
        if (
                Vars.world == null
                        || Vars.world.width() <= 0
                        || Vars.world.height() <= 0
        ) {
            throw new IllegalStateException(
                    "No map is loaded. Host a sufficiently large blank test map first."
            );
        }

        int worldWidth = Vars.world.width();
        int worldHeight = Vars.world.height();

        if (
                worldWidth < Layout.minimumWorldWidth()
                        || worldHeight < Layout.minimumWorldHeight()
        ) {
            throw new IllegalStateException(
                    "Base map is too small. Required: at least "
                            + Layout.minimumWorldWidth()
                            + "x"
                            + Layout.minimumWorldHeight()
                            + " tiles. Loaded: "
                            + worldWidth
                            + "x"
                            + worldHeight
                            + "."
            );
        }

        Layout layout = new Layout(seed);

        Map<Cell, Point> centers =
                layout.translatedCenters(worldWidth, worldHeight);

        boolean[][] walls =
                Walls.build(worldWidth, worldHeight, centers, layout.normalCells, layout.edgeTypes);

        applyTerrainToWorld(walls);

        ResourceGenerator.Summary resourceSummary =
                ResourceGenerator.generate(
                        seed,
                        resourceCenters(centers, layout.normalCells)
                );

        placeNucleusCores(centers, layout.normalCells);
        recomputeStaticDarkness();

        if (syncToClients) {
            syncGeneratedWorld();
        } else {
            Log.info(
                    "[EvictMapGenerator] Skipped per-tile client sync; the world (re)load snapshot carries the generated terrain."
            );
        }

        return new GeneratedRound(
                layout.startHexSlots(centers, layout.normalCells, layout.filledCells),
                layout.filledHexSlots(centers, layout.filledCells),
                layout.normalCells.size(),
                layout.filledCells.size(),
                layout.repairedConnectivityEdges.size(),
                resourceSummary
        );
    }

    public void refreshWorldIndexes() {
        refreshingWorldIndexes = true;

        try {
            Events.fire(new WorldLoadEvent());

            Log.info(
                    "[EvictMapGenerator] Rebuilt vanilla world indexes after runtime terrain generation."
            );
        } finally {
            refreshingWorldIndexes = false;
        }
    }

    public void logStatus() {
        Log.info(
                "[EvictMapGenerator] grid: @ staggered rows, alternating @ / @ hexes",
                Layout.ROWS,
                Layout.SHORT_ROW_COLS,
                Layout.LONG_ROW_COLS
        );

        Log.info(
                "[EvictMapGenerator] required map size: at least @x@ tiles",
                Layout.minimumWorldWidth(),
                Layout.minimumWorldHeight()
        );

        Log.info(
                "[EvictMapGenerator] geometry: outerRadius=@, outerDiameter=@, horizontalCenterDistance=@ coordinates / @ tiles counted inclusively",
                Layout.OUTER_RADIUS,
                Layout.OUTER_RADIUS * 2 + 1,
                Layout.HORIZONTAL_DX,
                Layout.HORIZONTAL_DX + 1
        );

        Log.info(
                "[EvictMapGenerator] geometry: horizontal grey connection band derives to @ tiles, passage opening width=@",
                Walls.horizontalGreyBandWidth(),
                Walls.PASSAGE_WIDTH
        );

        Log.info(
                "[EvictMapGenerator] filled hexes: min=@, max=@, centre bonus up to @% within @ tiles",
                Layout.MIN_FILLED_HEXES,
                Layout.MAX_FILLED_HEXES,
                percent(Layout.CENTER_FILLED_HEX_BONUS),
                Layout.CENTER_BONUS_RADIUS
        );

        Log.info(
                "[EvictMapGenerator] resources: @",
                ResourceGenerator.presetDescription()
        );

        Log.info(
                "[EvictMapGenerator] edge weights: @",
                Config.compactWallSettings()
        );
    }

    public record GeneratedRound(
            List<HexSlot> slots,
            List<HexSlot> filledSlots,
            int normalHexes,
            int filledHexes,
            int repairedConnectivityEdges,
            ResourceGenerator.Summary resources
    ) {
    }

    private void applyTerrainToWorld(boolean[][] walls) {
        int width = Vars.world.width();
        int height = Vars.world.height();

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                Tile tile = Vars.world.tile(x, y);

                // Clear ores / overlays and make all floors Dark Sand.
                Tile.setFloor(tile, Blocks.darksand, Blocks.air);

                // Replace every previous editor block too, including the one
                // temporary shard core used only to make the base map hostable.
                tile.setBlock(walls[y][x] ? Blocks.dirtWall : Blocks.air);
            }
        }
    }

    private void recomputeStaticDarkness() {
        Vars.world.addDarkness(Vars.world.tiles);
    }

    private void syncGeneratedWorld() {
        Map<Block, List<Integer>> floorPositionsByBlock =
                new LinkedHashMap<>();
        Map<Block, List<Integer>> overlayPositionsByBlock =
                new LinkedHashMap<>();
        Map<BlockSyncKey, List<Integer>> blockPositionsByKey =
                new LinkedHashMap<>();

        for (Tile tile : Vars.world.tiles) {
            if (tile == null) {
                continue;
            }

            floorPositionsByBlock
                    .computeIfAbsent(tile.floor(), ignored -> new ArrayList<>())
                    .add(tile.pos());

            if (tile.overlay() != Blocks.air) {
                overlayPositionsByBlock
                        .computeIfAbsent(tile.overlay(), ignored -> new ArrayList<>())
                        .add(tile.pos());
            }

            if (shouldSyncBlockPosition(tile)) {
                blockPositionsByKey
                        .computeIfAbsent(
                                new BlockSyncKey(tile.block(), tile.team()),
                                ignored -> new ArrayList<>()
                        )
                        .add(tile.pos());
            }
        }

        for (Map.Entry<Block, List<Integer>> entry : floorPositionsByBlock.entrySet()) {
            Call.setTileFloors(entry.getKey(), positions(entry.getValue()));
        }

        for (Map.Entry<Block, List<Integer>> entry : overlayPositionsByBlock.entrySet()) {
            Call.setTileOverlays(entry.getKey(), positions(entry.getValue()));
        }

        for (Map.Entry<BlockSyncKey, List<Integer>> entry : blockPositionsByKey.entrySet()) {
            BlockSyncKey key = entry.getKey();
            Call.setTileBlocks(
                    key.block,
                    key.team,
                    positions(entry.getValue())
            );
        }

        Log.info(
                "[EvictMapGenerator] Synced generated terrain to clients in @ floor groups, @ overlay groups and @ block groups.",
                floorPositionsByBlock.size(),
                overlayPositionsByBlock.size(),
                blockPositionsByKey.size()
        );
    }

    private int[] positions(List<Integer> positions) {
        int[] result = new int[positions.size()];

        for (int i = 0; i < positions.size(); i++) {
            result[i] = positions.get(i);
        }

        return result;
    }

    private boolean shouldSyncBlockPosition(Tile tile) {
        Block block = tile.block();
        return block.size <= 1 || tile.isCenter();
    }

    private List<ResourceGenerator.HexCenter> resourceCenters(
            Map<Cell, Point> centers,
            List<Cell> normalCells
    ) {
        List<ResourceGenerator.HexCenter> result = new ArrayList<>();

        for (Cell cell : normalCells) {
            Point center = centers.get(cell);
            result.add(new ResourceGenerator.HexCenter(center.x(), center.y()));
        }

        return result;
    }

    private void placeNucleusCores(
            Map<Cell, Point> centers,
            List<Cell> normalCells
    ) {
        /*
         * Every unclaimed Nucleus starts as Fallen team #14.
         * A first-time player later claims one safe random start hex and
         * receives a unique personal team.
         */
        for (Cell cell : normalCells) {
            Point center = centers.get(cell);
            Tile tile = Vars.world.tile(center.x(), center.y());

            if (tile == null) {
                throw new IllegalStateException(
                        "Core center is outside the loaded world at "
                                + center.x() + "," + center.y() + "."
                );
            }

            CoreMarkerFloor.place(center.x(), center.y());
            tile.setBlock(Blocks.coreNucleus, TeamManager.FALLEN_TEAM);
        }
    }

    private String percent(@SuppressWarnings("SameParameterValue") double value) {
        return String.format("%.2f", value * 100.0);
    }

    private record BlockSyncKey(Block block, Team team) {
    }

}
