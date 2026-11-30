// Checks Discord mute commands, permission gates, main-thread dispatch and safe moderation log payloads without networking.
package Extinction.discord;

import Extinction.Config;
import Extinction.bans.Bans;
import Extinction.bans.RemoteBan;
import Extinction.matches.MatchAdmins;

import arc.Core;
import arc.Settings;
import arc.mock.MockApplication;
import arc.util.serialization.Jval;
import mindustry.Vars;
import mindustry.core.NetServer;
import mindustry.gen.Groups;
import mindustry.net.Net;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.net.*;
import java.net.http.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.*;

public final class ModerationDiscordTest {
    static int checks;
    static void require(boolean ok, String message) { checks++; if (!ok) throw new AssertionError(message); }

    public static void main(String[] args) throws Exception {
        checkDefinitions();
        checkDispatch();
        checkLog();
        checkMatchAdminReports();
        checkBanTarget();
        System.out.println("Discord moderation checks passed: " + checks);
    }

    // The refusal comes before anything touches the server, so no server is needed here.
    static void checkBanTarget() {
        RemoteBan remote = new RemoteBan(null);
        for (String target : List.of("SomeName", "Mr.X", "name:with:colons", "AAAAAAAAAAAAAAAAAAAAAA", "AAAAAAAAAAA=")) {
            require(remote.ban(target, "Mod", "reason").startsWith("A valid player UUID"), "/ban refuses " + target);
        }
        for (String target : List.of("AAAAAAAAAAAAAAAAAAAAAA==", "1.2.3.4", "2001:db8::1")) {
            require(!remote.ban(target, "Mod", "reason").startsWith("A valid player UUID"), "/ban takes " + target);
        }
    }

    static void checkDefinitions() throws Exception {
        Method definitions = DiscordApi.class.getDeclaredMethod("definitions");
        definitions.setAccessible(true);
        Jval commands = Jval.read((String) definitions.invoke(null));
        Set<String> names = new HashSet<>();
        for (Jval command : commands.asArray()) {
            String name = command.getString("name");
            names.add(name);
            if (name.equals("approve")) {
                require(command.getString("default_member_permissions").equals("8"), "approve is hidden behind Administrator");
                require(!command.getBool("dm_permission", true), "approve is guild-only");
                Jval approveOptions = command.get("options");
                require(approveOptions.asArray().size == 1, "approve takes only the code");
                Jval code = approveOptions.asArray().first();
                require(code.getString("name").equals("code") && code.getInt("type", -1) == 3
                        && code.getBool("required", false), "approve requires a string code");
                require(code.getString("description").equals("The code from the match's chat or kick screen."),
                        "the code option says where the code is, and nothing of the word add");
                require(code.getString("description").length() <= 100, "Discord takes 100 characters for an option's description");
                continue;
            }
            require(command.getString("default_member_permissions").equals("4")
                    && command.get("options").asArray().first().getString("name").equals("target"),
                    name + " keeps its staff gate and its target option");
            if (!Set.of("mute", "unmute").contains(name)) continue;
            require(command.getString("default_member_permissions").equals("4"), name + " has staff visibility gate");
            require(!command.getBool("dm_permission", true), name + " is guild-only");
            Jval options = command.get("options");
            require(options.asArray().size == 1, name + " takes only the target");
            Jval target = options.asArray().first();
            require(target.getString("name").equals("target") && target.getInt("type", -1) == 3
                    && target.getBool("required", false), name + " requires a string target");
            require(target.getString("description").contains("UUID"), name + " asks for UUID rather than a name");
        }
        require(names.equals(Set.of("ban", "unban", "free", "mute", "unmute", "approve")), "old and new Discord commands coexist");
    }

    static void checkDispatch() throws Exception {
        boolean[] onMain = {false};
        int[] posts = {0};
        Core.app = new MockApplication() {
            @Override public void post(Runnable action) {
                posts[0]++;
                onMain[0] = true;
                try { action.run(); } finally { onMain[0] = false; }
            }
        };
        List<String> calls = new ArrayList<>();
        DiscordCommands discord = new DiscordCommands(
                (target, actor, reason) -> { throw new AssertionError("mute dispatched as ban"); },
                (target, actor) -> { throw new AssertionError("mute dispatched as unban"); },
                (target, actor) -> { throw new AssertionError("mute dispatched as free"); },
                (target, actor) -> {
                    require(onMain[0], "mute callback runs on game thread");
                    calls.add("mute:" + target + ":" + actor);
                    return "Muted **Target** @everyone.";
                },
                (target, actor) -> {
                    require(onMain[0], "unmute callback runs on game thread");
                    calls.add("unmute:" + target + ":" + actor);
                    return "Unmuted Target.";
                });
        DiscordApi api = (DiscordApi) field(discord, "api");
        FakeHttp http = new FakeHttp();
        set(api, "client", http);
        set(api, "applicationId", "application");
        Config.discordCommandGuild = "guild";
        Config.discordCommandRole = "staff";
        run(discord, interaction("mute", "guild", "staff", false));
        run(discord, interaction("unmute", "guild", "staff", false));
        require(calls.equals(List.of("mute:player-uuid:Mod **Name** (Discord)",
                "unmute:player-uuid:Mod **Name** (Discord)")), "distinct actions preserve UUID and moderator attribution");
        require(posts[0] == 2, "permitted actions post to main thread once");
        require(http.bodies.size() == 4, "each interaction acknowledges and answers");
        Jval ack = Jval.read(http.bodies.get(0));
        require(ack.getInt("type", -1) == 5 && ack.get("data").getInt("flags", -1) == 64, "deferred acknowledgement is ephemeral");
        Jval answer = Jval.read(http.bodies.get(1));
        require(answer.getString("content").contains("\\*\\*Target\\*\\*"), "player markup in answer is escaped");
        require(answer.get("allowed_mentions").get("parse").asArray().size == 0, "reply suppresses mentions");
        for (String command : List.of("mute", "unmute")) {
            run(discord, interaction(command, "other-guild", "staff", true));
            run(discord, interaction(command, "guild", "other-role", false));
        }
        require(calls.size() == 2 && posts[0] == 2, "wrong guild and missing role never dispatch either action");
        require(Jval.read(http.bodies.get(http.bodies.size() - 1)).getString("content")
                .equals("You may not use this command."), "permission failure explains refusal");
        run(discord, interaction("mute", "guild", "", true));
        require(calls.size() == 3, "Discord administrator can use commands with a role configured");
        Config.discordCommandRole = "";
        run(discord, interaction("unmute", "guild", "staff", false));
        require(calls.size() == 3, "unset role requires Administrator rather than opening access");
        run(discord, interaction("unmute", "guild", "", true));
        require(calls.size() == 4, "Administrator works when no role configured");

        // /approve: the role alone is not enough, Discord's Administrator permission is.
        Config.discordCommandRole = "staff";
        int postsBefore = posts[0];
        run(discord, approve("guild", "staff", false));
        require(posts[0] == postsBefore, "approve by the role alone posts nothing to the main thread");
        require(lastAnswer(http).equals("Only members with Discord's Administrator permission may use /approve."),
                "the role without Administrator reads why");
        run(discord, approve("other-guild", "", true));
        require(posts[0] == postsBefore && lastAnswer(http).equals("You may not use this command."),
                "approve from another Discord server is refused like every command");
        run(discord, approve("guild", "", true));
        require(posts[0] == postsBefore + 1, "an Administrator's approve runs on the main thread, once");
        require(lastAnswer(http).equals("No match server is waiting for that code. The player gets a new one by rejoining the match."),
                "an Administrator reaches MatchAdmins.approve, which finds no match server here");
        require(calls.size() == 4, "approve runs none of the five other actions");

        // The same command with a match server waiting for that very code: the answer is no longer "no such
        // code", so the option named code did reach MatchAdmins.approve. The account is no hub admin here.
        Path folder = Path.of("duel-workers", "duel-6568");
        Files.createDirectories(folder);
        Files.writeString(folder.resolve("status.properties"), "state=running\n");
        Files.writeString(folder.resolve("admin-requests.properties"),
                "ABCDEF.uuid=AAAAAAAAAAAAAAAAAAAAAA\\=\\=\nABCDEF.fingerprint=n4bQgYhMfWWaL+qgxVrQFaO/TxsrC4Is0V1sFbDwCgg\nABCDEF.name=Boss\n");
        Core.settings = new Settings();
        Vars.net = new Net(null);
        Groups.init();
        Vars.netServer = new NetServer();
        try {
            run(discord, approve("guild", "", true));
            require(posts[0] == postsBefore + 2, "the second approve runs on the main thread too");
            require(!lastAnswer(http).equals("No match server is waiting for that code. The player gets a new one by rejoining the match."),
                    "with a match server waiting for the code, /approve does not answer that nobody waits");
            require(lastAnswer(http).equals("That account is not an admin on the hub, so it gets no admin rights on a match server."),
                    "it found the code and its account, which is no admin on this hub");
            run(discord, approve("guild", "staff", false));
            require(posts[0] == postsBefore + 2 && lastAnswer(http).equals("Only members with Discord's Administrator permission may use /approve."),
                    "a waiting code changes nothing for the role alone");
        } finally {
            // The ban checks below need a hub that is not up yet.
            Vars.netServer = null;
        }
        require(!Files.exists(Path.of("config", "evict-match-admins.properties")), "and nothing was stored");
    }

    static String lastAnswer(FakeHttp http) {
        return Jval.read(http.bodies.get(http.bodies.size() - 1)).getString("content");
    }

    static Jval interaction(String command, String guild, String role, boolean administrator) {
        return Jval.read("{\"id\":\"interaction\",\"token\":\"interaction-token\",\"guild_id\":\"" + guild
                + "\",\"type\":2,\"data\":{\"name\":\"" + command
                + "\",\"options\":[{\"name\":\"target\",\"value\":\" player-uuid \"}]},"
                + "\"member\":{\"roles\":[\"" + role + "\"],\"permissions\":\"" + (administrator ? "8" : "0")
                + "\",\"user\":{\"global_name\":\"Mod **Name**\",\"username\":\"mod\"}}}");
    }

    static Jval approve(String guild, String role, boolean administrator) {
        return Jval.read("{\"id\":\"interaction\",\"token\":\"interaction-token\",\"guild_id\":\"" + guild
                + "\",\"type\":2,\"data\":{\"name\":\"approve\",\"options\":[{\"name\":\"code\",\"value\":\" abcdef \"}]},"
                + "\"member\":{\"roles\":[\"" + role + "\"],\"permissions\":\"" + (administrator ? "8" : "0")
                + "\",\"user\":{\"global_name\":\"Mod **Name**\",\"username\":\"mod\"}}}");
    }

    static void run(DiscordCommands discord, Jval payload) throws Exception {
        Class<?> interaction = Class.forName("Extinction.discord.DiscordCommands$Interaction");
        Method parse = interaction.getDeclaredMethod("parse", Jval.class);
        parse.setAccessible(true);
        Method run = DiscordCommands.class.getDeclaredMethod("run", interaction);
        run.setAccessible(true);
        run.invoke(discord, parse.invoke(null, payload));
    }

    @SuppressWarnings("unchecked")
    static void checkLog() throws Exception {
        BanLog log = new BanLog();
        Deque<String> pending = (Deque<String>) field(log, "pending");
        log.logModeration("warned", "Target", "uuid", "Mod", "hub", "reason");
        require(pending.isEmpty(), "unconfigured log is harmless");
        Config.discordBanLogWebhookUrl = "https://discord.com/api/webhooks/test/test";
        log.start();
        log.logModeration("warned", "[red]**Target**\n@everyone", "uuid+/=", "Mod **Name** (Discord)",
                "port-6568", "[orange]Stop **that**\n@everyone");
        log.logModeration("muted", "Target", "uuid+/=", Bans.Origin.CONSOLE, "hub", "");
        log.logModeration("unmuted", "Target", "uuid+/=", "Mod", "hub", null);
        require(pending.size() == 3, "warn, mute and unmute queue separate log messages");
        Jval warning = Jval.read(pending.poll());
        String content = warning.getString("content");
        require(content.startsWith("Mod \\*\\*Name\\*\\* (Discord) warned [red]\\*\\*Target\\*\\* @everyone"),
                "moderator and target markup escaped while target colours retained");
        require(content.contains("with the **reason:** Stop \\*\\*that\\*\\* @everyone"), "reason colour stripped, markup escaped, newline flattened");
        require(content.contains("\n**Server:** port-6568\n**uuid:** `uuid+/=`"), "origin and UUID retained");
        require(content.split("\n").length == 3, "user-controlled newlines cannot inject log lines");
        require(warning.get("allowed_mentions").get("parse").asArray().size == 0, "log suppresses all mentions");
        String mute = Jval.read(pending.poll()).getString("content");
        String unmute = Jval.read(pending.poll()).getString("content");
        require(mute.startsWith("Console muted Target") && !mute.contains("reason:"), "console mute omits absent reason");
        require(unmute.startsWith("Mod unmuted Target") && !unmute.contains("reason:"), "unmute omits null reason");

        // The six entries about admins on match servers, word for word.
        String uuid = "AAAAAAAAAAAAAAAAAAAAAA==";
        require(BanLog.matchAdminMessage(report(MatchAdmins.Kind.REFUSED, 6568, uuid, "[red]Boss", "203.0.113.77", "", 0)).equals(
                "Admin check: [red]Boss was refused - this admin account is approved for another game installation"
                        + "\n**Server:** port-6568\n**uuid:** `" + uuid + "`\n**ip:** `203.0.113.77`"), "a refusal names the account, the port and the address");
        require(BanLog.matchAdminMessage(report(MatchAdmins.Kind.UNAPPROVED, 6569, uuid, "Boss", "203.0.113.77", "", 0)).equals(
                "Admin check: Boss is a hub admin and plays without admin rights until /approve"
                        + "\n**Server:** port-6569\n**uuid:** `" + uuid + "`"), "an unapproved hub admin is written up without an address");
        require(BanLog.matchAdminMessage(report(MatchAdmins.Kind.APPROVED, 6568, uuid, "Boss", "", "Mod **Name** (Discord)", 1)).equals(
                "Mod \\*\\*Name\\*\\* (Discord) approved Boss as an admin on a match server"
                        + "\n**Server:** port-6568\n**uuid:** `" + uuid + "`"), "a first approval names who approved whom");
        require(BanLog.matchAdminMessage(report(MatchAdmins.Kind.APPROVED, 6568, uuid, "Boss", "", Bans.Origin.CONSOLE, 3)).equals(
                "Console approved another game installation of Boss (3 now)"
                        + "\n**Server:** port-6568\n**uuid:** `" + uuid + "`"), "another installation says how many there are now");
        require(BanLog.matchAdminMessage(report(MatchAdmins.Kind.REMOVED, 0, uuid, "Boss", "", "", 0)).equals(
                "Admin check: Boss lost the approvals on match servers - no longer an admin on the hub"
                        + "\n**uuid:** `" + uuid + "`"), "a demotion names no port and no actor");
        require(BanLog.matchAdminMessage(report(MatchAdmins.Kind.REMOVED, 0, uuid, "Boss", "", Bans.Origin.CONSOLE, 0)).equals(
                "Console removed the approvals of Boss on match servers"
                        + "\n**uuid:** `" + uuid + "`"), "the console's forget names the console");
        String hostile = BanLog.matchAdminMessage(report(MatchAdmins.Kind.REFUSED, 6568, uuid, "**Boss**\n@everyone [x](http://y)", "203.0.113.77", "", 0));
        require(hostile.startsWith("Admin check: \\*\\*Boss\\*\\* @everyone [x]\\(http://y) was refused") && hostile.split("\n").length == 4,
                "a name a player chose cannot add a line, a link or bold text");

        // Through the queue like every entry, and only while a webhook is set.
        log.logMatchAdmin(report(MatchAdmins.Kind.UNAPPROVED, 6568, uuid, "Boss", "", "", 0));
        log.logMatchAdmin(null);
        require(pending.size() == 1, "an entry is queued, nothing for nothing");
        Jval queued = Jval.read(pending.poll());
        require(queued.getString("content").startsWith("Admin check: Boss is a hub admin")
                && queued.get("allowed_mentions").get("parse").asArray().size == 0, "queued like the others, mentions off");
        BanLog off = new BanLog();
        off.logMatchAdmin(report(MatchAdmins.Kind.UNAPPROVED, 6568, uuid, "Boss", "", "", 0));
        require(((Deque<String>) field(off, "pending")).isEmpty(), "without a webhook nothing is queued");
    }

    static MatchAdmins.Report report(MatchAdmins.Kind kind, int port, String uuid, String name, String address, String actor, int count) {
        return new MatchAdmins.Report(kind, port, uuid, name, address, actor, count);
    }

    // BanLog.update() fetches the reports about admins on match servers: queued with a webhook, thrown away
    // without one, left where they are while the webhook is broken - so the once-only note is not used up.
    static void checkMatchAdminReports() throws Exception {
        String uuid = "AAAAAAAAAAAAAAAAAAAAAA==";
        String url = "https://discord.com/api/webhooks/test/test";
        Path list = Path.of("config", "evict-match-admins.properties");
        Core.settings = new Settings();
        Vars.net = new Net(null);
        Groups.init();
        Vars.netServer = new NetServer();
        try {
            Vars.netServer.admins.adminPlayer(uuid, "hub-usid");

            // A webhook is set: the entry is queued and the file is gone.
            Config.discordBanLogWebhookUrl = url;
            BanLog on = new BanLog();
            on.start();
            writeReport(1, "approved", uuid);
            look(on);
            require(waitingReports() == 0 && pending(on).size() == 1, "with a webhook a waiting report becomes a queued entry");
            require(Jval.read(pending(on).peek()).getString("content").startsWith("Mod approved Boss as an admin on a match server"),
                    "it is the entry for that report");
            require(!Files.exists(list), "an approval notes nothing");

            // No webhook: the file is gone, nothing is queued, nothing is noted.
            Config.discordBanLogWebhookUrl = "";
            BanLog off = new BanLog();
            off.start();
            writeReport(2, "unapproved", uuid);
            look(off);
            require(waitingReports() == 0 && pending(off).isEmpty(), "without a webhook the report is thrown away unread");
            require(!Files.exists(list), "and no noted key is written");

            // A broken webhook: the report waits, nothing is queued, nothing is noted.
            Config.discordBanLogWebhookUrl = url;
            BanLog log = new BanLog();
            log.start();
            DiscordWebhook webhook = (DiscordWebhook) field(log, "webhook");
            set(webhook, "broken", true);
            writeReport(3, "unapproved", uuid);
            look(log);
            look(log);
            require(waitingReports() == 1 && pending(log).isEmpty(), "a broken webhook leaves the report where it is");
            require(!Files.exists(list), "and the once-only note is not used up");

            // 'banlog <url>' mends it without a restart: now the entry is queued, and noted once.
            webhook.configure(url, "");
            look(log);
            require(waitingReports() == 0 && pending(log).size() == 1, "once the webhook is set anew the report is told");
            require(Jval.read(pending(log).peek()).getString("content").startsWith("Admin check: Boss is a hub admin and plays without admin rights"),
                    "as the entry it would have been");
            Properties noted = new Properties();
            try (Reader reader = Files.newBufferedReader(list)) {
                noted.load(reader);
            }
            require(noted.size() == 1 && noted.containsKey("noted.6568." + uuid), "and the hub notes that it was told");
            writeReport(4, "unapproved", uuid);
            look(log);
            require(waitingReports() == 0 && pending(log).size() == 1, "a second report about that account and port is not told again");
        } finally {
            // The ban checks below need a hub that is not up yet.
            Vars.netServer = null;
        }
    }

    // One look of the ban log at the reports. The send that follows a queued entry is held off, so nothing
    // goes to the network.
    static void look(BanLog log) throws Exception {
        set(log, "lastMatchAdminReportsMillis", 0L);
        set(log, "lastSendMillis", System.currentTimeMillis() + 3_600_000L);
        log.update();
    }

    @SuppressWarnings("unchecked")
    static Deque<String> pending(BanLog log) throws Exception {
        return (Deque<String>) field(log, "pending");
    }

    static long waitingReports() throws Exception {
        Path folder = Path.of("config", "evict-match-admin-reports");
        if (!Files.isDirectory(folder)) return 0;
        try (var files = Files.list(folder)) {
            return files.filter(file -> file.getFileName().toString().endsWith(".report")).count();
        }
    }

    static void writeReport(int serial, String kind, String uuid) throws Exception {
        Properties values = new Properties();
        values.setProperty("kind", kind);
        values.setProperty("port", "6568");
        values.setProperty("uuid", uuid);
        values.setProperty("name", "Boss");
        values.setProperty("address", "");
        values.setProperty("actor", kind.equals("approved") ? "Mod" : "");
        values.setProperty("count", kind.equals("approved") ? "1" : "0");
        Path folder = Path.of("config", "evict-match-admin-reports");
        Files.createDirectories(folder);
        try (Writer writer = Files.newBufferedWriter(folder.resolve(String.format("%019d-%08d-test.report", 1000L, serial)))) {
            values.store(writer, "test");
        }
    }

    static Object field(Object owner, String name) throws Exception {
        Field field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(owner);
    }

    static void set(Object owner, String name, Object value) throws Exception {
        Field field = owner.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(owner, value);
    }

    static final class FakeHttp extends HttpClient {
        final List<String> bodies = new ArrayList<>();
        @Override public Optional<CookieHandler> cookieHandler() { return Optional.empty(); }
        @Override public Optional<Duration> connectTimeout() { return Optional.empty(); }
        @Override public Redirect followRedirects() { return Redirect.NEVER; }
        @Override public Optional<ProxySelector> proxy() { return Optional.empty(); }
        @Override public SSLContext sslContext() { return null; }
        @Override public SSLParameters sslParameters() { return new SSLParameters(); }
        @Override public Optional<Authenticator> authenticator() { return Optional.empty(); }
        @Override public Version version() { return Version.HTTP_1_1; }
        @Override public Optional<Executor> executor() { return Optional.empty(); }
        @Override public <T> CompletableFuture<HttpResponse<T>> sendAsync(HttpRequest request, HttpResponse.BodyHandler<T> handler) {
            throw new AssertionError("No asynchronous Discord requests expected");
        }
        @Override public <T> CompletableFuture<HttpResponse<T>> sendAsync(HttpRequest request, HttpResponse.BodyHandler<T> handler,
                HttpResponse.PushPromiseHandler<T> push) { return sendAsync(request, handler); }
        @Override @SuppressWarnings("unchecked")
        public <T> HttpResponse<T> send(HttpRequest request, HttpResponse.BodyHandler<T> handler) {
            StringBuilder body = new StringBuilder();
            request.bodyPublisher().orElseThrow().subscribe(new Flow.Subscriber<ByteBuffer>() {
                @Override public void onSubscribe(Flow.Subscription subscription) { subscription.request(Long.MAX_VALUE); }
                @Override public void onNext(ByteBuffer bytes) { body.append(StandardCharsets.UTF_8.decode(bytes)); }
                @Override public void onError(Throwable error) { throw new AssertionError(error); }
                @Override public void onComplete() { }
            });
            bodies.add(body.toString());
            return new HttpResponse<>() {
                @Override public int statusCode() { return 200; }
                @Override public HttpRequest request() { return request; }
                @Override public Optional<HttpResponse<T>> previousResponse() { return Optional.empty(); }
                @Override public HttpHeaders headers() { return HttpHeaders.of(Map.of(), (a, b) -> true); }
                @Override public T body() { return (T) "{}"; }
                @Override public Optional<SSLSession> sslSession() { return Optional.empty(); }
                @Override public URI uri() { return request.uri(); }
                @Override public Version version() { return Version.HTTP_1_1; }
            };
        }
    }
}
