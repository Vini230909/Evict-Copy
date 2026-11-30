// /js: runs a chat-typed script through the console's js runner and sends the result to the admin who typed it; scripts reach only the classes its filter lets through.
package Extinction.server;

import Extinction.shared.Text;
import Extinction.shared.PluginLog;

import arc.Core;
import mindustry.Vars;
import mindustry.gen.Player;
import mindustry.mod.Scripts;
import rhino.ClassCache;
import rhino.Context;
import rhino.ContextFactory;
import rhino.Scriptable;

import java.util.Set;
import java.util.regex.Pattern;

public final class Js {

    // A chat message is one packet; a script can return a whole map's worth of text, so it is cut here.
    private static final int MAX_RESULT_LENGTH = 700;

    // The filter is a list of what a script may touch; everything else is hidden. What it is for and what it
    // is not: docs/GAMEPLAY.md, Commands, /js.
    private static final Set<String> PRIMITIVES =
            Set.of("boolean", "byte", "char", "short", "int", "long", "float", "double", "void");

    // The script engine's own classes: behind "new Runnable(){...}", and behind a function handed to Java as a
    // Runnable or Cons - the engine wraps that one whenever Java calls it, so without it no callback runs.
    private static final Pattern ENGINE_MADE = Pattern.compile("adapter\\d+|jdk\\.proxy\\d+\\.\\$Proxy\\d+");

    // Values, text and numbers. Not System, Class, Thread, Runtime, ClassLoader or anything of reflection.
    private static final Set<String> JAVA_LANG = Set.of(
            "Object", "String", "CharSequence", "StringBuilder", "Number", "Byte", "Short", "Integer", "Long",
            "Float", "Double", "Boolean", "Character", "Math", "Iterable", "Comparable", "Runnable", "Enum"
    );

    // The classes of java.util that start a thread, open a file or load code by name.
    private static final Set<String> JAVA_UTIL_HIDDEN =
            Set.of("Timer", "TimerTask", "Scanner", "Formatter", "ServiceLoader", "Properties");

    // The one class below java.util: the game hands out its connections in it (Vars.net.getConnections()).
    private static final String CONNECTIONS_LIST = "java.util.concurrent.CopyOnWriteArrayList";

    // Files, streams, the network, threads, processes and reflection in the game's base library.
    private static final String[] ARC_HIDDEN_PACKAGES = {
            "arc.files.", "arc.util.io.", "arc.util.serialization.", "arc.net.", "arc.assets.", "arc.audio.",
            "arc.mock.", "arc.backend."
    };
    private static final Set<String> ARC_HIDDEN =
            Set.of("arc.Files", "arc.util.OS", "arc.util.Reflect", "arc.util.Http", "arc.util.Threads");
    private static final String ARC_APPLICATION = "arc.backend.headless.HeadlessApplication";

    // Mods and scripts, saves and files, the updater; of the server only its console.
    private static final String[] MINDUSTRY_HIDDEN_PACKAGES = {"mindustry.mod.", "mindustry.io.", "mindustry.server."};
    private static final Set<String> MINDUSTRY_HIDDEN =
            Set.of("mindustry.net.BeControl", "mindustry.core.FileTree", "mindustry.core.Platform");
    private static final String SERVER_CONSOLE = "mindustry.server.ServerControl";

    // True once the filter is on the script engine. Without it /js runs nothing.
    private static boolean filtered;

    private Js() {
    }

    // Puts the class filter on the script engine, before any script can run. The console's js shares the
    // engine, so it is filtered too. Never throws: when it fails, /js stays off.
    public static void install() {
        if (filtered) {
            return;
        }

        try {
            Scripts scripts = Vars.mods.getScripts();

            arm(scripts.context, scripts.scope);
            filtered = true;
            PluginLog.info("/js: class filter on.");
        } catch (Throwable error) {
            PluginLog.err("/js is off: its class filter could not be switched on.", error);
        }
    }

    // The filter on this context and on every context made later (a new thread gets a new one), and the
    // classes the engine looked up before forgotten, so that they are asked about again.
    static void arm(Context context, Scriptable scope) {
        context.setClassShutter(Js::visible);

        ContextFactory.getGlobal().addListener(new ContextFactory.Listener() {
            @Override
            public void contextCreated(Context created) {
                created.setClassShutter(Js::visible);
            }

            @Override
            public void contextReleased(Context released) {
            }
        });

        ClassCache.get(scope).clearCaches();
    }

    // Whether a script may touch this class. The engine asks for every Java object a script gets hold of, not
    // only for names it writes. An inner class goes with the class around it, an array with what it holds.
    static boolean visible(String className) {
        if (className == null) {
            return false;
        }

        String name = className;

        if (name.startsWith("[")) {
            String element = name.substring(name.lastIndexOf('[') + 1);

            if (element.length() == 1) {
                return "ZBCSIJFD".contains(element);
            }

            if (!element.startsWith("L") || !element.endsWith(";")) {
                return false;
            }

            name = element.substring(1, element.length() - 1);
        }

        if (PRIMITIVES.contains(name) || ENGINE_MADE.matcher(name).matches()) {
            return true;
        }

        int inner = name.indexOf('$');

        if (inner >= 0) {
            name = name.substring(0, inner);
        }

        if (name.startsWith("java.lang.")) {
            return JAVA_LANG.contains(name.substring("java.lang.".length()));
        }

        // Only the classes directly in java.util: no zip or jar, and of java.util.concurrent one list.
        if (name.startsWith("java.util.")) {
            String simple = name.substring("java.util.".length());

            return name.equals(CONNECTIONS_LIST)
                    || (simple.indexOf('.') < 0 && !JAVA_UTIL_HIDDEN.contains(simple) && !simple.contains("ResourceBundle"));
        }

        if (name.startsWith("arc.")) {
            return name.equals(ARC_APPLICATION) || (!startsWithAny(name, ARC_HIDDEN_PACKAGES) && !ARC_HIDDEN.contains(name));
        }

        if (name.startsWith("mindustry.")) {
            return name.equals(SERVER_CONSOLE)
                    || (!startsWithAny(name, MINDUSTRY_HIDDEN_PACKAGES) && !MINDUSTRY_HIDDEN.contains(name));
        }

        return false;
    }

    private static boolean startsWithAny(String name, String[] prefixes) {
        for (String prefix : prefixes) {
            if (name.startsWith(prefix)) {
                return true;
            }
        }

        return false;
    }

    // Logs the script with its runner's name (an audit line for arbitrary code), then runs it next frame.
    public static void run(Player player, String script) {
        PluginLog.info("@ ran /js: @", player.plainName(), script);

        // A script can touch anything, so it is posted onto the main thread the console's js runs on.
        Core.app.post(() -> runNow(player, script));
    }

    private static void runNow(Player player, String script) {
        // Without its filter a script would reach every file the server can read, so none runs.
        if (!filtered) {
            player.sendMessage("[scarlet]/js is off on this server: its class filter could not be switched on."
                    + " The server console says why.[]");
            return;
        }

        String result;

        try {
            // runConsole never throws: a script error comes back as its text.
            result = Vars.mods.getScripts().runConsole(script);
        } catch (Throwable error) {
            PluginLog.err("/js failed.", error);
            result = String.valueOf(error);
        }

        // The frame the post cost is enough for a disconnect to land.
        if (player.con() != null && !player.con().isConnected()) {
            return;
        }

        Text.of().lightGray("> ").white(display(result)).sendTo(player);
    }

    // The result as chat text: colour markup escaped ([1,2,3] is data, not a tag) and long output cut.
    private static String display(String result) {
        String text = result == null ? "null" : result;

        if (text.length() > MAX_RESULT_LENGTH) {
            text = text.substring(0, MAX_RESULT_LENGTH) + "... (cut)";
        }

        return text.replace("[", "[[");
    }
}
