package Extinction.map;

import Extinction.Config;

import arc.util.Log;
import mindustry.gen.Groups;

import java.util.Random;
import java.util.function.LongConsumer;

/**
 * The next seed, the last seed and the generation switch, and what console 'oregen' does with them.
 */
public final class Seeds {

    /**
     * Auto-generation defaults to on so a plain "host evict-map pvp" produces
     * an Evict round with a random seed. Use "oregen auto off" to host a map
     * without runtime terrain generation.
     */
    public boolean autoGenerate = true;
    public Long nextSeed = null;
    public Long lastSeed = null;

    public long consumeNextSeed() {
        long seed = nextSeed == null ? randomSeed() : nextSeed;
        nextSeed = null;
        return seed;
    }

    public long randomSeed() {
        return new Random().nextLong();
    }

    public Long parseSeedOrRandom(String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("random")) {
            return randomSeed();
        }

        try {
            return Long.parseLong(args[0]);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    // Console 'oregen gen [seed]': a new map on the running server, at once.
    public void generateNow(String[] args, LongConsumer generate) {
        Long seed = parseSeedOrRandom(args);

        if (seed == null) {
            Log.err("[EvictMapGenerator] Seed must be a whole number or 'random'.");
            return;
        }

        if (!Groups.player.isEmpty()) {
            Log.warn("[EvictMapGenerator] Players are connected. Immediate generation is intended for testing. Reconnect clients afterwards if terrain is not refreshed.");
        }

        try {
            generate.accept(seed);
        } catch (Exception exception) {
            Log.err("[EvictMapGenerator] Generation failed.", exception);
        }
    }

    // Console 'oregen seed <n/random>': the seed of the next generated map.
    public void setSeed(String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("random")) {
            nextSeed = randomSeed();
            Log.info("[EvictMapGenerator] Next seed: @", nextSeed);
            return;
        }

        try {
            nextSeed = Long.parseLong(args[0]);
            Log.info("[EvictMapGenerator] Next seed: @", nextSeed);
        } catch (NumberFormatException exception) {
            Log.err("[EvictMapGenerator] Seed must be a whole number or 'random'.");
        }
    }

    // Console 'oregen': the generator's status.
    public void showStatus(MapGenerator mapGenerator) {
        Log.info("[EvictMapGenerator] autoGenerate: @", autoGenerate);
        Log.info("[EvictMapGenerator] nextSeed: @", nextSeed == null ? "random" : nextSeed);
        Log.info("[EvictMapGenerator] lastSeed: @", lastSeed == null ? "none" : lastSeed);
        Log.info("[EvictMapGenerator] unit build speed: @", Config.compactUnitBuildSpeedSettings());
        mapGenerator.logStatus();
    }
}
