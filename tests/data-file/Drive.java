// Drives the plugin's player database (config/evict-players.db) through one fixed script in the current folder
// and writes down what comes out: the tables after every step (steps.txt), every answer a call gave (answers.txt)
// and every log line (log.txt). Run once more as "Drive.java --dump" after that process has ended, it writes the
// file as the shutdown hook left it (final.txt). No clock value reaches these files: a moment is written as the
// step it came from, a playtime as "ok" when it lies inside what the script allows.
// The plugin's data classes are reached by reflection only, so this one file runs against a jar that has
// Extinction.players.PlayerDataManager and against one that has not. Run by compare.ps1.
import Extinction.discord.chatlog.ChatLogReporter;
import Extinction.matches.MatchMode;
import Extinction.matches.MatchResult;
import Extinction.matches.MatchSlot;
import arc.util.Log;
import mindustry.gen.Player;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;
import java.util.function.IntFunction;

public class Drive {

    private static final String DATABASE_FILE = "config/evict-players.db";
    private static final String DATABASE_URL = "jdbc:sqlite:" + DATABASE_FILE;

    // The three tables and the columns their rows are written down by.
    private static final String[][] TABLES = {
            {"players", "uuid"}, {"player_names", "uuid, name"}, {"duel_matches", "id"}
    };

    // Between two steps, so that no two steps read the same clock value.
    private static final long PAUSE_MILLIS = 40L;

    // A stretch of playtime long enough to be seen.
    private static final long PLAY_MILLIS = 300L;

    private static final long ANSWER_SECONDS = 10L;
    private static final int RESULT_PORT = 6700;
    private static final int CREDIT_PORT = 6701;

    private static final String ALICE = "uuid-alice";
    private static final String BOB = "uuid-bob";
    private static final String CAROL = "uuid-carol";
    private static final String DAVE = "uuid-dave";

    private static final Path LOG_FILE = Path.of("log.txt");
    private static final Path CLOCK_FILE = Path.of("clock.txt");
    private static final Object logLock = new Object();

    private static final Clock clock = new Clock();
    private static final List<String> stepLines = new ArrayList<>();
    private static final List<String> answerLines = new ArrayList<>();

    // The rows as the step before left them, with their real numbers: a step that changes nothing says "unchanged".
    private static List<String> rowsBefore;

    // The step that is running, and the last one an answer was written under.
    private static String step = "";
    private static String answeredStep = "";

    // The slot MatchReports is given for whatever port it asks.
    private static volatile MatchSlot currentSlot;

    public static void main(String[] arguments) throws Exception {
        if (arguments.length > 0 && arguments[0].equals("--dump")) {
            dumpAfterTheEnd();
            return;
        }

        String caseName = arguments[0];
        Path casesFolder = Path.of(arguments.length > 1 ? arguments[1] : "cases");

        captureLog();

        // start - the prepared file, then the objects, then start().
        begin("start", 0L);
        if (!caseName.equals("missing")) {
            prepare(casesFolder.resolve(caseName + ".sql"));
        }
        Server hub = server(false);
        call(hub, "start");
        settle(hub);
        end(true);

        // Four players join.
        for (String name : new String[]{"Alice", "Bob", "Carol", "Dave"}) {
            begin("join-" + name.toLowerCase(Locale.ROOT), PAUSE_MILLIS);
            join(hub, uuid(name), name);
            settle(hub);
            end(false);
        }

        begin("round", PLAY_MILLIS);
        beginRound(hub);
        settle(hub);
        end(false);

        // carol leaves, comes back under another name and leaves again.
        begin("leave-carol", PLAY_MILLIS);
        leave(hub, CAROL);
        settle(hub);
        end(false);

        begin("join-zed", PAUSE_MILLIS);
        join(hub, CAROL, "Zed");
        settle(hub);
        end(false);

        begin("leave-zed", PLAY_MILLIS);
        leave(hub, CAROL);
        settle(hub);
        end(false);

        // Finished matches, as a match server reports them through its result file.
        Object reports = build(exists("Extinction.matches.MatchReports")
                ? "Extinction.matches.MatchReports" : "Extinction.matches.WorkerReports", hub);
        String[][] duel = {{"Alice"}, {"Bob"}};
        String[][] twoTeams = {{"Alice", "Carol"}, {"Bob", "Dave"}};
        String[][] everyone = {{"Alice"}, {"Bob"}, {"Carol"}, {"Dave"}};

        begin("casual", PAUSE_MILLIS);
        report(reports, MatchMode.ONE_VS_ONE, duel, new MatchResult("1v1", List.of(ALICE), List.of(BOB), "victory"));
        settle(hub);
        end(false);

        begin("ranked", PAUSE_MILLIS);
        report(reports, MatchMode.RANKED, duel, new MatchResult("ranked", List.of(ALICE), List.of(BOB), "victory"));
        settle(hub);
        end(false);

        begin("ranked-direct", PAUSE_MILLIS);
        answer("recordRankedResult uuid-bob beats uuid-alice", hub, ask(hub, "recordRankedResult", BOB, "Bob", ALICE, "Alice"));
        settle(hub);
        end(false);

        begin("teams", PAUSE_MILLIS);
        report(reports, MatchMode.TEAMS, twoTeams, new MatchResult("teams", List.of(ALICE, CAROL), List.of(BOB, DAVE), "victory"));
        settle(hub);
        end(false);

        begin("ffa", PAUSE_MILLIS);
        report(reports, MatchMode.FFA, everyone, new MatchResult("ffa", List.of(DAVE), List.of(ALICE, BOB, CAROL), "victory"));
        settle(hub);
        end(false);

        begin("void-ranked", PAUSE_MILLIS);
        report(reports, MatchMode.RANKED, duel, MatchResult.noContest("ranked", BOB));
        settle(hub);
        end(false);

        begin("void-teams", PAUSE_MILLIS);
        report(reports, MatchMode.TEAMS, twoTeams, MatchResult.noContest("teams", BOB));
        settle(hub);
        end(false);

        begin("training", PAUSE_MILLIS);
        report(reports, MatchMode.TRAINING, new String[][]{{"Alice"}}, new MatchResult("training", List.of(ALICE), List.of(), "surrender"));
        settle(hub);
        end(false);

        // Playtime from a match server: its status file gains one entry each time.
        MatchSlot creditSlot = slot(CREDIT_PORT, MatchMode.ONE_VS_ONE, duel);

        begin("credit-alice", PAUSE_MILLIS);
        credit(reports, creditSlot, "uuid-alice:60000", "");
        clock.credited(ALICE, 60000L, true);
        settle(hub);
        end(false);

        begin("credit-carol", PAUSE_MILLIS);
        credit(reports, creditSlot, "uuid-alice:60000,uuid-carol:5000", "");
        clock.credited(CAROL, 5000L, false);
        settle(hub);
        end(false);

        begin("credit-ghost", PAUSE_MILLIS);
        credit(reports, creditSlot, "uuid-alice:60000,uuid-carol:5000,uuid-ghost:5000", "");
        clock.credited("uuid-ghost", 5000L, false);
        settle(hub);
        end(false);

        begin("credit-erin", PAUSE_MILLIS);
        credit(reports, creditSlot, "uuid-alice:60000,uuid-carol:5000,uuid-ghost:5000,uuid-erin:7000", "Erin|uuid-erin");
        clock.credited("uuid-erin", 7000L, true);
        settle(hub);
        end(false);

        begin("credit-erika", PAUSE_MILLIS);
        credit(reports, creditSlot, "uuid-alice:60000,uuid-carol:5000,uuid-ghost:5000,uuid-erin:7000,uuid-erika:8000",
                "Erin|uuid-erin,Erika|uuid-erika");
        clock.credited("uuid-erika", 8000L, true);
        settle(hub);
        end(false);

        // Setting an ELO.
        begin("elo-up", PAUSE_MILLIS);
        answer("setElo uuid-bob 1500", hub, ask(hub, "setElo", BOB, 1500));
        settle(hub);
        end(false);

        begin("elo-down", PAUSE_MILLIS);
        answer("setElo uuid-bob 900", hub, ask(hub, "setElo", BOB, 900));
        settle(hub);
        end(false);

        begin("elo-ghost", PAUSE_MILLIS);
        answer("setElo uuid-ghost 1200", hub, ask(hub, "setElo", "uuid-ghost", 1200));
        settle(hub);
        end(false);

        // Every kind of read.
        begin("answers", PAUSE_MILLIS);
        for (String query : new String[]{"", "ali", "ALICE", "carol", "%", "uuid-da"}) {
            answer("searchPlayerInfo '" + query + "'", hub, ask(hub, "searchPlayerInfo", query));
        }
        answer("findPlayerInfoByUuid uuid-alice", hub, ask(hub, "findPlayerInfoByUuid", ALICE));
        answer("findPlayerInfoByUuid uuid-ghost", hub, ask(hub, "findPlayerInfoByUuid", "uuid-ghost"));
        answer("topRankedByElo 10", hub, ask(hub, "topRankedByElo", 10));
        answer("findDuelHistory uuid-bob", hub, ask(hub, historyQuestion(hub), BOB));
        snapshot(hub);
        settle(hub);
        end(false);

        // The console's playerinfo and elo, and /top; their answers are log lines and one message.
        begin("console", PAUSE_MILLIS);
        Object stats = build("Extinction.players.PlayerStats", hub);
        on(stats, "log", "Erin");
        settle(hub);
        on(stats, "log", "Eri");
        settle(hub);
        on(stats, "log", "nobody");
        settle(hub);
        on(stats, "setElo", (Object) new String[]{"Alice", "1234"});
        settle(hub);
        on(stats, "setElo", (Object) new String[]{"Eri", "5"});
        settle(hub);
        Guest viewer = new Guest("uuid-viewer", "Viewer");
        on(leaderboard(hub), "show", viewer, 10);
        settle(hub);
        synchronized (viewer.messages) {
            if (viewer.messages.isEmpty()) {
                write("Leaderboard.show: no message");
            }
            for (String message : viewer.messages) {
                write("Leaderboard.show: " + plain(message));
            }
        }
        end(false);

        // A match server beside the hub: a second set of objects on the same file. It must leave the file alone.
        begin("match-server", PAUSE_MILLIS);
        Server matchServer = server(true);
        call(matchServer, "useHubDatabase", new File(DATABASE_FILE));
        call(matchServer, "start");
        settle(matchServer);
        join(matchServer, "uuid-wanda", "Wanda");
        settle(matchServer);
        Thread.sleep(PLAY_MILLIS);
        leave(matchServer, "uuid-wanda");
        settle(matchServer);
        join(matchServer, "uuid-wilma", "Wilma");
        settle(matchServer);
        call(matchServer, "recordNoContest", MatchMode.RANKED, List.of(ALICE, BOB), List.of("Alice", "Bob"));
        settle(matchServer);
        answer("setElo uuid-alice 5", matchServer, ask(matchServer, "setElo", ALICE, 5));
        settle(matchServer);
        call(matchServer, "addExternalPlaytime", ALICE, "Alice", 1000L);
        settle(matchServer);
        answer("searchPlayerInfo 'ali'", matchServer, ask(matchServer, "searchPlayerInfo", "ali"));
        answer("findDuelHistory uuid-bob", matchServer, ask(matchServer, historyQuestion(matchServer), BOB));
        snapshot(matchServer);
        settle(matchServer);
        end(false);

        Files.write(Path.of("steps.txt"), stepLines, StandardCharsets.UTF_8);
        Files.write(Path.of("answers.txt"), answerLines, StandardCharsets.UTF_8);

        // burst - ten joins without waiting for the writer thread, then main returns: alice, bob, dave and the
        // ten are still connected and the shutdown hook has to write what is queued and what is open.
        begin("burst", PAUSE_MILLIS);
        for (int index = 0; index < 10; index++) {
            join(hub, "uuid-burst-" + index, "Burst" + index);
        }
        long burstEnded = clock.endStep();

        // The clock must have moved on before the hook reads it, or its moment could not be told from the burst's.
        while (System.currentTimeMillis() <= burstEnded) {
            Thread.onSpinWait();
        }
        clock.mainEnded = System.currentTimeMillis();
        clock.save(hub);
    }

    // The second run, after the first process has ended: schema and rows as the shutdown hook left them.
    private static void dumpAfterTheEnd() throws Exception {
        clock.load(System.currentTimeMillis());

        List<String> lines = new ArrayList<>(readSchema());
        List<String> shown = new ArrayList<>();
        readRows(new ArrayList<>(), shown);
        lines.addAll(shown);
        Files.write(Path.of("final.txt"), lines, StandardCharsets.UTF_8);
    }

    // ---- the script's moves ----

    private static String uuid(String name) {
        return "uuid-" + name.toLowerCase(Locale.ROOT);
    }

    private static void join(Server server, String uuid, String name) throws Exception {
        long before = System.currentTimeMillis();
        call(server, "handlePlayerJoin", new Guest(uuid, name));
        long after = System.currentTimeMillis();

        // A second join of a connected player opens nothing, as in the plugin.
        if (server.open.putIfAbsent(uuid, new long[]{before, after}) == null && !server.matchServer) {
            clock.played.add(uuid);
        }
    }

    private static void leave(Server server, String uuid) throws Exception {
        long before = System.currentTimeMillis();
        call(server, "handlePlayerLeave", new Guest(uuid, "?"));
        long after = System.currentTimeMillis();
        long[] started = server.open.remove(uuid);

        if (started != null) {
            clock.playedStretch(server, uuid, started, before, after);
        }
    }

    private static void beginRound(Server server) throws Exception {
        long before = System.currentTimeMillis();
        call(server, "beginRound");
        long after = System.currentTimeMillis();

        for (Map.Entry<String, long[]> session : server.open.entrySet()) {
            clock.playedStretch(server, session.getKey(), session.getValue(), before, after);
            session.setValue(new long[]{before, after});
        }
    }

    private static MatchSlot slot(int port, MatchMode mode, String[][] teams) {
        MatchSlot slot = new MatchSlot(port);
        slot.mode = mode;

        for (int team = 0; team < teams.length; team++) {
            for (String name : teams[team]) {
                slot.participants.add(new MatchSlot.Participant(uuid(name), name, name, team));
            }
        }

        return slot;
    }

    // A match server's result file in its folder, then the hub reads it.
    private static void report(Object reports, MatchMode mode, String[][] teams, MatchResult result) throws Exception {
        MatchSlot slot = slot(RESULT_PORT, mode, teams);
        currentSlot = slot;
        result.write(new File(matchFolder(RESULT_PORT), "result.properties"));
        on(reports, "logResult", slot);
    }

    // A match server's last status file in its folder, then the hub credits the playtime in it.
    private static void credit(Object reports, MatchSlot slot, String playtime, String players) throws Exception {
        File folder = matchFolder(slot.port);
        Files.createDirectories(folder.toPath());
        Files.writeString(
                new File(folder, "status.properties").toPath(),
                "playtime=" + playtime + "\nplayers=" + players + "\n",
                StandardCharsets.ISO_8859_1
        );
        currentSlot = slot;
        on(reports, "creditFinalPlaytime", slot);
    }

    // sessionPlaytimeSnapshot(): its uuids, each with "ok" when the time lies inside what the script allows.
    private static void snapshot(Server server) throws Exception {
        long asked = System.currentTimeMillis();
        Map<?, ?> snapshot = (Map<?, ?>) call(server, "sessionPlaytimeSnapshot");
        long answered = System.currentTimeMillis();
        Map<String, Long> sorted = new TreeMap<>();

        for (Map.Entry<?, ?> entry : snapshot.entrySet()) {
            sorted.put((String) entry.getKey(), (Long) entry.getValue());
        }

        write("sessionPlaytimeSnapshot: " + sorted.size() + " players");

        for (Map.Entry<String, Long> entry : sorted.entrySet()) {
            write("  " + entry.getKey() + "=" + clock.sessionTime(server, entry.getKey(), entry.getValue(), asked, answered));
        }
    }

    // ---- steps, answers, the log ----

    private static void begin(String name, long waitMillis) throws Exception {
        Thread.sleep(waitMillis);
        step = name;
        clock.beginStep(name);
    }

    // Closes the step and writes the three tables down, with the schema after the first one.
    private static void end(boolean withSchema) throws Exception {
        clock.endStep();

        List<String> rows = new ArrayList<>();
        List<String> shown = new ArrayList<>();
        readRows(rows, shown);

        stepLines.add("== " + step);

        if (withSchema) {
            stepLines.addAll(readSchema());
        }

        if (rows.equals(rowsBefore)) {
            stepLines.add("unchanged");
        } else {
            stepLines.addAll(shown);
        }

        rowsBefore = rows;
    }

    private static void write(String line) {
        if (!step.equals(answeredStep)) {
            answerLines.add("== " + step);
            answeredStep = step;
        }

        answerLines.add(line);
    }

    private static void answer(String title, Server server, Answer answer) throws Exception {
        if (!answer.given) {
            write(title + ": no answer");
        } else if (answer.value == null) {
            write(title + ": none");
        } else if (answer.value instanceof List<?> list) {
            write(title + ": " + list.size() + " found");

            for (Object element : list) {
                write("  " + shown(element, server, answer));
            }
        } else {
            write(title + ": " + shown(answer.value, server, answer));
        }
    }

    // A record as field=value, its moments and its playtime written as what they must be; anything else as it is.
    private static String shown(Object value, Server server, Answer answer) throws Exception {
        if (value == null || !value.getClass().isRecord()) {
            return plain(value);
        }

        StringBuilder text = new StringBuilder();
        String uuid = null;

        for (RecordComponent component : value.getClass().getRecordComponents()) {
            Method accessor = component.getAccessor();
            accessor.setAccessible(true);
            Object field = accessor.invoke(value);
            String name = component.getName();
            String written;

            if (name.equals("uuid")) {
                uuid = (String) field;
            }

            if (name.equals("firstSeenMillis") || name.equals("lastSeenMillis") || name.equals("playedAtMillis")) {
                written = clock.moment((Long) field);
            } else if (name.equals("totalPlaytimeMillis")) {
                written = clock.playtime(uuid, (Long) field, server.open.get(uuid), answer.asked, answer.answered);
            } else {
                written = plain(field);
            }

            text.append(text.length() == 0 ? "" : " | ").append(name).append('=').append(written);
        }

        return text.toString();
    }

    // One line stays one line.
    private static String plain(Object value) {
        return String.valueOf(value).replace("\\", "\\\\").replace("\n", "\\n").replace("\r", "\\r");
    }

    // Every log line goes into log.txt at once, so a line logged while the process ends is there as well.
    private static void captureLog() throws Exception {
        Files.writeString(LOG_FILE, "", StandardCharsets.UTF_8);
        Log.useColors = false;
        Log.logger = (level, text) -> {
            StringBuilder lines = new StringBuilder();
            boolean first = true;

            for (String line : text.split("\n")) {
                line = line.endsWith("\r") ? line.substring(0, line.length() - 1) : line;

                // Of a stack trace only the lines without a tab: the "at ..." lines name classes that moved.
                if (line.startsWith("\t")) {
                    continue;
                }

                lines.append(first ? level + " " + line : line).append('\n');
                first = false;
            }

            synchronized (logLock) {
                try {
                    Files.writeString(LOG_FILE, lines, StandardCharsets.UTF_8, StandardOpenOption.APPEND);
                } catch (IOException exception) {
                    throw new UncheckedIOException(exception);
                }
            }
        };
    }

    // ---- the file, through a connection of the probe's own ----

    // The case's SQL, statement by statement: a statement ends with a line that ends with ";".
    private static void prepare(Path sqlFile) throws Exception {
        Files.createDirectories(Path.of("config"));

        try (Connection connection = DriverManager.getConnection(DATABASE_URL); Statement runner = connection.createStatement()) {
            StringBuilder statement = new StringBuilder();

            for (String line : Files.readAllLines(sqlFile, StandardCharsets.UTF_8)) {
                String trimmed = line.strip();

                if (trimmed.isEmpty() || trimmed.startsWith("--")) {
                    continue;
                }

                statement.append(statement.length() == 0 ? "" : "\n").append(trimmed);

                if (trimmed.endsWith(";")) {
                    runner.execute(statement.substring(0, statement.length() - 1));
                    statement.setLength(0);
                }
            }

            if (statement.length() > 0) {
                throw new IllegalStateException("The last statement of " + sqlFile + " has no ';'.");
            }
        }

        // What the prepared file brings along is exact: its moments are written as numbers, its playtimes too.
        try (Connection connection = DriverManager.getConnection(DATABASE_URL); Statement reader = connection.createStatement()) {
            for (String[] table : TABLES) {
                if (!tableNames(reader).contains(table[0])) {
                    continue;
                }

                try (ResultSet rows = reader.executeQuery("SELECT * FROM " + table[0])) {
                    ResultSetMetaData columns = rows.getMetaData();

                    while (rows.next()) {
                        for (int column = 1; column <= columns.getColumnCount(); column++) {
                            String name = columns.getColumnName(column);

                            if (isMoment(name)) {
                                clock.preparedMoments.add(rows.getLong(column));
                            } else if (table[0].equals("players") && name.equals("total_playtime_ms")) {
                                long playtime = rows.getLong(column);
                                clock.stored.put(rows.getString("uuid"), new long[]{playtime, playtime});
                            }
                        }
                    }
                }
            }
        }
    }

    private static Set<String> tableNames(Statement reader) throws Exception {
        Set<String> names = new TreeSet<>();

        try (ResultSet rows = reader.executeQuery("SELECT name FROM sqlite_master WHERE type = 'table'")) {
            while (rows.next()) {
                names.add(rows.getString(1));
            }
        }

        return names;
    }

    private static boolean isMoment(String column) {
        return column.equals("first_seen_ms") || column.equals("last_seen_ms") || column.equals("played_at_ms");
    }

    // PRAGMA user_version and every line of sqlite_master, in the order the lines were made.
    private static List<String> readSchema() throws Exception {
        List<String> lines = new ArrayList<>();

        try (Connection connection = DriverManager.getConnection(DATABASE_URL); Statement reader = connection.createStatement()) {
            try (ResultSet rows = reader.executeQuery("PRAGMA user_version")) {
                lines.add("user_version=" + (rows.next() ? rows.getInt(1) : "?"));
            }

            try (ResultSet rows = reader.executeQuery("SELECT type, name, tbl_name, rootpage, sql FROM sqlite_master ORDER BY rowid")) {
                while (rows.next()) {
                    lines.add("sqlite_master | type=" + plain(rows.getString(1)) + " | name=" + plain(rows.getString(2))
                            + " | tbl_name=" + plain(rows.getString(3)) + " | rootpage=" + rows.getInt(4)
                            + " | sql=" + plain(rows.getString(5)));
                }
            }
        }

        return lines;
    }

    // Every row of the three tables as column=value: once with its real numbers, once as it is written down.
    private static void readRows(List<String> real, List<String> shown) throws Exception {
        try (Connection connection = DriverManager.getConnection(DATABASE_URL); Statement reader = connection.createStatement()) {
            Set<String> present = tableNames(reader);
            clock.rows.clear();

            for (String[] table : TABLES) {
                if (!present.contains(table[0])) {
                    real.add(table[0] + " | no such table");
                    shown.add(table[0] + " | no such table");
                    continue;
                }

                int count = 0;

                try (ResultSet rows = reader.executeQuery("SELECT * FROM " + table[0] + " ORDER BY " + table[1])) {
                    ResultSetMetaData columns = rows.getMetaData();

                    while (rows.next()) {
                        StringBuilder realLine = new StringBuilder(table[0]);
                        StringBuilder shownLine = new StringBuilder(table[0]);
                        String uuid = null;
                        count++;

                        for (int column = 1; column <= columns.getColumnCount(); column++) {
                            String name = columns.getColumnName(column);
                            Object value = rows.getObject(column);
                            String written = plain(value);

                            if (table[0].equals("players") && name.equals("uuid")) {
                                uuid = String.valueOf(value);
                                clock.rows.add(uuid);
                            }

                            if (isMoment(name) && value instanceof Number moment) {
                                written = clock.moment(moment.longValue());
                            } else if (table[0].equals("players") && name.equals("total_playtime_ms") && value instanceof Number playtime) {
                                written = clock.playtime(uuid, playtime.longValue(), null, 0L, 0L);
                            }

                            realLine.append(" | ").append(name).append('=').append(plain(value));
                            shownLine.append(" | ").append(name).append('=').append(written);
                        }

                        real.add(realLine.toString());
                        shown.add(shownLine.toString());
                    }
                }

                if (count == 0) {
                    real.add(table[0] + " | no rows");
                    shown.add(table[0] + " | no rows");
                }
            }
        }
    }

    // ---- the plugin's objects, by reflection ----

    // One set of the plugin's data objects, as one server process holds them, and the sessions the script opened on it.
    private static final class Server {
        final boolean matchServer;
        final List<Object> objects = new ArrayList<>();

        // uuid -> the clock just before and just after the join or the round start its session runs from.
        final Map<String, long[]> open = new TreeMap<>();

        // Match server only, which writes no playtime: uuid -> the lowest and the highest time it has closed off.
        final Map<String, long[]> closed = new TreeMap<>();

        Server(boolean matchServer) {
            this.matchServer = matchServer;
        }
    }

    // The data objects: one PlayerDataManager and its field history where that class exists, else the five,
    // built as the plugin builds them.
    private static Server server(boolean matchServer) throws Exception {
        Server server = new Server(matchServer);

        if (exists("Extinction.players.PlayerDataManager")) {
            Object manager = build("Extinction.players.PlayerDataManager", server);
            server.objects.add(manager);
            server.objects.add(manager.getClass().getField("history").get(manager));
        } else {
            for (String name : new String[]{"PlayerDb", "Playtime", "StoredPlayers", "Leaderboard", "MatchHistory"}) {
                server.objects.add(build("Extinction.players." + name, server));
            }
        }

        return server;
    }

    private static boolean exists(String className) {
        try {
            Class.forName(className);
            return true;
        } catch (ClassNotFoundException missing) {
            return false;
        }
    }

    // A match server's folder for a port: the static dir(int) of MatchFolder where that class exists, else of
    // WorkerFolder, its name before step 5 of the restructure.
    private static File matchFolder(int port) throws Exception {
        Class<?> holder = Class.forName(exists("Extinction.matches.MatchFolder")
                ? "Extinction.matches.MatchFolder" : "Extinction.matches.WorkerFolder");
        return (File) invoke(null, holder.getMethod("dir", int.class), new Object[]{port});
    }

    // The question for a player's matches: findHistory where a data object has a public method of that name, else
    // findDuelHistory, its name before step 5 of the restructure.
    private static String historyQuestion(Server server) {
        for (Object object : server.objects) {
            for (Method method : object.getClass().getDeclaredMethods()) {
                if (method.getName().equals("findHistory") && Modifier.isPublic(method.getModifiers())) {
                    return "findHistory";
                }
            }
        }

        return "findDuelHistory";
    }

    // The Leaderboard among the data objects, else one built on them.
    private static Object leaderboard(Server server) throws Exception {
        for (Object object : server.objects) {
            if (object.getClass().getName().equals("Extinction.players.Leaderboard")) {
                return object;
            }
        }

        return build("Extinction.players.Leaderboard", server);
    }

    // An object from its one public constructor, each parameter filled by its type: a data object, a Consumer
    // that does nothing, an IntFunction that gives the slot, a new ChatLogReporter, else null.
    private static Object build(String className, Server server) throws Exception {
        Constructor<?>[] constructors = Class.forName(className).getConstructors();

        if (constructors.length != 1) {
            throw new IllegalStateException(className + " has " + constructors.length + " public constructors.");
        }

        Class<?>[] parameters = constructors[0].getParameterTypes();
        Object[] arguments = new Object[parameters.length];

        for (int index = 0; index < parameters.length; index++) {
            arguments[index] = fill(parameters[index], server);
        }

        try {
            return constructors[0].newInstance(arguments);
        } catch (InvocationTargetException thrown) {
            throw rethrown(thrown);
        }
    }

    private static Object fill(Class<?> type, Server server) {
        for (Object object : server.objects) {
            if (type.isInstance(object)) {
                return object;
            }
        }

        if (type == Consumer.class) {
            return (Consumer<Object>) ignored -> {
            };
        }

        if (type == IntFunction.class) {
            return (IntFunction<MatchSlot>) port -> currentSlot;
        }

        if (type == ChatLogReporter.class) {
            return new ChatLogReporter();
        }

        return null;
    }

    // A call on the data objects: the one public method of that name and argument count among them.
    private static Object call(Server server, String name, Object... arguments) throws Exception {
        Object owner = null;
        Method found = null;

        for (Object object : server.objects) {
            for (Method method : object.getClass().getDeclaredMethods()) {
                if (method.getName().equals(name) && method.getParameterCount() == arguments.length
                        && Modifier.isPublic(method.getModifiers())) {
                    if (found != null) {
                        throw new IllegalStateException("Two public methods " + name + " with " + arguments.length + " arguments.");
                    }

                    owner = object;
                    found = method;
                }
            }
        }

        if (found == null) {
            throw new IllegalStateException("No public method " + name + " with " + arguments.length + " arguments.");
        }

        return invoke(owner, found, arguments);
    }

    // A call on one object: its one public method of that name and argument count.
    private static Object on(Object target, String name, Object... arguments) throws Exception {
        Method found = null;

        for (Method method : target.getClass().getDeclaredMethods()) {
            if (method.getName().equals(name) && method.getParameterCount() == arguments.length
                    && Modifier.isPublic(method.getModifiers())) {
                if (found != null) {
                    throw new IllegalStateException("Two public methods " + name + " with " + arguments.length + " arguments.");
                }

                found = method;
            }
        }

        if (found == null) {
            throw new IllegalStateException("No public method " + name + " with " + arguments.length + " arguments.");
        }

        return invoke(target, found, arguments);
    }

    private static Object invoke(Object target, Method method, Object[] arguments) throws Exception {
        try {
            return method.invoke(target, arguments);
        } catch (InvocationTargetException thrown) {
            throw rethrown(thrown);
        }
    }

    private static Exception rethrown(InvocationTargetException thrown) {
        Throwable cause = thrown.getCause();

        if (cause instanceof Error error) {
            throw error;
        }

        return cause instanceof Exception exception ? exception : thrown;
    }

    // What a call answered through its callback, and the clock just before the call and just after the answer.
    private static final class Answer {
        Object value;
        boolean given;
        long asked;
        long answered;
    }

    // A call whose last parameter is the callback; waits for the answer.
    private static Answer ask(Server server, String name, Object... arguments) throws Exception {
        CompletableFuture<Object> future = new CompletableFuture<>();
        Object[] all = Arrays.copyOf(arguments, arguments.length + 1);
        all[arguments.length] = (Consumer<Object>) future::complete;

        Answer answer = new Answer();
        answer.asked = System.currentTimeMillis();
        call(server, name, all);

        try {
            answer.value = future.get(ANSWER_SECONDS, TimeUnit.SECONDS);
            answer.given = true;
        } catch (TimeoutException late) {
            answer.given = false;
        }

        answer.answered = System.currentTimeMillis();
        return answer;
    }

    // Waits until everything queued so far is done: the queue is first in, first out, and a lookup for no uuid
    // touches neither the file nor the clock. Twice, because a job may queue a job (the console's elo).
    private static void settle(Server server) throws Exception {
        for (int round = 0; round < 2; round++) {
            if (!ask(server, "findPlayerInfoByUuid", "").given) {
                throw new IllegalStateException("The writer thread did not answer within " + ANSWER_SECONDS + " seconds.");
            }
        }
    }

    // A player as the plugin sees one: a uuid, a name, and the messages sent to them.
    private static final class Guest extends Player {
        final String id;
        final String label;
        final List<String> messages = Collections.synchronizedList(new ArrayList<>());

        Guest(String id, String label) {
            this.id = id;
            this.label = label;
        }

        @Override
        public String uuid() {
            return id;
        }

        @Override
        public String plainName() {
            return label;
        }

        @Override
        public void sendMessage(String text) {
            messages.add(text);
        }
    }

    // ---- time ----

    // What the script knows about time, so that no clock value has to be written: when each step ran, which
    // moments the prepared file brought along, and how much playtime every stored player can have by now.
    private static final class Clock {
        final List<String> stepNames = new ArrayList<>();
        final List<long[]> stepSpans = new ArrayList<>();
        final Set<Long> preparedMoments = new TreeSet<>();

        // uuid -> the lowest and the highest total_playtime_ms the file may hold.
        final Map<String, long[]> stored = new TreeMap<>();

        // Players who have had a session on the hub in this run. Everyone else's playtime is exact and written as it is.
        final Set<String> played = new TreeSet<>();

        // The uuids that had a row when the tables were last read.
        final Set<String> rows = new TreeSet<>();

        // Set by the second run only: when main returned in the first, and when the second began.
        long mainEnded;
        long dumpBegan;

        // A step lasts from the clock just before its first call to the clock just after its last answer.
        void beginStep(String name) {
            stepNames.add(name);
            stepSpans.add(new long[]{System.currentTimeMillis(), Long.MAX_VALUE});
        }

        long endStep() {
            long[] span = stepSpans.get(stepSpans.size() - 1);
            span[1] = System.currentTimeMillis();
            return span[1];
        }

        // A moment as the step it was read in; after the last step as "shutdown"; from the prepared file as the
        // number it is; anything else as "?" and the number.
        String moment(long value) {
            for (int index = 0; index < stepNames.size(); index++) {
                long[] span = stepSpans.get(index);

                if (value >= span[0] && value <= span[1]) {
                    return stepNames.get(index);
                }
            }

            if (mainEnded > 0L && value >= mainEnded && value <= dumpBegan) {
                return "shutdown";
            }

            return preparedMoments.contains(value) ? Long.toString(value) : "? " + value;
        }

        // A session ran from a moment inside `started` to a moment between `before` and `after`.
        void playedStretch(Server server, String uuid, long[] started, long before, long after) {
            long[] span = (server.matchServer ? server.closed : stored).computeIfAbsent(uuid, ignored -> new long[2]);
            span[0] += Math.max(0L, before - started[1]);
            span[1] += after - started[0];
        }

        // Playtime credited from a match server. Without a name only a player who has a row gets it.
        void credited(String uuid, long millis, boolean named) {
            if (!named && !rows.contains(uuid)) {
                return;
            }

            long[] span = stored.computeIfAbsent(uuid, ignored -> new long[2]);
            span[0] += millis;
            span[1] += millis;
        }

        // A stored playtime, or a record's: "ok" inside what the script allows, else the number. `live` is the
        // player's open session on the server that was asked between `asked` and `answered`, or null.
        String playtime(String uuid, long value, long[] live, long asked, long answered) {
            if (!played.contains(uuid) && live == null) {
                return Long.toString(value);
            }

            long[] span = stored.getOrDefault(uuid, new long[2]);
            return inside(value, span[0], span[1], live, asked, answered);
        }

        // One entry of sessionPlaytimeSnapshot(): what the server has closed off and what is running.
        String sessionTime(Server server, String uuid, long value, long asked, long answered) {
            long[] span = server.closed.getOrDefault(uuid, new long[2]);
            return inside(value, span[0], span[1], server.open.get(uuid), asked, answered);
        }

        private String inside(long value, long lowest, long highest, long[] live, long asked, long answered) {
            if (live != null) {
                lowest += Math.max(0L, asked - live[1]);
                highest += answered - live[0];
            }

            return value >= lowest && value <= highest ? "ok" : Long.toString(value);
        }

        // For the second run: everything above, and the sessions that were open on the hub when main returned.
        void save(Server hub) throws Exception {
            List<String> lines = new ArrayList<>();

            for (int index = 0; index < stepNames.size(); index++) {
                lines.add("step " + stepNames.get(index) + " " + stepSpans.get(index)[0] + " " + stepSpans.get(index)[1]);
            }

            for (long moment : preparedMoments) {
                lines.add("prepared " + moment);
            }

            for (Map.Entry<String, long[]> entry : stored.entrySet()) {
                lines.add("stored " + entry.getKey() + " " + entry.getValue()[0] + " " + entry.getValue()[1]);
            }

            for (String uuid : played) {
                lines.add("played " + uuid);
            }

            for (Map.Entry<String, long[]> entry : hub.open.entrySet()) {
                lines.add("open " + entry.getKey() + " " + entry.getValue()[0] + " " + entry.getValue()[1]);
            }

            lines.add("ended " + mainEnded);
            Files.write(CLOCK_FILE, lines, StandardCharsets.UTF_8);
        }

        // The shutdown hook closed every open session at a moment between main's return and `now`.
        void load(long now) throws Exception {
            Map<String, long[]> open = new TreeMap<>();
            dumpBegan = now;

            for (String line : Files.readAllLines(CLOCK_FILE, StandardCharsets.UTF_8)) {
                String[] parts = line.split(" ");

                switch (parts[0]) {
                    case "step" -> {
                        stepNames.add(parts[1]);
                        stepSpans.add(new long[]{Long.parseLong(parts[2]), Long.parseLong(parts[3])});
                    }
                    case "prepared" -> preparedMoments.add(Long.parseLong(parts[1]));
                    case "stored" -> stored.put(parts[1], new long[]{Long.parseLong(parts[2]), Long.parseLong(parts[3])});
                    case "played" -> played.add(parts[1]);
                    case "open" -> open.put(parts[1], new long[]{Long.parseLong(parts[2]), Long.parseLong(parts[3])});
                    case "ended" -> mainEnded = Long.parseLong(parts[1]);
                    default -> throw new IllegalStateException("Unknown line in " + CLOCK_FILE + ": " + line);
                }
            }

            for (Map.Entry<String, long[]> session : open.entrySet()) {
                long[] span = stored.computeIfAbsent(session.getKey(), ignored -> new long[2]);
                span[0] += Math.max(0L, mainEnded - session.getValue()[1]);
                span[1] += dumpBegan - session.getValue()[0];
            }
        }
    }
}
