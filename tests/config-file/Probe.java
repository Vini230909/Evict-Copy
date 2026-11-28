// Runs the plugin's settings code in the current folder and writes down everything that comes out of it:
// the values in memory, the log lines, and the settings file after start-up and after each kind of write.
// The plugin is reached by reflection only, so this one file runs against a jar that has
// Extinction.map.EvictSettings and against one that has not. Run by compare.ps1.
import arc.util.Log;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class Probe {

    private static final Path SETTINGS_FILE = Path.of("config/evict-map-generator.properties");

    // The 20 fields of Config that the first half reads, in the order of the file's table.
    private static final String[] FIRST_HALF = {
            "wordFilter", "vpnScan", "vpnLock", "banAppealUrl", "banBackfillDone",
            "discordWebhookUrl", "discordMessageId", "discordBanLogWebhookUrl",
            "discordCommandGuild", "discordCommandRole",
            "duelServerIp", "duelServerPort", "duelMaxWorkers", "duelWorkerMap", "duelWorkerJar",
            "attritionCoreTier1To3Percent", "attritionCoreTier4Percent", "attritionCoreTier5Percent",
            "attritionRangePercent", "extinctionTerrainChangesPerTick"
    };

    private static final List<String> logLines = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        // 1 - every log line comes here instead of the console.
        Log.useColors = false;
        Log.logger = (level, text) -> {
            boolean first = true;

            for (String line : text.split("\n")) {
                line = line.endsWith("\r") ? line.substring(0, line.length() - 1) : line;

                // Of a stack trace only the lines without a tab: the "at ..." lines name classes that moved.
                if (line.startsWith("\t")) {
                    continue;
                }

                logLines.add(first ? level + " " + line : line);
                first = false;
            }
        };

        Class<?> config = Class.forName("Extinction.Config");
        Class<?> oldSettings = find("Extinction.map.EvictSettings");

        // 2 - start-up, as the plugin's bootstrap() runs it.
        call(config, null, "load");
        Object settings = null;

        if (oldSettings != null) {
            settings = oldSettings.getDeclaredConstructor().newInstance();
            call(oldSettings, settings, "load");
        }

        snapshot("1-start.properties");

        // The strict half's owner: the EvictSettings object when there is one, else Config itself.
        Class<?> strict = oldSettings != null ? oldSettings : config;
        Class<?> chances = oldSettings != null ? oldSettings : Class.forName("Extinction.map.EvictTerrainGenerator");

        // 3 - what is in memory.
        List<String> values = new ArrayList<>();

        for (String name : FIRST_HALF) {
            values.add(name + "=" + read(config, null, name));
        }

        for (String name : new String[]{"compactWallSettings", "compactWaterSettings", "compactUnitBuildSpeedSettings", "compactOreSettings"}) {
            values.add(name + "=" + read(strict, settings, name));
        }

        values.add("chatLogHubChannel=" + read(strict, settings, "chatLogHubChannel"));
        values.add("chatLogPortChannels=" + read(strict, settings, "chatLogPortChannels"));

        Class<?> oreKind = Class.forName(strict.getName() + "$OreKind");
        Method ore = strict.getDeclaredMethod("ore", oreKind);
        ore.setAccessible(true);

        for (Object kind : oreKind.getEnumConstants()) {
            values.add("ore(" + kind + ")=" + ore.invoke(settings, kind));
        }

        values.add("waterSettings=" + read(strict, settings, "waterSettings"));

        for (String name : new String[]{"fullWallChance", "smallWallChance", "openChance", "passageChance"}) {
            values.add(name + "=" + read(chances, settings, name));
        }

        Files.write(Path.of("values.txt"), values, StandardCharsets.UTF_8);

        // 4 - the first half's write.
        call(config, null, "save");
        snapshot("2-save.properties");

        // 5 - the strict half's write, with nothing changed: port 0 has no channel to drop.
        setPortChannel(strict, settings, 0, "");
        snapshot("3-strict.properties");

        // 6 - the three chat-mirror methods.
        strict.getDeclaredMethod("setChatLogHubChannel", String.class).invoke(settings, " 999 ");
        snapshot("4-hub.properties");

        setPortChannel(strict, settings, 6570, "888");
        snapshot("5-port.properties");

        setPortChannel(strict, settings, 6570, "");
        snapshot("6-port-off.properties");

        call(strict, settings, "clearChatLog");
        snapshot("7-off.properties");

        // 7 - the log lines.
        Files.write(Path.of("log.txt"), logLines, StandardCharsets.UTF_8);
    }

    private static Class<?> find(String name) {
        try {
            return Class.forName(name);
        } catch (ClassNotFoundException missing) {
            return null;
        }
    }

    private static void call(Class<?> type, Object target, String name) throws Exception {
        Method method = type.getDeclaredMethod(name);
        method.setAccessible(true);
        method.invoke(target);
    }

    private static void setPortChannel(Class<?> type, Object target, int port, String channel) throws Exception {
        type.getDeclaredMethod("setChatLogPortChannel", int.class, String.class).invoke(target, port, channel);
    }

    // A method of that name without arguments if there is one, else the field.
    private static Object read(Class<?> type, Object target, String name) throws Exception {
        for (Method method : type.getDeclaredMethods()) {
            if (method.getName().equals(name) && method.getParameterCount() == 0) {
                method.setAccessible(true);
                return method.invoke(target);
            }
        }

        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    // The settings file as it lies on disk now, without its second line (the date of the write).
    private static void snapshot(String name) throws Exception {
        if (!Files.exists(SETTINGS_FILE)) {
            Files.writeString(Path.of(name), "missing", StandardCharsets.ISO_8859_1);
            return;
        }

        String text = Files.readString(SETTINGS_FILE, StandardCharsets.ISO_8859_1);
        int firstEnd = text.indexOf('\n');
        int secondEnd = firstEnd < 0 ? -1 : text.indexOf('\n', firstEnd + 1);

        if (secondEnd >= 0) {
            text = text.substring(0, firstEnd + 1) + text.substring(secondEnd + 1);
        }

        Files.writeString(Path.of(name), text, StandardCharsets.ISO_8859_1);
    }
}
