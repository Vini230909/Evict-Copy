package Extinction.map;

import Extinction.Config;

import arc.util.noise.Simplex;
import mindustry.Vars;
import mindustry.content.Blocks;
import mindustry.world.Block;
import mindustry.world.Tile;

import java.util.Comparator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Random;
import java.util.Set;

/**
 * Evict-style resource generator.
 * Main appearance:
 * - coherent noise fields run over the complete map
 * - coordinate warping makes patch borders less round and more irregular
 * - a large-scale richness field creates naturally rich and poor areas
 * - resources may overlap visually and form mixed clusters
 * Fairness corrections remain intentionally tiny:
 * - water uses configurable placement tries per hex
 * - every normal hex receives at least a few tiles of each ore
 * - missing ores are repaired at local noise maxima, not stamped evenly
 */
final class ResourceGenerator {

    // ---------------------------------------------------------------------
    // Independent seed stream
    // ---------------------------------------------------------------------

    private static final long RESOURCE_SEED_XOR = 0x4f52452d45564943L;

    private static final int[][] DIRECTIONS_8 = new int[][]{
            {-1, -1}, {0, -1}, {1, -1},
            {-1, 0}, {1, 0},
            {-1, 1}, {0, 1}, {1, 1}
    };

    private ResourceGenerator() {
    }

    static Summary generate(
            long mapSeed,
            List<HexCenter> centers
    ) {
        int seed = foldSeed(mapSeed ^ RESOURCE_SEED_XOR);
        Random correctionRandom = new Random(mapSeed ^ 0x464149522d455649L);
        CorrectionCounter corrections = new CorrectionCounter();
        NoisePreset[] orePresets = Ores.createOrePresets();

        /*
         * Floors first: generate bounded liquid patches rather than
         * unrestricted global blobs. Tar is placed after water and therefore
         * never overwrites a water tile. Ores may later overlay water tiles so
         * water and resources can coexist without another setting.
         */
        Liquids.generateWaterPatches(
                seed,
                correctionRandom,
                centers,
                Config.waterSettings,
                corrections
        );
        Liquids.generateTarPatches(seed, correctionRandom, centers, corrections);

        // Ores afterward. Later presets may naturally overwrite earlier ones.
        for (NoisePreset preset : orePresets) {
            Ores.generateOreNoise(seed, centers, preset);
        }

        Ores.ensureEveryHexHasEveryOre(
                seed,
                correctionRandom,
                centers,
                corrections,
                orePresets
        );

        return summarizeWorld(corrections);
    }

    static String presetDescription() {
        return "persistent editor-style ores: "
                + Config.compactOreSettings()
                + " + water patches: "
                + Config.compactWaterSettings()
                + " + bounded oil patches with 10% rare large patches"
                + " + tiny ore-only per-hex fairness repairs";
    }

    // ---------------------------------------------------------------------
    // Noise-guided fallback patch growth
    // ---------------------------------------------------------------------

    static PriorityQueue<Candidate> candidateQueue() {
        return new PriorityQueue<>(
                Comparator.comparingDouble((Candidate candidate) -> candidate.noise)
                        .reversed()
        );
    }

    static Candidate candidate(
            int seed,
            NoisePreset preset,
            TilePoint point
    ) {
        return new Candidate(
                point,
                sample(seed, preset, point.x, point.y)
        );
    }

    static void enqueueNeighbours(
            int seed,
            NoisePreset preset,
            TilePoint point,
            PriorityQueue<Candidate> queue,
            Set<TilePoint> queued
    ) {
        for (int[] direction : DIRECTIONS_8) {
            TilePoint neighbour = new TilePoint(
                    point.x + direction[0],
                    point.y + direction[1]
            );

            if (queued.add(neighbour)) {
                queue.add(candidate(seed, preset, neighbour));
            }
        }
    }

    @SuppressWarnings("BooleanMethodIsAlwaysInverted")
    static boolean insideLocalRadius(
            TilePoint point,
            TilePoint start,
            int radius
    ) {
        return squaredDistance(point.x, point.y, start.x, start.y)
                <= radius * radius;
    }

    // ---------------------------------------------------------------------
    // Warped global noise
    // ---------------------------------------------------------------------

    static boolean passesThreshold(
            int baseSeed,
            NoisePreset preset,
            int x,
            int y
    ) {
        float richness = Simplex.noise2d(
                baseSeed + preset.seedOffset + 30000,
                2f,
                0.5f,
                1f / preset.richnessScale,
                x + 41f,
                y - 37f
        );

        float centeredRichness = (richness - 0.5f) * 2f;
        float effectiveThreshold =
                preset.threshold - centeredRichness * preset.richnessStrength;

        return sample(baseSeed, preset, x, y) > effectiveThreshold;
    }

    static float sample(
            int baseSeed,
            NoisePreset preset,
            int x,
            int y
    ) {
        float warpX = (
                Simplex.noise2d(
                        baseSeed + preset.seedOffset + 10000,
                        2f,
                        0.5f,
                        1f / 90f,
                        x,
                        y
                ) - 0.5f
        ) * 2f * preset.warpStrength;

        float warpY = (
                Simplex.noise2d(
                        baseSeed + preset.seedOffset + 20000,
                        2f,
                        0.5f,
                        1f / 90f,
                        x + 17f,
                        y - 23f
                ) - 0.5f
        ) * 2f * preset.warpStrength;

        return Simplex.noise2d(
                baseSeed + preset.seedOffset,
                preset.octaves,
                preset.falloff,
                1f / preset.scale,
                x + 10f + warpX,
                y + x * preset.tilt + 10f + warpY
        );
    }

    private static int foldSeed(long seed) {
        return (int) (seed ^ (seed >>> 32));
    }

    static int inclusiveRandom(
            Random random,
            int minimum,
            int maximum
    ) {
        return minimum + random.nextInt(maximum - minimum + 1);
    }

    static int squaredDistance(
            int x1,
            int y1,
            int x2,
            int y2
    ) {
        int deltaX = x1 - x2;
        int deltaY = y1 - y2;

        return deltaX * deltaX + deltaY * deltaY;
    }

    // ---------------------------------------------------------------------
    // Reporting
    // ---------------------------------------------------------------------

    private static Summary summarizeWorld(CorrectionCounter corrections) {
        int waterTiles = 0;
        int tarTiles = 0;
        int copperTiles = 0;
        int leadTiles = 0;
        int coalTiles = 0;
        int scrapTiles = 0;
        int titaniumTiles = 0;
        int thoriumTiles = 0;

        int width = Vars.world.width();
        int height = Vars.world.height();

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                Tile tile = Vars.world.tile(x, y);

                if (tile == null) {
                    continue;
                }

                if (tile.floor() == Blocks.darksandWater) {
                    waterTiles++;
                } else if (tile.floor() == Blocks.tar) {
                    tarTiles++;
                }

                Block overlay = tile.overlay();

                if (overlay == Blocks.oreCopper) {
                    copperTiles++;
                } else if (overlay == Blocks.oreLead) {
                    leadTiles++;
                } else if (overlay == Blocks.oreCoal) {
                    coalTiles++;
                } else if (overlay == Blocks.oreScrap) {
                    scrapTiles++;
                } else if (overlay == Blocks.oreTitanium) {
                    titaniumTiles++;
                } else if (overlay == Blocks.oreThorium) {
                    thoriumTiles++;
                }
            }
        }

        return new Summary(
                waterTiles,
                tarTiles,
                copperTiles,
                leadTiles,
                coalTiles,
                scrapTiles,
                titaniumTiles,
                thoriumTiles,
                corrections.waterGeneratedPatches,
                corrections.tarGeneratedPatches,
                corrections.oreFallbackRepairs
        );
    }

    record HexCenter(int x, int y) {
    }

    public record Summary(
            int waterTiles,
            int tarTiles,
            int copperTiles,
            int leadTiles,
            int coalTiles,
            int scrapTiles,
            int titaniumTiles,
            int thoriumTiles,
            int waterGeneratedPatches,
            int tarGeneratedPatches,
            int oreFallbackRepairs
    ) {
        public String compact() {
            return "water=" + waterTiles
                    + ", tar=" + tarTiles
                    + ", copper=" + copperTiles
                    + ", lead=" + leadTiles
                    + ", coal=" + coalTiles
                    + ", scrap=" + scrapTiles
                    + ", titanium=" + titaniumTiles
                    + ", thorium=" + thoriumTiles
                    + ", waterPatches=" + waterGeneratedPatches
                    + ", tarPatches=" + tarGeneratedPatches
                    + ", oreFallbackRepairs=" + oreFallbackRepairs;
        }
    }

    record NoisePreset(
            Block block,
            int seedOffset,
            float scale,
            float threshold,
            float octaves,
            float falloff,
            float tilt,
            float warpStrength,
            float richnessScale,
            float richnessStrength
    ) {
    }

    record TilePoint(int x, int y) {
    }

    record Candidate(TilePoint point, float noise) {
    }

    static final class CorrectionCounter {
        int waterGeneratedPatches;
        int tarGeneratedPatches;
        int oreFallbackRepairs;
    }
}
