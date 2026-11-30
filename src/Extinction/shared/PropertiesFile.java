// Reading and writing .properties files: folders made, errors logged, typed getters with a default.
package Extinction.shared;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Properties;

// A getter answers its default for a missing or malformed value; it never throws.
public final class PropertiesFile {

    private PropertiesFile() {
    }

    /** Loads a properties file, returning an empty set on a missing file/error. */
    public static Properties load(File file) {
        Properties properties = new Properties();
        if (file == null || !file.exists()) {
            return properties;
        }
        try (InputStream in = new FileInputStream(file)) {
            properties.load(in);
        } catch (IOException exception) {
            PluginLog.err("Could not read @: @", file.getPath(), exception.getMessage());
        }
        return properties;
    }

    /** Writes a properties file, creating parent directories. Returns success. */
    public static boolean save(File file, Properties properties, String comment) {
        File parent = file.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            PluginLog.err("Could not create directory: @", parent.getPath());
            return false;
        }
        try (OutputStream out = new FileOutputStream(file)) {
            properties.store(out, comment);
            return true;
        } catch (IOException exception) {
            PluginLog.err("Could not write @: @", file.getPath(), exception.getMessage());
            return false;
        }
    }

    public static String getString(Properties p, String key, String fallback) {
        String value = p.getProperty(key);
        return value == null ? fallback : value;
    }

    public static int getInt(Properties p, String key, int fallback) {
        try {
            String value = p.getProperty(key);
            return value == null ? fallback : Integer.parseInt(value.trim());
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    public static long getLong(Properties p, String key, long fallback) {
        try {
            String value = p.getProperty(key);
            return value == null ? fallback : Long.parseLong(value.trim());
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    public static double getDouble(Properties p, String key, double fallback) {
        try {
            String value = p.getProperty(key);
            return value == null ? fallback : Double.parseDouble(value.trim().replace(',', '.'));
        } catch (NumberFormatException exception) {
            return fallback;
        }
    }

    public static boolean getBool(Properties p, String key, boolean fallback) {
        String value = p.getProperty(key);
        if (value == null) {
            return fallback;
        }
        String word = value.trim();
        if (word.equalsIgnoreCase("true")) {
            return true;
        }
        if (word.equalsIgnoreCase("false")) {
            return false;
        }
        // A typo must not switch a protection off without a word.
        PluginLog.warn("Setting @ is \"@\", which is neither true nor false. Keeping @.", key, word, fallback);
        return fallback;
    }
}
