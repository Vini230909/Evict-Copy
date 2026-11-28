// Water and tar: bounded patches, each grown from the best noise spot of a hex.
package Extinction.map;

import Extinction.Config;
import Extinction.map.ResourceGenerator.Candidate;
import Extinction.map.ResourceGenerator.CorrectionCounter;
import Extinction.map.ResourceGenerator.HexCenter;
import Extinction.map.ResourceGenerator.NoisePreset;
import Extinction.map.ResourceGenerator.TilePoint;

import mindustry.Vars;
import mindustry.content.Blocks;
import mindustry.world.Block;
import mindustry.world.Tile;

import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Random;
import java.util.Set;

final class Liquids {

    private static final int LIQUID_MAX_RADIUS = 31;
    private static final int LIQUID_MAX_RADIUS_SQUARED =
            LIQUID_MAX_RADIUS * LIQUID_MAX_RADIUS;

    private static final int LIQUID_CORE_SAFE_RADIUS = 8;
    private static final int LIQUID_CORE_SAFE_RADIUS_SQUARED =
            LIQUID_CORE_SAFE_RADIUS * LIQUID_CORE_SAFE_RADIUS;

    private static final NoisePreset WATER_PRESET =
            new NoisePreset(Blocks.darksandWater, 701, 24.0f, 0.885f, 2f, 0.38f, 0.10f, 5.0f, 115.0f, 0.032f);

    private static final NoisePreset TAR_PRESET =
            new NoisePreset(Blocks.tar, 809, 21.0f, 0.935f, 2f, 0.35f, -0.08f, 4.5f, 105.0f, 0.024f);

    // ---------------------------------------------------------------------
    // Liquid patch tuning
    // ---------------------------------------------------------------------

    /**
     * 90% of generated liquid patches use the normal range.
     * 10% use the rare larger range.
     */
    private static final double RARE_LIQUID_PATCH_CHANCE = 0.10;

    /**
     * Water performs a configurable number of placement tries in every
     * playable hex. Fractional values add a chance for one extra try per hex.
     * Larger patches remain progressively rarer because each normal patch has
     * a configurable chance to upgrade into a larger patch.
     */
    private static final int WATER_PATCH_LOCAL_RADIUS_PADDING = 1;

    /**
     * Oil remains substantially rarer than water, but slightly more common
     * than the previous sparse noise-only version.
     */
    private static final double TAR_PATCH_CHANCE_PER_HEX = 0.25;
    private static final int TAR_NORMAL_PATCH_MIN_SIZE = 2;
    private static final int TAR_NORMAL_PATCH_MAX_SIZE = 4;
    private static final int TAR_RARE_PATCH_MIN_SIZE = 5;
    private static final int TAR_RARE_PATCH_MAX_SIZE = 9;
    private static final int TAR_PATCH_LOCAL_RADIUS = 3;

    private Liquids() {
    }

    // ---------------------------------------------------------------------
    // Global noise generation
    // ---------------------------------------------------------------------

    static void generateWaterPatches(
            int seed,
            Random random,
            List<HexCenter> centers,
            Config.WaterSettings water,
            CorrectionCounter corrections
    ) {
        if (centers.isEmpty()) {
            return;
        }

        /*
         * Each playable hex receives a configured number of placement tries.
         * Decimal values use a fractional extra try: 4.3 means 4 guaranteed
         * tries and a 30% chance for one more in that hex.
         */
        for (HexCenter center : centers) {
            int patchAttempts = waterPatchAttemptsForHex(
                    random,
                    water.patchAttemptsPerHex()
            );

            for (int patch = 0; patch < patchAttempts; patch++) {
                TilePoint start = bestLiquidPatchStart(
                        seed,
                        center,
                        WATER_PRESET
                );

                if (start == null) {
                    continue;
                }

                int targetSize = chooseWaterPatchSize(random, water);
                int placed = growFloorPatch(
                        seed,
                        WATER_PRESET,
                        center,
                        start,
                        Blocks.darksandWater,
                        targetSize,
                        waterPatchLocalRadius(targetSize)
                );

                if (placed > 0) {
                    corrections.waterGeneratedPatches++;
                }
            }
        }
    }

    private static int waterPatchAttemptsForHex(
            Random random,
            double patchAttemptsPerHex
    ) {
        int attempts = (int) Math.floor(patchAttemptsPerHex);
        double fractionalAttempt = patchAttemptsPerHex - attempts;

        if (
                fractionalAttempt > 0d
                        && random.nextDouble() < fractionalAttempt
        ) {
            attempts++;
        }

        return attempts;
    }

    private static int chooseWaterPatchSize(
            Random random,
            Config.WaterSettings water
    ) {
        return random.nextDouble() * 100d < water.largePatchChancePercent()
                ? water.largePatchTiles()
                : water.normalPatchTiles();
    }

    private static int waterPatchLocalRadius(int targetSize) {
        return Math.max(
                1,
                (int) Math.ceil(Math.sqrt(targetSize / Math.PI))
                        + WATER_PATCH_LOCAL_RADIUS_PADDING
        );
    }

    static void generateTarPatches(
            int seed,
            Random random,
            List<HexCenter> centers,
            CorrectionCounter corrections
    ) {
        for (HexCenter center : centers) {
            if (random.nextDouble() >= TAR_PATCH_CHANCE_PER_HEX) {
                continue;
            }

            TilePoint start = bestLiquidPatchStart(seed, center, TAR_PRESET);

            if (start == null) {
                continue;
            }

            int targetSize = chooseTarPatchSize(
                    random
            );

            int placed = growFloorPatch(
                    seed,
                    TAR_PRESET,
                    center,
                    start,
                    Blocks.tar,
                    targetSize,
                    TAR_PATCH_LOCAL_RADIUS
            );

            if (placed > 0) {
                corrections.tarGeneratedPatches++;
            }
        }
    }

    private static int chooseTarPatchSize(
            Random random
    ) {
        boolean rare = random.nextDouble() < RARE_LIQUID_PATCH_CHANCE;

        return rare
                ? ResourceGenerator.inclusiveRandom(random, TAR_RARE_PATCH_MIN_SIZE, TAR_RARE_PATCH_MAX_SIZE)
                : ResourceGenerator.inclusiveRandom(random, TAR_NORMAL_PATCH_MIN_SIZE, TAR_NORMAL_PATCH_MAX_SIZE);
    }

    private static TilePoint bestLiquidPatchStart(
            int seed,
            HexCenter center,
            NoisePreset preset
    ) {
        TilePoint best = null;
        float bestNoise = -Float.MAX_VALUE;

        for (
                int y = center.y() - LIQUID_MAX_RADIUS;
                y <= center.y() + LIQUID_MAX_RADIUS;
                y++
        ) {
            for (
                    int x = center.x() - LIQUID_MAX_RADIUS;
                    x <= center.x() + LIQUID_MAX_RADIUS;
                    x++
            ) {
                Tile tile = Vars.world.tile(x, y);

                if (
                        tile == null
                                || tile.block() != Blocks.air
                                || tile.floor() != Blocks.darksand
                                || !insideLiquidMaskForCenter(x, y, center)
                ) {
                    continue;
                }

                float noise = ResourceGenerator.sample(seed, preset, x, y);

                if (noise > bestNoise) {
                    bestNoise = noise;
                    best = new TilePoint(x, y);
                }
            }
        }

        return best;
    }

    private static int growFloorPatch(
            int seed,
            NoisePreset preset,
            HexCenter center,
            TilePoint start,
            Block floor,
            int targetSize,
            int localRadius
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
                            || tile.floor() != Blocks.darksand
                            || !insideLiquidMaskForCenter(point.x(), point.y(), center)
            ) {
                continue;
            }

            Tile.setFloor(tile, floor, Blocks.air);
            placed.add(point);

            ResourceGenerator.enqueueNeighbours(seed, preset, point, queue, queued);
        }

        return placed.size();
    }

    @SuppressWarnings("BooleanMethodIsAlwaysInverted")
    private static boolean insideLiquidMaskForCenter(
            int x,
            int y,
            HexCenter center
    ) {
        int distanceSquared = ResourceGenerator.squaredDistance(x, y, center.x(), center.y());

        return distanceSquared >= LIQUID_CORE_SAFE_RADIUS_SQUARED
                && distanceSquared <= LIQUID_MAX_RADIUS_SQUARED;
    }
}
