// The six ores: one noise field each over the whole map, then the few tiles every hex is guaranteed.
package Extinction.map;

import Extinction.Config;
import Extinction.map.ResourceGenerator.Candidate;
import Extinction.map.ResourceGenerator.CorrectionCounter;
import Extinction.map.ResourceGenerator.HexCenter;
import Extinction.map.ResourceGenerator.NoisePreset;
import Extinction.map.ResourceGenerator.TilePoint;
import Extinction.round.HexGrid;

import mindustry.Vars;
import mindustry.content.Blocks;
import mindustry.world.Block;
import mindustry.world.Tile;

import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Random;
import java.util.Set;

final class Ores {

    // ---------------------------------------------------------------------
    // Placement masks
    // ---------------------------------------------------------------------

    // Ore may generate anywhere inside the playable hex circle.
    private static final int ORE_MAX_RADIUS = HexGrid.HEX_RADIUS;
    private static final int ORE_MAX_RADIUS_SQUARED =
            ORE_MAX_RADIUS * ORE_MAX_RADIUS;

    private static final int GUARANTEE_ORE_RADIUS = 32;
    private static final int GUARANTEE_ORE_RADIUS_SQUARED =
            GUARANTEE_ORE_RADIUS * GUARANTEE_ORE_RADIUS;

    private static final int ORE_CORE_SAFE_RADIUS = 4;
    private static final int ORE_CORE_SAFE_RADIUS_SQUARED =
            ORE_CORE_SAFE_RADIUS * ORE_CORE_SAFE_RADIUS;

    // ---------------------------------------------------------------------
    // Global warped-noise presets
    // ---------------------------------------------------------------------

    /*
     * Patch size remains close to 0.4.2 / 0.4.3.
     * New:
     * - warpStrength distorts otherwise rounded blobs
     * - richnessScale and richnessStrength create large areas that are
     *   naturally resource-rich or resource-poor
     * - small tilts make some fields slightly stretched instead of circular
     */

    /**
     * Ore settings are loaded from persistent server configuration.
     * Tilt, coordinate warp and richness modifiers stay disabled for the
     * editor-style comparison workflow. Water and tar presets remain fixed.
     */
    static NoisePreset[] createOrePresets() {
        Config.OreSettings copper =
                Config.ore(Config.OreKind.COPPER);
        Config.OreSettings lead =
                Config.ore(Config.OreKind.LEAD);
        Config.OreSettings coal =
                Config.ore(Config.OreKind.COAL);
        Config.OreSettings titanium =
                Config.ore(Config.OreKind.TITANIUM);
        Config.OreSettings thorium =
                Config.ore(Config.OreKind.THORIUM);
        Config.OreSettings scrap =
                Config.ore(Config.OreKind.SCRAP);

        return new NoisePreset[]{
                orePreset(Blocks.oreCopper, 101, copper, 125.0f),
                orePreset(Blocks.oreLead, 211, lead, 120.0f),
                orePreset(Blocks.oreCoal, 307, coal, 110.0f),
                orePreset(Blocks.oreTitanium, 401, titanium, 105.0f),
                orePreset(Blocks.oreThorium, 503, thorium, 105.0f),
                orePreset(Blocks.oreScrap, 353, scrap, 110.0f)
        };
    }

    private static NoisePreset orePreset(
            Block block,
            int seedOffset,
            Config.OreSettings settings,
            float richnessScale
    ) {
        return new NoisePreset(
                block,
                seedOffset,
                (float) settings.scale(),
                (float) settings.threshold(),
                (float) settings.octaves(),
                (float) settings.falloff(),
                0.0f,
                0.0f,
                richnessScale,
                0.0f
        );
    }

    // ---------------------------------------------------------------------
    // Tiny fairness corrections
    // ---------------------------------------------------------------------

    /**
     * Guarantees should be nearly invisible.
     * A missing ore receives only a tiny local repair.
     */
    private static final int MIN_ORE_TILES_PER_HEX = 3;
    private static final int ORE_FALLBACK_MIN_SIZE = 3;
    private static final int ORE_FALLBACK_MAX_SIZE = 5;
    private static final int ORE_FALLBACK_MAX_LOCAL_RADIUS = 3;

    private Ores() {
    }

    static void generateOreNoise(
            int seed,
            List<HexCenter> centers,
            NoisePreset preset
    ) {
        int width = Vars.world.width();
        int height = Vars.world.height();

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                Tile tile = Vars.world.tile(x, y);

                if (
                        tile == null
                                || tile.block() != Blocks.air
                                || !canCarryOreOverlay(tile)
                                || !insideOreMask(x, y, centers)
                ) {
                    continue;
                }

                if (ResourceGenerator.passesThreshold(seed, preset, x, y)) {
                    tile.setOverlay(preset.block());
                }
            }
        }
    }

    // ---------------------------------------------------------------------
    // Ore guarantees: tiny fallback only
    // ---------------------------------------------------------------------

    static void ensureEveryHexHasEveryOre(
            int seed,
            Random random,
            List<HexCenter> centers,
            CorrectionCounter corrections,
            NoisePreset[] orePresets
    ) {
        for (HexCenter center : centers) {
            for (NoisePreset preset : orePresets) {
                int existingTiles = countOreTiles(center, preset.block());

                if (existingTiles >= MIN_ORE_TILES_PER_HEX) {
                    continue;
                }

                TilePoint start = bestOreFallbackStart(
                        seed,
                        center,
                        preset,
                        false
                );

                if (start == null) {
                    start = bestOreFallbackStart(
                            seed,
                            center,
                            preset,
                            true
                    );
                }

                if (start == null) {
                    continue;
                }

                int targetSize = Math.max(
                        MIN_ORE_TILES_PER_HEX - existingTiles,
                        ResourceGenerator.inclusiveRandom(
                                random,
                                ORE_FALLBACK_MIN_SIZE,
                                ORE_FALLBACK_MAX_SIZE
                        )
                );

                int placed = growOrePatch(
                        seed,
                        preset,
                        center,
                        start,
                        targetSize,
                        ORE_FALLBACK_MAX_LOCAL_RADIUS
                );

                if (placed > 0) {
                    corrections.oreFallbackRepairs++;
                }
            }
        }
    }

    private static int countOreTiles(
            HexCenter center,
            Block oreOverlay
    ) {
        int count = 0;

        for (
                int y = center.y() - GUARANTEE_ORE_RADIUS;
                y <= center.y() + GUARANTEE_ORE_RADIUS;
                y++
        ) {
            for (
                    int x = center.x() - GUARANTEE_ORE_RADIUS;
                    x <= center.x() + GUARANTEE_ORE_RADIUS;
                    x++
            ) {
                if (!insideGuaranteeOreMaskForCenter(x, y, center)) {
                    continue;
                }

                Tile tile = Vars.world.tile(x, y);

                if (tile != null && tile.overlay() == oreOverlay) {
                    count++;
                }
            }
        }

        return count;
    }

    private static TilePoint bestOreFallbackStart(
            int seed,
            HexCenter center,
            NoisePreset preset,
            boolean allowOverwrite
    ) {
        TilePoint best = null;
        float bestNoise = -Float.MAX_VALUE;

        for (
                int y = center.y() - GUARANTEE_ORE_RADIUS;
                y <= center.y() + GUARANTEE_ORE_RADIUS;
                y++
        ) {
            for (
                    int x = center.x() - GUARANTEE_ORE_RADIUS;
                    x <= center.x() + GUARANTEE_ORE_RADIUS;
                    x++
            ) {
                TilePoint point = new TilePoint(x, y);
                Tile tile = Vars.world.tile(x, y);

                if (
                        tile == null
                                || tile.block() != Blocks.air
                                || !canCarryOreOverlay(tile)
                                || !insideGuaranteeOreMaskForCenter(x, y, center)
                                || (!allowOverwrite && tile.overlay() != Blocks.air)
                ) {
                    continue;
                }

                float noise = ResourceGenerator.sample(seed, preset, x, y);

                if (noise > bestNoise) {
                    bestNoise = noise;
                    best = point;
                }
            }
        }

        return best;
    }

    private static int growOrePatch(
            int seed,
            NoisePreset preset,
            HexCenter center,
            TilePoint start,
            int targetSize,
            @SuppressWarnings("SameParameterValue") int localRadius
    ) {
        PriorityQueue<Candidate> queue = ResourceGenerator.candidateQueue();
        Set<TilePoint> queued = new HashSet<>();
        Set<TilePoint> placed = new HashSet<>();

        queue.add(ResourceGenerator.candidate(seed, preset, start));
        queued.add(start);

        while (!queue.isEmpty() && placed.size() < targetSize) {
            TilePoint point = queue.remove().point();

            if (
                    placed.contains(point)
                            || !ResourceGenerator.insideLocalRadius(point, start, localRadius)
            ) {
                continue;
            }

            Tile tile = Vars.world.tile(point.x(), point.y());

            if (
                    tile == null
                            || tile.block() != Blocks.air
                            || !canCarryOreOverlay(tile)
                            || !insideGuaranteeOreMaskForCenter(point.x(), point.y(), center)
            ) {
                continue;
            }

            tile.setOverlay(preset.block());
            placed.add(point);

            ResourceGenerator.enqueueNeighbours(seed, preset, point, queue, queued);
        }

        return placed.size();
    }

    // ---------------------------------------------------------------------
    // Placement masks
    // ---------------------------------------------------------------------

    private static boolean insideOreMask(
            int x,
            int y,
            List<HexCenter> centers
    ) {
        int closestDistanceSquared =
                closestCenterDistanceSquared(x, y, centers);

        return closestDistanceSquared >= ORE_CORE_SAFE_RADIUS_SQUARED
                && closestDistanceSquared <= ORE_MAX_RADIUS_SQUARED;
    }

    @SuppressWarnings("BooleanMethodIsAlwaysInverted")
    private static boolean canCarryOreOverlay(Tile tile) {
        return tile.floor() == Blocks.darksand
                || tile.floor() == Blocks.darksandWater;
    }

    @SuppressWarnings("BooleanMethodIsAlwaysInverted")
    private static boolean insideGuaranteeOreMaskForCenter(
            int x,
            int y,
            HexCenter center
    ) {
        int distanceSquared = ResourceGenerator.squaredDistance(x, y, center.x(), center.y());

        return distanceSquared >= ORE_CORE_SAFE_RADIUS_SQUARED
                && distanceSquared <= GUARANTEE_ORE_RADIUS_SQUARED;
    }

    private static int closestCenterDistanceSquared(
            int x,
            int y,
            List<HexCenter> centers
    ) {
        int closest = Integer.MAX_VALUE;

        for (HexCenter center : centers) {
            int distanceSquared = ResourceGenerator.squaredDistance(x, y, center.x(), center.y());

            if (distanceSquared < closest) {
                closest = distanceSquared;
            }
        }

        return closest;
    }
}
