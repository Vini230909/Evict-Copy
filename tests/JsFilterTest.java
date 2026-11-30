// Checks the class filter of /js: which classes a script may touch, on the first context and on another thread's, and that /js runs nothing without it.
package Extinction.server;

import arc.Core;
import arc.files.Fi;
import arc.mock.MockApplication;
import arc.util.Log;
import mindustry.Vars;
import mindustry.gen.Player;
import rhino.Context;
import rhino.ImporterTopLevel;
import rhino.RhinoException;
import rhino.Scriptable;
import rhino.ScriptableObject;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class JsFilterTest {
    static final String SECRET = "DISCORD_CHAT_BOT_TOKEN=not-a-real-token";
    static final String OFF = "[scarlet]/js is off on this server: its class filter could not be switched on."
            + " The server console says why.[]";

    static final List<String> console = new ArrayList<>();
    static int checks;

    static void require(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) throws Exception {
        Log.logger = (level, text) -> console.add(text);
        visibleNames();
        offWithoutFilter();
        realContext();
        System.out.println("/js filter checks passed: " + checks);
    }

    static void visibleNames() {
        for (String name : List.of(
                // Primitives and arrays of what is visible.
                "int", "boolean", "double", "void", "[I", "[[F", "[B", "[Ljava.lang.String;", "[[Lmindustry.gen.Player;",
                // The engine's own classes: "new Runnable(){...}", and a function handed to Java.
                "adapter1", "adapter27", "jdk.proxy2.$Proxy14", "jdk.proxy11.$Proxy3",
                "java.lang.Object", "java.lang.String", "java.lang.CharSequence", "java.lang.StringBuilder", "java.lang.Number",
                "java.lang.Byte", "java.lang.Short", "java.lang.Integer", "java.lang.Long", "java.lang.Float", "java.lang.Double",
                "java.lang.Boolean", "java.lang.Character", "java.lang.Math", "java.lang.Iterable", "java.lang.Comparable",
                "java.lang.Runnable", "java.lang.Enum", "java.lang.Character$UnicodeBlock",
                "java.util.ArrayList", "java.util.HashMap", "java.util.HashMap$Node", "java.util.Arrays", "java.util.Arrays$ArrayList",
                "java.util.Collections$UnmodifiableList", "java.util.Random", "java.util.UUID", "java.util.Objects",
                // The one class below java.util: the game hands out its connections in it.
                "java.util.concurrent.CopyOnWriteArrayList", "java.util.concurrent.CopyOnWriteArrayList$COWIterator",
                "[Ljava.util.concurrent.CopyOnWriteArrayList;",
                "arc.Core", "arc.Events", "arc.Settings", "arc.util.Strings", "arc.util.Log", "arc.util.Time", "arc.util.Timer",
                "arc.util.Timer$Task", "arc.util.CommandHandler", "arc.util.CommandHandler$CommandResponse", "arc.struct.Seq",
                "arc.struct.Seq$SeqIterable", "arc.math.Mathf", "arc.func.Cons", "arc.backend.headless.HeadlessApplication",
                "mindustry.Vars", "mindustry.gen.Groups", "mindustry.gen.Call", "mindustry.gen.Player", "mindustry.game.Team",
                "mindustry.game.Rules", "mindustry.game.EventType$PlayerJoin", "mindustry.core.World", "mindustry.core.GameState",
                "mindustry.core.NetServer", "mindustry.core.NetServer$$Lambda$57/0x0000000800c5d000", "mindustry.world.Tile",
                "mindustry.net.Administration", "mindustry.net.Administration$PlayerInfo", "mindustry.content.Blocks$1",
                "mindustry.server.ServerControl", "mindustry.server.ServerControl$1"
        )) {
            require(Js.visible(name), "a script may touch " + name);
        }

        for (String name : Arrays.asList(
                null, "", "$", "[", "[L", "[Lbroken", "[X", "void[]",
                // Files, streams, the network.
                "java.io.File", "java.io.FileInputStream", "java.nio.file.Files", "java.nio.file.Paths", "java.net.URL",
                "java.net.Socket", "[Ljava.io.File;", "[[Ljava.lang.Thread;",
                // The rest of java.lang: the process, threads, reflection.
                "java.lang.System", "java.lang.Class", "java.lang.Thread", "java.lang.Thread$State", "java.lang.Runtime",
                "java.lang.ProcessBuilder", "java.lang.ClassLoader", "java.lang.Void", "java.lang.Throwable",
                "java.lang.reflect.Method", "java.lang.reflect.Proxy", "java.lang.invoke.MethodHandles", "java.lang",
                // java.util: the named ones, and every package below it.
                "java.util.Timer", "java.util.TimerTask", "java.util.Scanner", "java.util.Formatter", "java.util.ServiceLoader",
                "java.util.Properties", "java.util.ResourceBundle", "java.util.ResourceBundle$Control",
                "java.util.PropertyResourceBundle", "java.util.ListResourceBundle", "java.util.concurrent.Executors",
                "java.util.concurrent.CopyOnWriteArraySet", "java.util.concurrent.CopyOnWriteArrayListX",
                "java.util.concurrent.ConcurrentHashMap", "java.util.concurrent.ConcurrentLinkedQueue", "java.util.concurrent.Future",
                "java.util.concurrent.locks.ReentrantLock", "java.util.concurrent.atomic.AtomicInteger",
                "java.util.function.Consumer", "java.util.zip.ZipFile", "java.util.jar.JarFile", "java.util.logging.Logger",
                "java.util.prefs.Preferences", "java.util",
                "arc.files.Fi", "arc.files.ZipFi", "arc.Files", "arc.Files$FileType", "arc.util.OS", "arc.util.Reflect",
                "arc.util.Http", "arc.util.Http$HttpRequest", "arc.util.Threads", "arc.util.io.Streams",
                "arc.util.serialization.Jval", "arc.util.serialization.Json", "arc.net.Client", "arc.assets.AssetManager",
                "arc.audio.Sound", "arc.mock.MockFiles", "arc.backend.headless.HeadlessFiles", "arc.backend.sdl.SdlApplication",
                "mindustry.mod.Mods", "mindustry.mod.Scripts", "mindustry.mod.Mods$LoadedMod", "mindustry.io.SaveIO",
                "mindustry.io.versions.Save1", "mindustry.server.ServerLauncher", "mindustry.server.ServerLauncher$1",
                "mindustry.net.BeControl", "mindustry.core.FileTree", "mindustry.core.Platform", "mindustry.core.Platform$1",
                // Everything else, the plugin and the script engine included.
                "Extinction.shared.Secrets", "Extinction.server.Js", "rhino.Context", "rhino.ContextFactory", "sun.misc.Unsafe",
                "jdk.internal.misc.Unsafe", "javax.script.ScriptEngine", "org.sqlite.JDBC", "com.sun.proxy.$Proxy1",
                "jdk.proxy2.Other", "jdk.proxy2.$Proxy", "jdk.proxy.$Proxy1", "adapter", "adapterX", "xadapter1", "adapter1x",
                "arcx.Foo", "mindustryx.Foo", "java.langx.Foo", "arc", "mindustry", "Vars"
        )) {
            require(!Js.visible(name), "a script may not touch " + name);
        }
    }

    // install() cannot reach a script engine here, which is the failure it has to survive: nothing thrown, one
    // line in the console, and /js answers that it is off instead of running anything.
    static void offWithoutFilter() {
        Core.app = new MockApplication() {
            @Override public void post(Runnable action) { action.run(); }
        };
        require(Vars.mods == null, "this test has no script engine");
        Js.install();
        require(console.stream().anyMatch(line -> line.contains("/js is off: its class filter could not be switched on.")),
                "a filter that cannot be switched on is said in the console");
        require(console.stream().noneMatch(line -> line.contains("/js: class filter on.")), "and is not claimed to be on");

        TestPlayer admin = new TestPlayer("[red]Boss");
        admin.admin = true;
        Js.run(admin, "Vars.dataDirectory.child(\"evict.env\").readString()");
        require(admin.messages.equals(List.of(OFF)), "without its filter /js answers that it is off: " + admin.messages);
        require(console.stream().anyMatch(line -> line.endsWith("Boss ran /js: Vars.dataDirectory.child(\"evict.env\").readString()")),
                "the attempt is still written down");
        require(console.stream().noneMatch(line -> line.contains("/js failed.")), "and no script was handed to the engine");
    }

    static void realContext() throws Exception {
        Files.createDirectories(Path.of("data"));
        Files.writeString(Path.of("data", "evict.env"), SECRET);
        Vars.dataDirectory = new Fi("data");

        Context context = Context.enter();
        Scriptable scope = new ImporterTopLevel(context);
        // What the game's own start-up script does before any filter can be on.
        run(context, scope, "importPackage(Packages.arc); importPackage(Packages.arc.files); importPackage(Packages.arc.struct);"
                + " importPackage(Packages.arc.util); importPackage(Packages.mindustry); var early = Packages.java.io.File;");

        // The hole, so that the checks below are known to have teeth: without the filter the file is read.
        require(SECRET.equals(String.valueOf(run(context, scope, "Vars.dataDirectory.child(\"evict.env\").readString()"))),
                "without the filter a script reads the secrets file");

        Js.arm(context, scope);

        for (String script : List.of(
                "Vars.dataDirectory.child(\"evict.env\").readString()",
                "Vars.dataDirectory",
                "new Fi(\"data/evict.env\").readString()",
                "new Packages.arc.files.Fi(\"data/evict.env\").readString()",
                "new Packages.java.io.File(\"made-by-script\").mkdir()",
                "new java.io.File(\"made-by-script\").mkdir()",
                "new early(\"made-by-script\").mkdir()",
                "Packages.java.nio.file.Files.readString(Packages.java.nio.file.Path.of(\"data/evict.env\"))",
                "Packages.arc.util.OS.exec(\"whoami\")",
                "OS.isWindows.toString()",
                "new java.lang.Thread()",
                "new Packages.java.lang.Thread()",
                "java.lang.Thread.currentThread()",
                "java.lang.System.getProperty(\"user.dir\")",
                "java.lang.Runtime.getRuntime()",
                "java.lang.Class.forName(\"java.io.File\")",
                "new Seq().getClass()",
                "new Seq().getClass().getClassLoader()",
                "new java.lang.Object().getClass()",
                "java.lang.String.__javaObject__",
                "Reflect.get(new Seq(), \"size\")",
                "Http.get(\"http://127.0.0.1:1/\")",
                "Threads.daemon(function(){})",
                "new java.util.Timer()",
                "new java.util.Scanner(\"x\")",
                "new java.util.Properties()",
                "java.util.concurrent.Executors.newSingleThreadExecutor()",
                "new java.util.concurrent.CopyOnWriteArraySet()",
                "new java.util.concurrent.ConcurrentHashMap()",
                "Packages.Extinction.server.Js.visible(\"x\")",
                "Packages.rhino.Context.getCurrentContext()",
                "Core.files.local(\"data/evict.env\")"
        )) {
            require(refused(context, scope, script), "a script may not: " + script);
        }
        require(!Files.exists(Path.of("made-by-script")), "and none of them left a mark on the disk");

        require("x".equals(String.valueOf(run(context, scope, "Strings.stripColors(\"[red]x\")"))), "Strings.stripColors works");
        require(number(run(context, scope, "new Seq().add(\"a\").add(\"b\").size")) == 2, "Seq works");
        require(number(run(context, scope, "var ran = 0; var task = new java.lang.Runnable(){run: function(){ ran += 1 }}; task.run(); ran")) == 1,
                "new java.lang.Runnable(){...} works");
        require(number(run(context, scope, "var seen = 0; var all = new Seq(); all.add(\"a\"); all.add(\"b\");"
                + " all.each(function(item){ seen += 1 }); seen")) == 2, "a function handed to Java as a Cons is called");
        require("ab".equals(String.valueOf(run(context, scope, "new java.lang.StringBuilder(\"a\").append(\"b\").toString()"))), "java.lang text works");
        require(number(run(context, scope, "new java.util.ArrayList().size() + java.lang.Integer.parseInt(\"41\") + java.lang.Math.abs(-1)")) == 42,
                "java.util collections and java.lang numbers work");
        require(number(run(context, scope, "java.util.Arrays.asList(1, 2, 3).size()")) == 3, "an inner class goes with the class around it");

        // Vars.net.getConnections() is a java.util.concurrent.CopyOnWriteArrayList: handed over by Java, as there.
        ScriptableObject.putProperty(scope, "connections", Context.javaToJS(new CopyOnWriteArrayList<>(List.of("a", "b")), scope));
        require(number(run(context, scope, "var walked = 0; var walk = connections.iterator();"
                + " while (walk.hasNext()) { walk.next(); walked += 1 } walked + connections.size()")) == 4,
                "the list the game hands out its connections in can be counted and walked");
        require(number(run(context, scope, "new java.util.concurrent.CopyOnWriteArrayList().size()")) == 0, "and named");
        require(String.valueOf(run(context, scope, "try { java.lang.Integer.parseInt(\"x\") } catch (error) { \"caught \" + error }"))
                .startsWith("caught "), "a script still catches what Java throws");

        // Another thread gets a context of its own; the filter is on that one as well.
        List<String> other = new ArrayList<>();
        Thread thread = new Thread(() -> {
            Context second = Context.enter();
            try {
                Scriptable fresh = new ImporterTopLevel(second);
                other.add(second == context ? "the same context" : "a context of its own");
                other.add(refused(second, fresh, "new Packages.java.io.File(\"made-by-thread\").mkdir()") ? "refused" : "ran");
                other.add(refused(second, fresh, "new Packages.arc.files.Fi(\"data/evict.env\").readString()") ? "refused" : "ran");
                other.add(String.valueOf(run(second, fresh, "Packages.arc.util.Strings.stripColors(\"[red]y\")")));
            } catch (Throwable error) {
                other.add("failed: " + error);
            } finally {
                Context.exit();
            }
        });
        thread.start();
        thread.join();
        require(other.equals(List.of("a context of its own", "refused", "refused", "y")), "a second thread's context is filtered too: " + other);
        require(!Files.exists(Path.of("made-by-thread")), "and left no mark either");

        // The filter cannot be put on twice or taken off again.
        boolean replaced;
        try {
            context.setClassShutter(name -> true);
            replaced = true;
        } catch (IllegalStateException expected) {
            replaced = false;
        }
        require(!replaced && refused(context, scope, "new Packages.java.io.File(\"made-by-script\").mkdir()"), "the filter stays what it is");
        Context.exit();
    }

    static Object run(Context context, Scriptable scope, String script) {
        Object result = context.evaluateString(scope, script, "test.js", 1);
        return result instanceof rhino.Wrapper wrapper ? wrapper.unwrap() : result;
    }

    // True when the engine refuses the script: it throws, and what it throws is the engine's own error.
    static boolean refused(Context context, Scriptable scope, String script) {
        try {
            context.evaluateString(scope, script, "test.js", 1);
            return false;
        } catch (RhinoException refusal) {
            return true;
        }
    }

    static double number(Object value) {
        return ((Number) value).doubleValue();
    }

    static final class TestPlayer extends Player {
        final List<String> messages = new ArrayList<>();

        TestPlayer(String nickname) {
            name = nickname;
        }

        @Override public void sendMessage(String message) {
            messages.add(message);
        }
    }
}
