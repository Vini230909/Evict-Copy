// Standalone regression checks for the /play menus: every mode reserves a match server in its mode.
package Extinction.matches.menus;

import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.TimeUnit;

import Extinction.Config;
import Extinction.discord.chatlog.ChatLogReporter;
import Extinction.matches.MatchMode;
import Extinction.matches.MatchSlot;
import Extinction.matches.Matches;
import arc.Core;
import arc.Settings;
import arc.mock.MockApplication;
import arc.mock.MockFiles;
import arc.util.CommandHandler;
import arc.util.I18NBundle;
import mindustry.Vars;
import mindustry.gen.Groups;
import mindustry.gen.MenuCallPacket;
import mindustry.gen.Player;
import mindustry.net.Net;
import mindustry.net.NetConnection;
import mindustry.ui.Menus;

public final class PlayMenuTest {
    private static int checks;
    private static Map<Integer, MatchSlot> workers;

    public static void main(String[] args) throws Exception {
        require(!Files.exists(Path.of("config")), "tests require a fresh working directory");
        Core.app = new MockApplication();
        Core.files = new MockFiles();
        Core.settings = new Settings();
        Core.bundle = I18NBundle.createEmptyBundle();
        Vars.headless = true;
        Vars.net = new Net(null) {
            @Override public boolean server() { return true; }
            @Override public void send(Object packet, boolean reliable) {}
        };
        Groups.init();
        Config.duelServerIp = "127.0.0.1";
        Matches matches = new Matches(null, null, ignored -> {}, new ChatLogReporter());
        // Reserve real slots, but never execute the background task that launches a server.
        field(Matches.class, "spawnExecutor").set(matches, new DeferredExecutor());
        workers = workerSlots(matches);
        testMenus(new Matchmaking(matches));
        System.out.println("PASS: " + checks + " /play checks");
    }

    private static void testMenus(Matchmaking mm) throws Exception {
        TestPlayer a = new TestPlayer("Alice"), b = new TestPlayer("Bob");
        TestPlayer c = new TestPlayer("Carol"), d = new TestPlayer("Dave");
        CommandHandler commands = new CommandHandler("/");
        Extinction.commands.Player.register(commands, mm, null, null, null, null, null, null, null, null, null);
        commands.handleMessage("/p", a);
        click(a, "Training");
        launched(MatchMode.TRAINING);
        commands.handleMessage("/play", a);
        click(a, "Sandbox");
        launched(MatchMode.SANDBOX);

        commands.handleMessage("/p", a);
        click(a, "Unranked");
        click(a, "Bob");
        click(b, "Accept");
        launched(MatchMode.ONE_VS_ONE);

        commands.handleMessage("/p", a);
        click(a, "1v1");
        click(a, "Bob");
        click(b, "Accept");
        launched(MatchMode.RANKED);

        commands.handleMessage("/p", a);
        click(a, "Teams");
        click(a, "Next team");
        click(a, "Bob");
        click(a, "Done");
        click(b, "Accept");
        launched(MatchMode.TEAMS);

        commands.handleMessage("/p", a);
        click(a, "Random Teams");
        click(a, "2");
        click(a, "Bob");
        click(a, "Done");
        click(b, "Accept");
        launched(MatchMode.TEAMS);
        commands.handleMessage("/p", a);
        click(a, "FFA");
        click(a, "Bob");
        click(a, "Done");
        click(b, "Accept");
        launched(MatchMode.FFA);
    }

    private static void launched(MatchMode mode) {
        require(workers.size() == 1, "one match reserved for " + mode);
        MatchSlot slot = workers.values().iterator().next();
        require(slot.mode == mode, "correct game reserved");
        require(slot.process == null, "test never launches a worker process");
        workers.clear();
    }

    private static void click(TestPlayer player, String text) { click(player, player.menu, text); }

    private static void click(TestPlayer player, MenuCallPacket menu, String text) {
        int option = 0;
        for (String[] row : menu.options) {
            for (String cell : row) {
                if (cell.contains(text)) { Menus.menuChoose(player, menu.menuId, option); return; }
                option++;
            }
        }
        throw new AssertionError("No button " + text + " in " + menu.title);
    }

    private static Field field(Class<?> type, String name) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field;
    }

    @SuppressWarnings("unchecked")
    private static Map<Integer, MatchSlot> workerSlots(Matches matches) throws Exception {
        return (Map<Integer, MatchSlot>) field(Matches.class, "workers").get(matches);
    }

    private static void require(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    private static final class DeferredExecutor extends AbstractExecutorService {
        @Override public void execute(Runnable task) {}
        @Override public void shutdown() {}
        @Override public List<Runnable> shutdownNow() { return List.of(); }
        @Override public boolean isShutdown() { return false; }
        @Override public boolean isTerminated() { return false; }
        @Override public boolean awaitTermination(long timeout, TimeUnit unit) { return false; }
    }

    private static final class TestPlayer extends Player {
        final List<String> messages = new ArrayList<>();
        MenuCallPacket menu;
        TestPlayer(String uuid) {
            name = uuid;
            con = new NetConnection("127.0.0.1") {
                @Override public void send(Object packet, boolean reliable) {
                    if (packet instanceof MenuCallPacket sent) menu = sent;
                }
                @Override public void close() {}
            };
            con.uuid = uuid;
            Groups.player.add(this);
        }
        @Override public void sendMessage(String message) { messages.add(message); }
    }
}
