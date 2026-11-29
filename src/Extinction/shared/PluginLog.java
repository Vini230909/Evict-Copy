// Log lines with the plugin's [EvictMapGenerator] prefix.
package Extinction.shared;

import arc.util.Log;

// The @ placeholders work as in arc's Log.
public final class PluginLog {

    private static final String PREFIX = "[EvictMapGenerator] ";

    private PluginLog() {
    }

    public static void info(String message, Object... args) {
        Log.info(PREFIX + message, args);
    }

    public static void warn(String message, Object... args) {
        Log.warn(PREFIX + message, args);
    }

    public static void err(String message, Object... args) {
        Log.err(PREFIX + message, args);
    }

    public static void err(String message, Throwable throwable) {
        Log.err(PREFIX + message, throwable);
    }
}
