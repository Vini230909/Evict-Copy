// The one config: every setting is a field here, read from and written to the properties file.
package Extinction;

import Extinction.shared.PropertiesFile;
import Extinction.shared.PluginLog;
import Extinction.round.Attrition;

import arc.util.Log;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;

public final class Config {

    // One file, written in two halves: save() and saveStrict(). Each keeps every key it does not write.
    private static final File FILE = new File("config/evict-map-generator.properties");
    private static final String COMMENT = "EvictMapGenerator persistent settings";

    private static final String DEFAULT_DUEL_WORKER_MAP = "evict-map";

    // Whether the banned-word filter bans automatically. Copied into every worker.
    public static boolean wordFilter = true;

    // Whether the hub's VPN scan looks addresses up at all ('vpn on/off'). Read by the hub alone.
    public static boolean vpnScan = true;

    // Whether an account's first join through a VPN is locked until an admin frees it. Decided on the hub alone.
    public static boolean vpnLock = true;

    // Where a banned or locked player is sent to appeal - a Discord invite (blank = no appeal line). Copied into workers.
    public static String banAppealUrl = "";

    // Set once the bans that predate the cascade have been run through it; without it every restart re-imports them.
    public static boolean banBackfillDone = false;

    // Discord webhook the live status message is kept on (blank = off), and the message it edits.
    // The id is cleared whenever the URL changes: an id only means anything in its own channel.
    public static String discordWebhookUrl = "";
    public static String discordMessageId = "";

    // Discord webhook the ban log posts to (blank = off). Staff-only channel: entries carry IPs.
    public static String discordBanLogWebhookUrl = "";

    // Discord server the /ban, /unban and /free commands answer in (blank = off), and the role allowed to use them
    // (blank = Discord's Administrator permission only). The bot token lives in the secrets file, never here.
    public static String discordCommandGuild = "";
    public static String discordCommandRole = "";

    // Match servers: the ip players are sent to (blank = /play off), first port, pool size,
    // the map a worker hosts and the server jar it runs. Workers get the ip blanked.
    public static String duelServerIp = "";
    public static int duelServerPort = 6568;
    public static int duelMaxWorkers = 4;
    public static String duelWorkerMap = DEFAULT_DUEL_WORKER_MAP;
    public static String duelWorkerJar = "server-release.jar";

    // Attrition, in percent: once on core capture (per unit tier) and every 5 s far from an owned core.
    public static double attritionCoreTier1To3Percent = 40d;
    public static double attritionCoreTier4Percent = 18d;
    public static double attritionCoreTier5Percent = 9d;
    public static double attritionRangePercent = 20d;

    // Extinction terrain changes per tick: loaded and saved for the file, read by nothing (see GAMEPLAY.md).
    public static int extinctionTerrainChangesPerTick = 120;

    // The strict half: walls, water, ores, the chat mirror's channels, and two values nothing reads.
    // loadStrict() reads it in one go and stops at the first bad value; saveStrict() writes it, and only it.
    // Two halves: one write for all keys would change the file after a bad value (docs/GAMEPLAY.md, "Properties-only settings").

    // The six ores and the noise each starts with: scale, threshold, octaves, falloff.
    // The keys are ore.<kind>.scale, .threshold, .octaves and .falloff - ore.copper.scale, for one.
    public enum OreKind {
        COPPER("copper", 29.94d, 0.82d, 3.10d, 0.13d),
        LEAD("lead", 27.44d, 0.83d, 3.10d, 0.16d),
        COAL("coal", 24.95d, 0.83d, 1.71d, 0.20d),
        TITANIUM("titanium", 27.44d, 0.86d, 1.98d, 0.12d),
        THORIUM("thorium", 29.94d, 0.88d, 2.20d, 0.14d),
        SCRAP("scrap", 24.95d, 0.83d, 2.34d, 0.17d);

        final String key;
        final double defaultScale;
        final double defaultThreshold;
        final double defaultOctaves;
        final double defaultFalloff;

        OreKind(
                String key,
                double defaultScale,
                double defaultThreshold,
                double defaultOctaves,
                double defaultFalloff
        ) {
            this.key = key;
            this.defaultScale = defaultScale;
            this.defaultThreshold = defaultThreshold;
            this.defaultOctaves = defaultOctaves;
            this.defaultFalloff = defaultFalloff;
        }
    }

    public record OreSettings(
            double scale,
            double threshold,
            double octaves,
            double falloff
    ) {
    }

    public record WaterSettings(
            double patchAttemptsPerHex,
            int normalPatchTiles,
            double largePatchChancePercent,
            int largePatchTiles
    ) {
    }

    private static final double DEFAULT_UNIT_BUILD_SPEED_MULTIPLIER = 1.4d;
    private static final double MIN_UNIT_BUILD_SPEED_MULTIPLIER = 0d;
    private static final double MAX_UNIT_BUILD_SPEED_MULTIPLIER = 100d;
    private static final double DEFAULT_WATER_PATCH_ATTEMPTS_PER_HEX = 1d;
    private static final int DEFAULT_WATER_NORMAL_PATCH_TILES = 3;
    private static final double DEFAULT_WATER_LARGE_PATCH_CHANCE_PERCENT =
            13.33d;
    private static final int DEFAULT_WATER_LARGE_PATCH_TILES = 8;
    private static final double MAX_WATER_PATCH_ATTEMPTS_PER_HEX = 5d;
    private static final int MIN_WATER_PATCH_TILES = 1;
    private static final int MAX_WATER_PATCH_TILES = 64;

    // Walls between neighbouring hexes, in percent; the four add up to 100.
    public static double fullWallPercent = 25d;
    public static double smallWallPercent = 25d;
    public static double openPercent = 25d;
    public static double passagePercent = 25d;

    // Unit build speed: loaded, saved, printed by 'oregen' and copied into every match server; read by nothing.
    private static double unitBuildSpeedMultiplier = DEFAULT_UNIT_BUILD_SPEED_MULTIPLIER;

    // Discord chat mirror: the hub's channel id and one per match-server port; blank or missing = not mirrored.
    // The bot token is in the secrets file, never here. A match server's copy of the file carries no channel id.
    public static String chatLogHubChannel = "";
    public static final TreeMap<Integer, String> chatLogPortChannels = new TreeMap<>();

    private static final String CHAT_LOG_HUB_KEY = "discord.chatlog.hub.channel";
    private static final String CHAT_LOG_PORT_PREFIX = "discord.chatlog.port.";
    private static final String CHAT_LOG_PORT_SUFFIX = ".channel";

    // Banned block ids: the hub writes its live list into every match server's copy of the file.
    // Nothing reads it but the start-up line.
    private static final LinkedHashSet<String> bannedBlockNames = new LinkedHashSet<>();

    // Water patches: tries per hex, the normal size, the chance of a large one and its size.
    public static WaterSettings waterSettings =
            new WaterSettings(
                    DEFAULT_WATER_PATCH_ATTEMPTS_PER_HEX,
                    DEFAULT_WATER_NORMAL_PATCH_TILES,
                    DEFAULT_WATER_LARGE_PATCH_CHANCE_PERCENT,
                    DEFAULT_WATER_LARGE_PATCH_TILES
            );

    private static final EnumMap<OreKind, OreSettings> oreSettings =
            new EnumMap<>(OreKind.class);
    static {
        for (OreKind kind : OreKind.values()) {
            oreSettings.put(
                    kind,
                    new OreSettings(
                            kind.defaultScale,
                            kind.defaultThreshold,
                            kind.defaultOctaves,
                            kind.defaultFalloff
                    )
            );
        }
    }

    private Config() {
    }

    // Reads the file, then writes it back so a new key appears in it at once.
    public static void load() {
        Properties file = PropertiesFile.load(FILE);

        wordFilter = PropertiesFile.getBool(file, "moderation.wordFilter", wordFilter);
        vpnScan = PropertiesFile.getBool(file, "moderation.vpnScan", vpnScan);
        vpnLock = PropertiesFile.getBool(file, "moderation.vpnLock", vpnLock);
        banAppealUrl = PropertiesFile.getString(file, "moderation.banAppealUrl", banAppealUrl).trim();
        banBackfillDone = PropertiesFile.getBool(file, "moderation.banBackfillDone", banBackfillDone);
        discordWebhookUrl = PropertiesFile.getString(file, "discord.webhook.url", discordWebhookUrl).trim();
        discordMessageId = PropertiesFile.getString(file, "discord.message.id", discordMessageId).trim();
        discordBanLogWebhookUrl = PropertiesFile.getString(file, "discord.banlog.webhook.url", discordBanLogWebhookUrl).trim();
        discordCommandGuild = PropertiesFile.getString(file, "discord.commands.guild", discordCommandGuild).trim();
        discordCommandRole = PropertiesFile.getString(file, "discord.commands.role", discordCommandRole).trim();

        duelServerIp = PropertiesFile.getString(file, "duel.server.ip", duelServerIp).trim();
        duelServerPort = range("Duel base port", PropertiesFile.getInt(file, "duel.server.port", duelServerPort), 1, 65535, duelServerPort);
        duelMaxWorkers = range("Duel max workers", PropertiesFile.getInt(file, "duel.maxWorkers", duelMaxWorkers), 1, 10, duelMaxWorkers);
        duelWorkerMap = PropertiesFile.getString(file, "duel.worker.map", duelWorkerMap).trim();
        duelWorkerMap = duelWorkerMap.isBlank() ? DEFAULT_DUEL_WORKER_MAP : duelWorkerMap;
        duelWorkerJar = PropertiesFile.getString(file, "duel.worker.jar", duelWorkerJar);

        // Older files spelled the core keys without "core"; those still count.
        attritionCoreTier1To3Percent = percent("T1-T3 core attrition",
                PropertiesFile.getDouble(file, "attrition.core.tier1To3Percent",
                        PropertiesFile.getDouble(file, "attrition.tier1To3Percent", attritionCoreTier1To3Percent)),
                attritionCoreTier1To3Percent);
        attritionCoreTier4Percent = percent("T4 core attrition",
                PropertiesFile.getDouble(file, "attrition.core.tier4Percent",
                        PropertiesFile.getDouble(file, "attrition.tier4Percent", attritionCoreTier4Percent)),
                attritionCoreTier4Percent);
        attritionCoreTier5Percent = percent("T5 core attrition",
                PropertiesFile.getDouble(file, "attrition.core.tier5Percent",
                        PropertiesFile.getDouble(file, "attrition.tier5Percent", attritionCoreTier5Percent)),
                attritionCoreTier5Percent);
        attritionRangePercent = percent("Range attrition",
                PropertiesFile.getDouble(file, "attrition.range.percent", attritionRangePercent),
                attritionRangePercent);

        extinctionTerrainChangesPerTick = range("Extinction terrain changes per tick",
                PropertiesFile.getInt(file, "extinction.terrainChangesPerTick", extinctionTerrainChangesPerTick),
                1, 4096, extinctionTerrainChangesPerTick);

        save();

        // The strict half last: its summary line prints the attrition values read above.
        loadStrict();
    }

    // Writes the keys load() reads itself, and no others; the strict half has saveStrict().
    public static void save() {
        Properties file = PropertiesFile.load(FILE);

        file.setProperty("moderation.wordFilter", Boolean.toString(wordFilter));
        file.setProperty("moderation.vpnScan", Boolean.toString(vpnScan));
        file.setProperty("moderation.vpnLock", Boolean.toString(vpnLock));
        file.setProperty("moderation.banAppealUrl", banAppealUrl);
        file.setProperty("moderation.banBackfillDone", Boolean.toString(banBackfillDone));
        file.setProperty("discord.webhook.url", discordWebhookUrl);
        file.setProperty("discord.message.id", discordMessageId);
        file.setProperty("discord.banlog.webhook.url", discordBanLogWebhookUrl);
        file.setProperty("discord.commands.guild", discordCommandGuild);
        file.setProperty("discord.commands.role", discordCommandRole);

        file.setProperty("duel.server.ip", duelServerIp);
        file.setProperty("duel.server.port", Integer.toString(duelServerPort));
        file.setProperty("duel.maxWorkers", Integer.toString(duelMaxWorkers));
        file.setProperty("duel.worker.map", duelWorkerMap);
        file.setProperty("duel.worker.jar", duelWorkerJar);

        file.setProperty("attrition.core.tier1To3Percent", Double.toString(attritionCoreTier1To3Percent));
        file.setProperty("attrition.core.tier4Percent", Double.toString(attritionCoreTier4Percent));
        file.setProperty("attrition.core.tier5Percent", Double.toString(attritionCoreTier5Percent));
        file.setProperty("attrition.range.percent", Double.toString(attritionRangePercent));

        file.setProperty("extinction.terrainChangesPerTick", Integer.toString(extinctionTerrainChangesPerTick));

        PropertiesFile.save(FILE, file, COMMENT);
    }

    // An out-of-range value is refused with the same message as before; the field keeps its value.
    private static int range(String name, int value, int minimum, int maximum, int fallback) {
        if (value < minimum || value > maximum) {
            PluginLog.err("@ must be between @ and @.", name, minimum, maximum);
            return fallback;
        }

        return value;
    }

    private static double percent(String name, double value, double fallback) {
        if (Double.isNaN(value) || Double.isInfinite(value) || value < 0d || value > 100d) {
            PluginLog.err("@ must be between 0 and 100.", name);
            return fallback;
        }

        return value;
    }

    // The strict half at start-up. The first bad value ends it: what was read before it stays, the rest
    // keeps its default, nothing is written back and no summary line is printed.
    private static void loadStrict() {
        if (!FILE.exists()) {
            saveStrict();
            Log.info(
                    "[EvictMapGenerator] Created persistent settings file: @",
                    FILE.getPath()
            );
            return;
        }

        Properties properties = new Properties();

        try (FileInputStream input = new FileInputStream(FILE)) {
            properties.load(input);

            setWallPercentages(
                    readDouble(
                            properties,
                            "wall.fullPercent",
                            fullWallPercent
                    ),
                    readDouble(
                            properties,
                            "wall.smallPercent",
                            smallWallPercent
                    ),
                    readDouble(
                            properties,
                            "wall.openPercent",
                            openPercent
                    ),
                    readDouble(
                            properties,
                            "wall.passagePercent",
                            passagePercent
                    )
            );

            setUnitBuildSpeedMultiplier(
                    readDouble(
                            properties,
                            "rules.unitBuildSpeedMultiplier",
                            unitBuildSpeedMultiplier
                    )
            );

            setWaterSettings(
                    readDouble(
                            properties,
                            "water.patchAttemptsPerHex",
                            legacyWaterPatchAttemptsPerHex(properties)
                    ),
                    readInt(
                            properties,
                            "water.normalPatchTiles",
                            waterSettings.normalPatchTiles()
                    ),
                    readDouble(
                            properties,
                            "water.largePatchChancePercent",
                            legacyLargePatchChancePercent(properties)
                    ),
                    readInt(
                            properties,
                            "water.largePatchTiles",
                            waterSettings.largePatchTiles()
                    )
            );

            for (OreKind kind : OreKind.values()) {
                OreSettings current = ore(kind);

                setOreSettings(
                        kind,
                        readDouble(
                                properties,
                                oreProperty(kind, "scale"),
                                current.scale()
                        ),
                        readDouble(
                                properties,
                                oreProperty(kind, "threshold"),
                                current.threshold()
                        ),
                        readDouble(
                                properties,
                                oreProperty(kind, "octaves"),
                                current.octaves()
                        ),
                        readDouble(
                                properties,
                                oreProperty(kind, "falloff"),
                                current.falloff()
                        )
                );
            }

            readChatLogSettings(properties);

            setBannedBlockNames(
                    splitBannedBlockNames(
                            readString(properties, "rules.bannedBlocks", "")
                    )
            );

            // Backfill newly introduced properties after plugin upgrades.
            saveStrict();

            Log.info(
                    "[EvictMapGenerator] Loaded persistent settings: coreAttrition=@; rangeAttrition=@; walls=@; water=@; extinctionTerrain=@; unitBuildSpeed=@; bannedBlocks=@; ores=@",
                    Attrition.coreSummary(),
                    Attrition.rangeSummary(),
                    compactWallSettings(),
                    compactWaterSettings(),
                    Config.extinctionTerrainChangesPerTick,
                    compactUnitBuildSpeedSettings(),
                    compactBannedBlockSettings(),
                    compactOreSettings()
            );
        } catch (Exception exception) {
            Log.err(
                    "[EvictMapGenerator] Could not load persistent settings. Keeping defaults.",
                    exception
            );
        }
    }

    static String compactBannedBlockSettings() {
        return bannedBlockNames.isEmpty()
                ? "none"
                : String.join(", ", bannedBlockNames);
    }

    /** Points the chat mirror's hub feed at a channel; blank turns it off. */
    public static void setChatLogHubChannel(String channelId) {
        chatLogHubChannel = channelId == null ? "" : channelId.trim();
        saveStrict();
    }

    /** Points one port's chat mirror at a channel; blank drops the entry. */
    public static void setChatLogPortChannel(int port, String channelId) {
        String trimmed = channelId == null ? "" : channelId.trim();

        if (trimmed.isEmpty()) {
            chatLogPortChannels.remove(port);
        } else {
            chatLogPortChannels.put(port, trimmed);
        }

        saveStrict();
    }

    /**
     * Drops the whole chat-mirror wiring at once. The token file is left
     * alone - deleting a credential is the admin's call, not a side effect
     * of switching the mirror off.
     */
    public static void clearChatLog() {
        chatLogHubChannel = "";
        chatLogPortChannels.clear();
        saveStrict();
    }

    /**
     * Reads the chat-mirror wiring. The ports are dynamic keys
     * ({@code discord.chatlog.port.<port>.channel}), so they are found by
     * prefix rather than by a fixed name like every other property.
     */
    private static void readChatLogSettings(Properties properties) {
        chatLogHubChannel =
                readString(properties, CHAT_LOG_HUB_KEY, chatLogHubChannel);
        chatLogPortChannels.clear();

        for (String key : properties.stringPropertyNames()) {
            if (
                    !key.startsWith(CHAT_LOG_PORT_PREFIX)
                            || !key.endsWith(CHAT_LOG_PORT_SUFFIX)
            ) {
                continue;
            }

            String portText = key.substring(
                    CHAT_LOG_PORT_PREFIX.length(),
                    key.length() - CHAT_LOG_PORT_SUFFIX.length()
            );

            try {
                int port = Integer.parseInt(portText.trim());
                String url = properties.getProperty(key, "").trim();

                if (!url.isEmpty()) {
                    chatLogPortChannels.put(port, url);
                }
            } catch (NumberFormatException ignored) {
                // A hand-edited key that is not a port; leave it alone.
            }
        }
    }

    public static OreSettings ore(OreKind kind) {
        return oreSettings.get(kind);
    }

    public static String compactWallSettings() {
        return "full-wall=" + formatPercent(fullWallPercent)
                + "%, small-wall=" + formatPercent(smallWallPercent)
                + "%, open=" + formatPercent(openPercent)
                + "%, passage=" + formatPercent(passagePercent) + "%";
    }

    public static String compactUnitBuildSpeedSettings() {
        return formatNumber(unitBuildSpeedMultiplier) + "x";
    }

    public static String compactWaterSettings() {
        return "tries-per-hex="
                + formatNumber(waterSettings.patchAttemptsPerHex())
                + ", normal="
                + waterSettings.normalPatchTiles()
                + " tiles, large="
                + formatPercent(waterSettings.largePatchChancePercent())
                + "% at "
                + waterSettings.largePatchTiles()
                + " tiles";
    }

    public static String compactOreSettings() {
        StringBuilder result = new StringBuilder();

        for (OreKind kind : OreKind.values()) {
            if (!result.isEmpty()) {
                result.append("; ");
            }

            result.append(compactOreSettings(kind));
        }

        return result.toString();
    }

    public static String compactOreSettings(OreKind kind) {
        OreSettings ore = ore(kind);

        return kind.key
                + "(scale=" + formatNumber(ore.scale())
                + ", threshold=" + formatNumber(ore.threshold())
                + ", octaves=" + formatNumber(ore.octaves())
                + ", falloff=" + formatNumber(ore.falloff())
                + ")";
    }

    private static void setWallPercentages(
            double possiblyInvalidFullWall,
            double possiblyInvalidSmallWall,
            double possiblyInvalidOpen,
            double possiblyInvalidPassage
    ) {
        double fullWall = validatePercentage("full-wall", possiblyInvalidFullWall);
        double smallWall = validatePercentage("small-wall", possiblyInvalidSmallWall);
        double open = validatePercentage("open", possiblyInvalidOpen);
        double passage = validatePercentage("passage", possiblyInvalidPassage);

        double sum = fullWall + smallWall + open + passage;

        if (Math.abs(sum - 100d) > 0.0001d) {
            throw new IllegalArgumentException(
                    "Wall percentages must add up to exactly 100."
            );
        }

        fullWallPercent = fullWall;
        smallWallPercent = smallWall;
        openPercent = open;
        passagePercent = passage;
    }

    private static void setUnitBuildSpeedMultiplier(double multiplier) {
        unitBuildSpeedMultiplier = validateRange(
                "Unit build speed multiplier",
                multiplier,
                MIN_UNIT_BUILD_SPEED_MULTIPLIER,
                MAX_UNIT_BUILD_SPEED_MULTIPLIER
        );
    }

    private static void setWaterSettings(
            double possiblyInvalidPatchAttemptsPerHex,
            int possiblyInvalidNormalPatchTiles,
            double possiblyInvalidLargePatchChancePercent,
            int possiblyInvalidLargePatchTiles
    ) {
        double patchAttemptsPerHex = validateRange(
                "Water patch tries per hex",
                possiblyInvalidPatchAttemptsPerHex,
                0d,
                MAX_WATER_PATCH_ATTEMPTS_PER_HEX
        );
        int normalPatchTiles = validateIntRange(
                "Water normal patch tiles",
                possiblyInvalidNormalPatchTiles,
                MIN_WATER_PATCH_TILES,
                MAX_WATER_PATCH_TILES
        );
        double largePatchChancePercent = validatePercentage(
                "Water large patch chance",
                possiblyInvalidLargePatchChancePercent
        );
        int largePatchTiles = validateIntRange(
                "Water large patch tiles",
                possiblyInvalidLargePatchTiles,
                MIN_WATER_PATCH_TILES,
                MAX_WATER_PATCH_TILES
        );

        waterSettings = new WaterSettings(
                patchAttemptsPerHex,
                normalPatchTiles,
                largePatchChancePercent,
                largePatchTiles
        );
    }

    private static void setOreSettings(
            OreKind kind,
            double possiblyInvalidScale,
            double possiblyInvalidThreshold,
            double possiblyInvalidOctaves,
            double possiblyInvalidFalloff
    ) {
        if (kind == null) {
            throw new IllegalArgumentException("Ore kind is required.");
        }

        double scale = validatePositiveFinite(kind.key + " scale", possiblyInvalidScale);
        double threshold = validateRange(kind.key + " threshold", possiblyInvalidThreshold, 0d, 1d);
        double octaves = validatePositiveFinite(kind.key + " octaves", possiblyInvalidOctaves);
        double falloff = validateRange(kind.key + " falloff", possiblyInvalidFalloff, 0d, 1d);

        oreSettings.put(
                kind,
                new OreSettings(scale, threshold, octaves, falloff)
        );
    }

    private static void setBannedBlockNames(Collection<String> names) {
        bannedBlockNames.clear();

        if (names == null) {
            return;
        }

        for (String name : names) {
            String normalized = normalizeBlockName(name);

            if (!normalized.isEmpty()) {
                bannedBlockNames.add(normalized);
            }
        }
    }

    private static LinkedHashSet<String> splitBannedBlockNames(String packed) {
        LinkedHashSet<String> names = new LinkedHashSet<>();

        if (packed == null || packed.isBlank()) {
            return names;
        }

        for (String entry : packed.split(",")) {
            String normalized = normalizeBlockName(entry);

            if (!normalized.isEmpty()) {
                names.add(normalized);
            }
        }

        return names;
    }

    private static String normalizeBlockName(String name) {
        return name == null ? "" : name.trim();
    }

    private static double validatePositiveFinite(String name, double value) {
        if (
                Double.isNaN(value)
                        || Double.isInfinite(value)
                        || value <= 0d
        ) {
            throw new IllegalArgumentException(name + " must be greater than 0.");
        }

        return value;
    }

    private static double validateRange(
            String name,
            double value,
            double minimum,
            double maximum
    ) {
        if (
                Double.isNaN(value)
                        || Double.isInfinite(value)
                        || value < minimum
                        || value > maximum
        ) {
            throw new IllegalArgumentException(
                    name + " must be between " + minimum + " and " + maximum + "."
            );
        }

        return value;
    }

    private static int validateIntRange(
            String name,
            int value,
            int minimum,
            int maximum
    ) {
        if (value < minimum || value > maximum) {
            throw new IllegalArgumentException(
                    name + " must be between " + minimum + " and " + maximum + "."
            );
        }

        return value;
    }

    private static double validatePercentage(String name, double value) {
        if (
                Double.isNaN(value)
                        || Double.isInfinite(value)
                        || value < 0d
                        || value > 100d
        ) {
            throw new IllegalArgumentException(
                    name + " must be between 0 and 100."
            );
        }

        return value;
    }

    private static double readDouble(
            Properties properties,
            String key,
            double fallback
    ) {
        String value = properties.getProperty(key);

        if (value == null || value.isBlank()) {
            return fallback;
        }

        return Double.parseDouble(value.trim());
    }

    private static int readInt(
            Properties properties,
            String key,
            int fallback
    ) {
        String value = properties.getProperty(key);

        if (value == null || value.isBlank()) {
            return fallback;
        }

        return Integer.parseInt(value.trim());
    }

    private static String readString(
            Properties properties,
            String key,
            String fallback
    ) {
        String value = properties.getProperty(key);

        return value == null ? fallback : value.trim();
    }

    private static double legacyWaterPatchAttemptsPerHex(Properties properties) {
        String legacyPercent = properties.getProperty(
                "water.patchAttemptsPercentPerHex"
        );

        if (legacyPercent == null || legacyPercent.isBlank()) {
            legacyPercent = properties.getProperty("water.patchAttemptsPercent");
        }

        if (legacyPercent == null || legacyPercent.isBlank()) {
            return waterSettings.patchAttemptsPerHex();
        }

        return Double.parseDouble(legacyPercent.trim()) / 100d;
    }

    private static double legacyLargePatchChancePercent(Properties properties) {
        String largeValue = properties.getProperty("water.largePatchWeight");

        if (largeValue == null || largeValue.isBlank()) {
            return waterSettings.largePatchChancePercent();
        }

        double smallWeight = readDouble(
                properties,
                "water.smallPatchWeight",
                0d
        );
        double mediumWeight = readDouble(
                properties,
                "water.mediumPatchWeight",
                0d
        );
        double largeWeight = Double.parseDouble(largeValue.trim());
        double totalWeight = smallWeight + mediumWeight + largeWeight;

        if (totalWeight <= 0d) {
            return waterSettings.largePatchChancePercent();
        }

        return largeWeight * 100d / totalWeight;
    }

    // Writes the strict keys, and no others.
    private static void saveStrict() {
        File parent = FILE.getParentFile();

        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            Log.err(
                    "[EvictMapGenerator] Could not create settings directory: @",
                    parent.getPath()
            );
            return;
        }

        // Starts from the file so the first half's keys and unknown keys are never dropped.
        Properties properties = PropertiesFile.load(FILE);
        properties.setProperty(
                "wall.fullPercent",
                Double.toString(fullWallPercent)
        );
        properties.setProperty(
                "wall.smallPercent",
                Double.toString(smallWallPercent)
        );
        properties.setProperty(
                "wall.openPercent",
                Double.toString(openPercent)
        );
        properties.setProperty(
                "wall.passagePercent",
                Double.toString(passagePercent)
        );
        properties.setProperty(
                "rules.unitBuildSpeedMultiplier",
                Double.toString(unitBuildSpeedMultiplier)
        );
        properties.setProperty(CHAT_LOG_HUB_KEY, chatLogHubChannel);

        for (Map.Entry<Integer, String> entry : chatLogPortChannels.entrySet()) {
            properties.setProperty(
                    CHAT_LOG_PORT_PREFIX + entry.getKey() + CHAT_LOG_PORT_SUFFIX,
                    entry.getValue()
            );
        }

        properties.setProperty(
                "rules.bannedBlocks",
                String.join(",", bannedBlockNames)
        );
        properties.setProperty(
                "water.patchAttemptsPerHex",
                Double.toString(waterSettings.patchAttemptsPerHex())
        );
        properties.setProperty(
                "water.normalPatchTiles",
                Integer.toString(waterSettings.normalPatchTiles())
        );
        properties.setProperty(
                "water.largePatchChancePercent",
                Double.toString(waterSettings.largePatchChancePercent())
        );
        properties.setProperty(
                "water.largePatchTiles",
                Integer.toString(waterSettings.largePatchTiles())
        );

        for (OreKind kind : OreKind.values()) {
            OreSettings ore = ore(kind);

            properties.setProperty(
                    oreProperty(kind, "scale"),
                    Double.toString(ore.scale())
            );
            properties.setProperty(
                    oreProperty(kind, "threshold"),
                    Double.toString(ore.threshold())
            );
            properties.setProperty(
                    oreProperty(kind, "octaves"),
                    Double.toString(ore.octaves())
            );
            properties.setProperty(
                    oreProperty(kind, "falloff"),
                    Double.toString(ore.falloff())
            );
        }

        try (FileOutputStream output = new FileOutputStream(FILE)) {
            properties.store(output, COMMENT);
        } catch (IOException exception) {
            Log.err(
                    "[EvictMapGenerator] Could not save persistent settings.",
                    exception
            );
        }
    }

    private static String oreProperty(OreKind kind, String field) {
        return "ore." + kind.key + "." + field;
    }

    private static String formatPercent(double value) {
        return formatNumber(value);
    }

    private static String formatNumber(double value) {
        if (Math.rint(value) == value) {
            return Long.toString(Math.round(value));
        }

        return Double.toString(value);
    }
}
