// Checks admins on a match server: nobody without an approval, per port and game installation, an approved account protected at the door, gone with a demotion on the hub.
package Extinction.matches;

import Extinction.bans.Bans;

import arc.Core;
import arc.Events;
import arc.Settings;
import arc.util.Log;
import mindustry.Vars;
import mindustry.core.NetServer;
import mindustry.game.EventType.ConnectPacketEvent;
import mindustry.gen.Groups;
import mindustry.gen.KickCallPacket;
import mindustry.gen.Player;
import mindustry.net.Administration;
import mindustry.net.Net;
import mindustry.net.NetConnection;
import mindustry.net.Packets.ConnectPacket;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MatchAdminsTest {
    static final String ADMIN = "AAAAAAAAAAAAAAAAAAAAAA==";
    static final String ODD = "ab+/cd+/ef+/gh+/ij+/kg==";
    static final String STRANGER = "AQEBAQEBAQEBAQEBAQEBAQ==";

    // An account the hub has never seen: no record of it at all.
    static final String UNSEEN = "AgICAgICAgICAgICAgICAg==";

    // The way the game makes them: 8 random bytes in Base64. The cores are what must never show up anywhere.
    static final String USID = "k3J9xQ0aZb4=";
    static final String USID_CORE = "k3J9xQ0aZb4";
    static final String OTHER_USID = "Zz81LmQ2pXw=";
    static final String OTHER_USID_CORE = "Zz81LmQ2pXw";
    static final String THIRD_USID = "Pp4RtY8uWq1=";
    static final String THIRD_USID_CORE = "Pp4RtY8uWq1";
    static final String FOURTH_USID = "Hh6GfD5sAa2=";
    static final String FOURTH_USID_CORE = "Hh6GfD5sAa2";
    static final String ADDRESS = "203.0.113.77";
    static final String OTHER_ADDRESS = "198.51.100.9";

    // What every address of a test begins with; the check for leaks looks for these.
    static final List<String> ADDRESS_STARTS = List.of("203.0.113.", "198.51.100.");

    static final int PORT = 6568;
    static final Path HUB_CONFIG = Path.of("config");
    static final Path LIST = HUB_CONFIG.resolve("evict-match-admins.properties");
    static final Path REPORTS = HUB_CONFIG.resolve("evict-match-admin-reports");

    static final String NO_SUCH_CODE =
            "No match server is waiting for that code. The player gets a new one by rejoining the match.";
    static final String NOT_A_HUB_ADMIN =
            "That account is not an admin on the hub, so it gets no admin rights on a match server.";
    static final String COULD_NOT_SAVE = "Could not save the approval. Nothing changed.";
    static final String GRANTED = "[green]You are an admin on this match server now.[]";
    static final String TAKEN = "[scarlet]You are no longer an admin on this match server.[]";

    static final Pattern CODE_LINE = Pattern.compile(
            "\\[accent]You are a normal player on this match server\\. For admin rights here: "
                    + "\\[white]/approve ([ABCDEFGHJKMNPQRSTUVWXYZ23456789]{6})\\[accent] in Discord\\.\\[]");

    // The three kick screens, word for word.
    static final String REFUSED_HEAD = "This admin account is approved on this match server for another game installation,"
            + " so this one cannot join with it.\n\nIs this your own second device, or a fresh install?";
    static final Pattern REFUSED_SCREEN = Pattern.compile(Pattern.quote(REFUSED_HEAD
            + " Then give a Discord Administrator this code:\n") + "([ABCDEFGHJKMNPQRSTUVWXYZ23456789]{6})");
    static final String REFUSED_WITHOUT_CODE = REFUSED_HEAD + " Join again in a moment to get a code.";
    static final String OTHER_REMOVED =
            "Another game installation was connected with your account and has been removed. Join again now.";

    // The game's own console line for every kick; it repeats the kick text, and so the address and the code.
    static final String GAME_KICK_LINE = "Kicking connection ";

    // The match server's console lines for a refusal that is reported, and for the limit of those reports.
    static final String REFUSED_LINE_END = ": the account is approved here for another game installation.";
    static final String REPORT_LIMIT_LINE = "Match admins: 10 refusals reported within 10 minutes, the limit - further ones"
            + " are refused without a report or a console line.";

    static final List<String> console = new ArrayList<>();
    static final List<String> codes = new ArrayList<>();
    static final List<TestPlayer> players = new ArrayList<>();
    static final List<NetConnection> connections = new ArrayList<>();
    static final List<TestCon> everyConnection = new ArrayList<>();
    static int checks;

    static void require(boolean condition, String message) {
        checks++;
        if (!condition) throw new AssertionError(message);
    }

    public static void main(String[] args) throws Exception {
        Core.settings = new Settings();
        Vars.net = new Net(null) {
            @Override public boolean server() { return true; }
            @Override public void send(Object packet, boolean reliable) { }
            @Override public Iterable<NetConnection> getConnections() { return connections; }
        };
        Groups.init();
        Vars.netServer = new NetServer();
        Log.logger = (level, text) -> console.add(text);

        hintAloneIsNoAdmin();
        strangerGetsNothing();
        approveGrantsLive();
        setOnce();
        otherInstallationIsRefusedAtTheDoor();
        approvedInstallationPassesTheDoor();
        doorStaysOpenWithoutApproval();
        addNeedsTheWord();
        addOnlyAfterTheWarning();
        approvedArrivesWhileOtherIsOn();
        tickRefusesConnectedOtherInstallation();
        refusedCodesAreBounded();
        refusalReportsAreBounded();
        damagedValueIsNoApproval();
        unapprovedNoteOnce();
        drainReports();
        forgetDropsEverything();
        otherPortIsNormal();
        demotionRevokes();
        openCodesListing();
        approveRefusals();
        unreadableListIsNoAdmin();
        listEntryWithoutHintIsNoAdmin();
        leaverLosesCode();
        gameStoreCannotGrant();
        fingerprintHidesUsid();
        loadAloneStartsNothing();
        brokenPartsEndWithoutAdmin();
        doorListensOnAMatchServerOnly();
        System.out.println("Match admin checks passed: " + checks);
    }

    static void hintAloneIsNoAdmin() throws Exception {
        reset();
        hubAdmin(ADMIN, "[red]Boss");
        Server server = new Server(PORT, ADMIN);
        TestPlayer player = new TestPlayer(ADMIN, USID, "[red]Boss");
        server.admins.handleJoin(player);

        require(!player.admin, "a UUID the hub lists is not an admin by that alone");
        require(player.messages.size() == 1, "the hub admin reads one private line");
        String code = server.codeOf(player);
        Properties requests = server.requests();
        require(requests.size() == 3 && ADMIN.equals(requests.getProperty(code + ".uuid"))
                && "Boss".equals(requests.getProperty(code + ".name")), "the request is written for the hub to find");
        require(print(PORT, ADMIN, USID).equals(requests.getProperty(code + ".fingerprint")),
                "the request carries the fingerprint of this installation on this port");
        require(!Files.readString(server.requestsFile).contains(USID_CORE) && !player.messages.get(0).contains(USID_CORE),
                "neither the line nor the request holds the USID");

        server.admins.tick();
        server.admins.tick();
        require(!player.admin && player.messages.size() == 1, "waiting changes nothing");
        require(server.requests().equals(requests), "the code stays open while its player is connected");
        require(!Files.exists(LIST), "a match server never writes the hub's list");
        nothingLeaked(server);
    }

    static void strangerGetsNothing() throws Exception {
        reset();
        hubAdmin(ADMIN, "Boss");
        Server server = new Server(PORT, ADMIN);
        TestPlayer stranger = new TestPlayer(STRANGER, OTHER_USID, "Stranger");
        server.admins.handleJoin(stranger);
        server.admins.tick();

        require(!stranger.admin, "a stranger is no admin");
        require(stranger.messages.isEmpty(), "a stranger reads no line");
        require(server.requests().isEmpty(), "a stranger gets no code");
        require(MatchAdmins.approve("ABCDEF", "Mod (Discord)").equals(NO_SUCH_CODE), "there is nothing to approve");
    }

    static void approveGrantsLive() throws Exception {
        reset();
        hubAdmin(ADMIN, "[red]Boss");
        Server server = new Server(PORT, ADMIN);
        server.label("[red]Boss[] [white]vs[] [#00ff00]Other[] [lightgray](FFA)[]");
        TestPlayer player = server.join(ADMIN, USID, "[red]Boss");
        String code = server.codeOf(player);

        String reply = MatchAdmins.approve("  " + code.toLowerCase() + " ", "Mod (Discord)");
        require(reply.equals("Approved: Boss (" + ADMIN + ") is an admin on match server 6568 now (Boss vs Other (FFA))."),
                "the reply names the account, port and match: " + reply);
        Properties list = list();
        require(list.size() == 1 && print(PORT, ADMIN, USID).equals(list.getProperty("approved.6568." + ADMIN)),
                "the hub stores port, account and fingerprint, and nothing else");
        require(!player.admin, "the hub does not reach into the match server");

        server.admins.tick();
        require(player.admin, "the next look at the list gives the flag, without a rejoin");
        require(player.messages.size() == 2 && player.messages.get(1).equals(GRANTED), "the admin is told");
        require(server.requests().isEmpty(), "the used code is gone");
        require(MatchAdmins.approve(code, "Mod (Discord)").equals(NO_SUCH_CODE), "a used code cannot be used again");

        server.admins.tick();
        require(player.admin && player.messages.size() == 2, "nothing is said twice");
        require(!Files.readString(LIST).contains(USID_CORE), "the hub's list holds no USID");
        require(console.stream().anyMatch(line -> line.endsWith(
                "Mod (Discord) approved Boss (" + ADMIN + ") as an admin on match server 6568.")), "the hub's console names who approved whom");
        nothingLeaked(server);
    }

    static void setOnce() throws Exception {
        reset();
        hubAdmin(ADMIN, "Boss");
        Server first = new Server(PORT, ADMIN);
        TestPlayer player = first.join(ADMIN, USID, "Boss");
        MatchAdmins.approve(first.codeOf(player), "Mod (Discord)");
        first.admins.tick();
        require(player.admin, "approved in the first match");
        player.remove();
        first.admins.tick();

        // The next match on that port: a new process in the same folder.
        Server next = new Server(PORT, ADMIN);
        TestPlayer again = new TestPlayer(ADMIN, USID, "Boss");
        next.admins.handleJoin(again);
        require(again.admin, "the same installation on the same port is an admin at once");
        require(again.messages.isEmpty() && next.requests().isEmpty(), "and is offered no code");
        next.admins.tick();
        require(again.admin && again.messages.isEmpty(), "and stays one");
    }

    static void otherInstallationIsRefusedAtTheDoor() throws Exception {
        reset();
        hubAdmin(ADMIN, "Boss");
        Server server = new Server(PORT, ADMIN);
        server.approveFirst(ADMIN, USID, "Boss");

        TestCon other = server.door(ADMIN, OTHER_USID, "[red]Boss", ADDRESS);
        require(other.kicked && other.kicks.size() == 1, "the same account from another installation is kicked at the door");
        String code = refusedCode(other);
        require(Groups.player.isEmpty() && other.player == null, "before it is a player");
        Properties requests = server.requests();
        require(requests.size() == 3 && ADMIN.equals(requests.getProperty(code + ".uuid"))
                && print(PORT, ADMIN, OTHER_USID).equals(requests.getProperty(code + ".fingerprint"))
                && "Boss".equals(requests.getProperty(code + ".name")), "the code on the kick screen is written for the hub to find");
        require(kickTime(ADMIN, ADDRESS) == 0L, "the kick puts no kick time on the account or the address");
        Properties report = only(reportsOf("refused"));
        require("6568".equals(report.getProperty("port")) && ADMIN.equals(report.getProperty("uuid"))
                && "Boss".equals(report.getProperty("name")) && ADDRESS.equals(report.getProperty("address")),
                "the hub is told who was refused, where and from which address");
        String consoleLine = "Refused Boss (" + ADMIN + ") from " + ADDRESS + ": the account is approved here for another game installation.";
        require(count(consoleLine) == 1, "the match server's console says so");
        require(server.polls.size() == 1, "the look every 2 seconds runs, so the code can die");

        // The same installation from the same address again: the same code, and nobody is told twice.
        TestCon again = server.door(ADMIN, OTHER_USID, "Boss", ADDRESS);
        require(refusedCode(again).equals(code), "a second attempt reads the same code");
        require(reportsOf("refused").size() == 1 && count(consoleLine) == 1 && server.requests().equals(requests),
                "and writes no second report or console line");

        // Another installation from that address takes the entry over; still one report for account and address.
        TestCon third = server.door(ADMIN, THIRD_USID, "Boss", ADDRESS);
        String next = refusedCode(third);
        requests = server.requests();
        require(!next.equals(code) && requests.size() == 3 && !requests.containsKey(code + ".uuid")
                && print(PORT, ADMIN, THIRD_USID).equals(requests.getProperty(next + ".fingerprint")),
                "another installation from that address gets its own code, the old one is gone");
        require(reportsOf("refused").size() == 1, "without a second report");
        require(approve(code).equals(NO_SUCH_CODE), "the replaced code selects nothing");

        // Another address: its own code and its own report.
        TestCon elsewhere = server.door(ADMIN, OTHER_USID, "Boss", OTHER_ADDRESS);
        require(!refusedCode(elsewhere).equals(next) && server.requests().size() == 6 && reportsOf("refused").size() == 2,
                "an attempt from another address is told by itself");

        // A connection without a USID: refused as well, with no code that could be approved.
        TestCon blank = server.door(ADMIN, "", "Boss", "198.51.100.200");
        require(blank.kicked && blank.kicks.equals(List.of(REFUSED_WITHOUT_CODE)), "a connection without a USID is refused without a code");

        // The name in a connect packet is whatever the client sent: it is cut and cleaned before it is written.
        TestCon loud = server.door(ADMIN, OTHER_USID, "[red]Bo\nss\r\n[I] forged line " + "x".repeat(500), "198.51.100.201");
        String written = server.requests().getProperty(refusedCode(loud) + ".name");
        require(written.length() == 40 && written.startsWith("Bo ss") && !written.contains("\n") && !written.contains("[red]"),
                "a name from a connect packet is one line, without colours, cut to the game's length: " + written);
        require(console.stream().noneMatch(line -> line.contains("\n[I] forged line") || line.contains("x".repeat(41))),
                "so it cannot forge a console line or flood one");

        // Nothing of this touches the list or the admin.
        require(list().size() == 1 && print(PORT, ADMIN, USID).equals(list().getProperty("approved.6568." + ADMIN)),
                "a refusal changes nothing in the hub's list");
        TestPlayer real = server.join(ADMIN, USID, "Boss");
        require(real.admin && !real.con.kicked && real.messages.isEmpty(), "the approved installation joins as an admin, as before");
        for (TestCon con : List.of(other, again, third, elsewhere, blank, loud)) {
            require(con.kicks.size() == 1 && kickTime(ADMIN, con.address) == 0L, "one kick each, none with kick time");
        }
        nothingLeaked(server);

        // The requests file cannot be written: refused all the same, without a code nobody could find.
        reset();
        hubAdmin(ADMIN, "Boss");
        Server blocked = new Server(PORT, ADMIN);
        blocked.approveFirst(ADMIN, USID, "Boss");
        Files.delete(blocked.requestsFile);
        Files.createDirectory(blocked.requestsFile);
        Files.writeString(blocked.requestsFile.resolve("in-the-way"), "a folder that is not empty cannot be replaced");
        TestCon unlucky = blocked.door(ADMIN, OTHER_USID, "Boss", ADDRESS);
        require(unlucky.kicked && unlucky.kicks.equals(List.of(REFUSED_WITHOUT_CODE)), "a code that could not be written is not shown");
        require(reportsOf("refused").size() == 1, "the hub is told of the refusal all the same");
        TestCon retry = blocked.door(ADMIN, OTHER_USID, "Boss", ADDRESS);
        require(retry.kicks.equals(List.of(REFUSED_WITHOUT_CODE)) && reportsOf("refused").size() == 1, "and once only");

        // The requests file is written when a code came or went. Here it is put out of reach after the first
        // attempt: an attempt that changes nothing does not try to write it, one that brings a code does.
        reset();
        hubAdmin(ADMIN, "Boss");
        Server quiet = new Server(PORT, ADMIN);
        quiet.approveFirst(ADMIN, USID, "Boss");
        String kept = refusedCode(quiet.door(ADMIN, OTHER_USID, "Boss", ADDRESS));
        Files.delete(quiet.requestsFile);
        Files.createDirectory(quiet.requestsFile);
        Files.writeString(quiet.requestsFile.resolve("in-the-way"), "a folder that is not empty cannot be replaced");
        require(refusedCode(quiet.door(ADMIN, OTHER_USID, "Boss", ADDRESS)).equals(kept) && count("Could not write ", false) == 0,
                "another attempt with the same code writes nothing");
        TestCon news = quiet.door(ADMIN, OTHER_USID, "Boss", OTHER_ADDRESS);
        require(news.kicks.equals(List.of(REFUSED_WITHOUT_CODE)) && count("Could not write ", false) == 1,
                "an attempt that brings a new code does write");
    }

    static void approvedInstallationPassesTheDoor() throws Exception {
        reset();
        hubAdmin(ADMIN, "Boss");
        Server server = new Server(PORT, ADMIN);
        server.approveFirst(ADMIN, USID, "Boss");
        int reports = reportFiles().size();

        TestCon real = server.door(ADMIN, USID, "Boss", ADDRESS);
        require(!real.kicked && real.kicks.isEmpty(), "an approved installation passes the door");
        require(server.requests().isEmpty() && reportFiles().size() == reports, "without a code or a report");
        connections.remove(real);
        TestPlayer admin = server.join(ADMIN, USID, "Boss");
        require(admin.admin && admin.messages.isEmpty(), "and is an admin from the first moment");

        // The same installation a second time while it is on: the game answers that, the door does not.
        TestCon twin = server.door(ADMIN, USID, "Boss", OTHER_ADDRESS);
        require(!twin.kicked && !admin.con.kicked, "a second connection of an approved installation is left to the game");

        // Two approved installations: neither removes the other.
        TestCon second = server.door(ADMIN, OTHER_USID, "Boss", OTHER_ADDRESS);
        require(approveAnother(refusedCode(second)).startsWith("Added: "), "a second installation is added");
        TestCon secondAgain = server.door(ADMIN, OTHER_USID, "Boss", OTHER_ADDRESS);
        require(!secondAgain.kicked && !admin.con.kicked && admin.link.kicks.isEmpty(),
                "an approved installation arriving while another approved one is on removes nobody");
        server.admins.tick();
        require(admin.admin && !admin.con.kicked, "and the one that is on stays an admin");
    }

    static void doorStaysOpenWithoutApproval() throws Exception {
        reset();
        hubAdmin(ADMIN, "Boss");
        hubAdmin(ODD, "Odd");
        Server server = new Server(PORT, ADMIN, ODD);

        // No approval for the account on this port: step 1's rule, a normal player with a code.
        require(!server.door(ADMIN, USID, "Boss", ADDRESS).kicked, "without an approval the door is open");
        require(!server.door(STRANGER, OTHER_USID, "Stranger", ADDRESS).kicked, "and for a stranger");

        // An approval on another port, and one for another account, are none here.
        Properties list = new Properties();
        list.setProperty("approved.6569." + ADMIN, print(PORT + 1, ADMIN, USID));
        list.setProperty("approved.6568." + ODD, print(PORT, ODD, USID));
        list.setProperty("approved.6568." + UNSEEN, "");
        Files.createDirectories(HUB_CONFIG);
        store(LIST, list);
        require(!server.door(ADMIN, OTHER_USID, "Boss", ADDRESS).kicked, "an approval for another port closes nothing here");
        require(!server.door(STRANGER, OTHER_USID, "Stranger", ADDRESS).kicked, "nor does another account's");
        require(!server.door(UNSEEN, OTHER_USID, "Unseen", ADDRESS).kicked, "nor an entry that holds no installation");

        // Half a connection, or one that is gone already: nothing happens and nothing is thrown.
        list.setProperty("approved.6568." + ADMIN, print(PORT, ADMIN, USID));
        store(LIST, list);
        server.admins.atTheDoor(null, packet(ADMIN, OTHER_USID, "Boss"));
        TestCon bare = new TestCon(ADDRESS);
        server.admins.atTheDoor(bare, null);
        server.admins.atTheDoor(bare, packet(null, OTHER_USID, "Boss"));
        server.admins.atTheDoor(bare, packet(ADMIN, null, "Boss"));
        require(!bare.kicked, "a connect packet without an account or a USID is the game's to refuse");
        TestCon gone = new TestCon(ADDRESS);
        gone.kicked = true;
        server.admins.atTheDoor(gone, packet(ADMIN, OTHER_USID, "Boss"));
        require(gone.kicks.isEmpty(), "a connection kicked already is left alone");
        require(server.door(ADMIN, OTHER_USID, null, ADDRESS).kicked, "a connect packet without a name is refused like any other");

        // The hub's list cannot be read: the door does nothing.
        byte[] good = Files.readAllBytes(LIST);
        Files.writeString(LIST, "approved.6568.x=\\u00zz\n");
        require(!server.door(ADMIN, OTHER_USID, "Boss", OTHER_ADDRESS).kicked, "without a readable list the door is open");
        Files.delete(LIST);
        require(!server.door(ADMIN, OTHER_USID, "Boss", OTHER_ADDRESS).kicked, "and without a list");
        Files.write(LIST, good);

        // A banned account reads the ban screen, not this one.
        Vars.netServer.admins.banPlayerID(ADMIN);
        require(!server.door(ADMIN, OTHER_USID, "Boss", OTHER_ADDRESS).kicked, "the door steps aside for a banned account");
        Vars.netServer.admins.unbanPlayerID(ADMIN);
        require(server.door(ADMIN, OTHER_USID, "Boss", OTHER_ADDRESS).kicked, "and is shut again after the unban");

        // A match server that cannot tell its port: nothing is refused and nothing is thrown.
        MatchAdmins.OnMatchServer broken = new MatchAdmins.OnMatchServer(
                HUB_CONFIG, server.folder, () -> { throw new IllegalStateException("port"); }, task -> { });
        broken.load();
        TestCon lucky = new TestCon("198.51.100.201");
        broken.atTheDoor(lucky, packet(ADMIN, OTHER_USID, "Boss"));
        require(!lucky.kicked, "a door that cannot tell its port stays open");
        require(reportsOf("refused").size() == 2, "only the two refusals above were reported");
    }

    static void addNeedsTheWord() throws Exception {
        reset();
        hubAdmin(ADMIN, "[red]Boss");
        Server server = new Server(PORT, ADMIN);
        String key = "approved.6568." + ADMIN;
        String who = "Boss (" + ADMIN + ")";
        TestPlayer first = server.join(ADMIN, USID, "Boss");
        String firstCode = server.codeOf(first);

        // The word add on a first approval is refused, so nobody types it by habit.
        require(approve(firstCode + " add").equals("This account has no approved game installation on match server 6568 yet."
                + " Send the code without the word add."), "add on a first approval approves nothing");
        require(!Files.exists(LIST), "and stores nothing");
        for (String typed : List.of(firstCode + " add now", firstCode + " remove", "add " + firstCode, firstCode + "add", firstCode + " " + firstCode)) {
            require(approve(typed).equals(NO_SUCH_CODE) && !Files.exists(LIST), "anything but the code, or the code and add, selects nothing: " + typed);
        }
        require(approve(firstCode).equals("Approved: " + who + " is an admin on match server 6568 now."), "the code alone approves the first installation");
        require(list().size() == 1 && print(PORT, ADMIN, USID).equals(list().getProperty(key)), "one installation is listed");

        // The same installation again: already approved, with or without the word.
        for (String typed : List.of(firstCode, firstCode + " add")) {
            require(approve(typed).equals("That game installation is already approved on match server 6568."), "an approved installation is not approved twice");
        }
        require(list().size() == 1 && print(PORT, ADMIN, USID).equals(list().getProperty(key)), "and the list stays as it is");
        server.admins.tick();
        require(first.admin, "the first installation is an admin");
        first.remove();
        server.admins.tick();

        // Another installation: the code alone approves nothing and says why.
        String second = refusedCode(server.door(ADMIN, OTHER_USID, "Boss", ADDRESS));
        require(approve(second).equals(warning(who, "Boss", 1, second)), "without the word add another installation is not approved");
        require(list().size() == 1 && print(PORT, ADMIN, USID).equals(list().getProperty(key)), "and nothing is stored");
        require(server.door(ADMIN, OTHER_USID, "Boss", ADDRESS).kicked, "so it is still refused");

        require(approve("  " + second.toLowerCase() + "   ADD ").equals("Added: " + who + " now has 2 approved game installations on match server 6568."),
                "with the word add it is approved");
        require(list().size() == 1 && (print(PORT, ADMIN, USID) + " " + print(PORT, ADMIN, OTHER_USID)).equals(list().getProperty(key)),
                "the list holds both, in the order of approval");
        require(count("Mod (Discord) approved another game installation of Boss (" + ADMIN + ") on match server 6568 (2 now).") == 1,
                "the hub's console names who added it");
        require(!server.door(ADMIN, OTHER_USID, "Boss", ADDRESS).kicked && !server.door(ADMIN, USID, "Boss", ADDRESS).kicked,
                "both installations pass the door now");

        // The word at the first attempt: the warning comes first all the same, and the word counts the next time.
        String third = refusedCode(server.door(ADMIN, THIRD_USID, "Boss", OTHER_ADDRESS));
        require(approve(third + " add").equals(warning(who, "Boss", 2, third)), "a code that has not met the warning is not added, word or not");
        require(list().size() == 1 && (print(PORT, ADMIN, USID) + " " + print(PORT, ADMIN, OTHER_USID)).equals(list().getProperty(key)),
                "and nothing is stored");
        require(approve(third + " add").equals("Added: " + who + " now has 3 approved game installations on match server 6568."), "a third is added");
        String three = print(PORT, ADMIN, USID) + " " + print(PORT, ADMIN, OTHER_USID) + " " + print(PORT, ADMIN, THIRD_USID);
        require(three.equals(list().getProperty(key)), "three are listed");

        // Three at most.
        String fourth = refusedCode(server.door(ADMIN, FOURTH_USID, "Boss", "198.51.100.10"));
        String full = who + " already has 3 approved game installations on match server 6568, the most allowed."
                + " The server console can drop them all: approve forget " + ADMIN;
        require(approve(fourth + " add").equals(full) && approve(fourth).equals(full), "a fourth is refused, with or without the word");
        require(list().size() == 1 && three.equals(list().getProperty(key)), "and the list stays at three");
        require(server.door(ADMIN, FOURTH_USID, "Boss", "198.51.100.10").kicked, "so the fourth stays outside");

        // All three have the same rights.
        for (String usid : List.of(USID, OTHER_USID, THIRD_USID)) {
            TestPlayer player = server.join(ADMIN, usid, "Boss");
            require(player.admin && !player.con.kicked, "each listed installation is an admin at once");
            player.remove();
            server.admins.tick();
        }

        List<Properties> approvals = reportsOf("approved");
        require(approvals.size() == 3, "the hub's ban log hears of each approval");
        for (int index = 0; index < 3; index++) {
            Properties report = approvals.get(index);
            require(Integer.toString(index + 1).equals(report.getProperty("count")) && "6568".equals(report.getProperty("port"))
                    && ADMIN.equals(report.getProperty("uuid")) && "[red]Boss".equals(report.getProperty("name"))
                    && "Mod (Discord)".equals(report.getProperty("actor")), "with who approved whom, and the count");
        }

        // The console: the same rules, and no "Discord:" line for what it types itself.
        long discordLines = count("Discord: ", false);
        require(MatchAdmins.approve("ABCDEF", Bans.Origin.CONSOLE).equals(NO_SUCH_CODE), "the console gets the same answer");
        require(count("Discord: ", false) == discordLines, "and no Discord line in the console");
        require(approve("ABCDEF").equals(NO_SUCH_CODE) && count("Discord: ", false) == discordLines + 1, "which a Discord attempt does get");
        nothingLeaked(server);
    }

    // The word add counts only for a code the hub has answered with the warning in this run, and only for what
    // that code stood for then.
    static void addOnlyAfterTheWarning() throws Exception {
        reset();
        hubAdmin(ADMIN, "Boss");
        Server server = new Server(PORT, ADMIN);
        server.approveFirst(ADMIN, USID, "Boss");
        String key = "approved.6568." + ADMIN;
        String who = "Boss (" + ADMIN + ")";
        String one = print(PORT, ADMIN, USID);
        Map<?, ?> warned = (Map<?, ?>) getStatic(MatchAdmins.class, "warned");

        // The word at the first attempt, at the console: the warning, as in Discord.
        String code = refusedCode(server.door(ADMIN, OTHER_USID, "Boss", ADDRESS));
        require(MatchAdmins.approve(code + " add", Bans.Origin.CONSOLE).equals(warning(who, "Boss", 1, code)),
                "the console's first attempt meets the warning too, with the word or without");
        require(list().size() == 1 && one.equals(list().getProperty(key)) && reportsOf("approved").size() == 1, "and adds nothing");
        require(warned.containsKey(code), "the hub remembers that this code met the warning");

        // The warning was the hub's: given at the console, it counts for Discord as well.
        require(approve(code + " add").equals("Added: " + who + " now has 2 approved game installations on match server 6568."),
                "after the warning the word adds");
        require(!warned.containsKey(code), "and a used code is forgotten");
        String two = one + " " + print(PORT, ADMIN, OTHER_USID);

        // A code that met the warning and died: it adds nothing, and the installation's next code starts again.
        String dead = refusedCode(server.door(ADMIN, THIRD_USID, "Boss", OTHER_ADDRESS));
        require(approve(dead).equals(warning(who, "Boss", 2, dead)) && warned.containsKey(dead), "the code alone meets the warning");
        for (Object entry : ((Map<?, ?>) get(server.admins, "refused")).values()) {
            set(entry, "lastAttemptMillis", System.currentTimeMillis() - 600_001L);
        }
        server.admins.tick();
        require(approve(dead + " add").equals(NO_SUCH_CODE), "a code that is no longer open adds nothing");
        String next = refusedCode(server.door(ADMIN, THIRD_USID, "Boss", OTHER_ADDRESS));
        require(approve(next + " add").equals(warning(who, "Boss", 2, next)) && two.equals(list().getProperty(key)),
                "the code that follows it has not met the warning");
        require(!warned.containsKey(dead) && warned.containsKey(next), "codes that are no longer open leave the hub's memory");

        // The code now stands for another installation: the warning it met was not about that one.
        Properties swapped = server.requests();
        swapped.setProperty(next + ".fingerprint", print(PORT, ADMIN, FOURTH_USID));
        store(server.requestsFile, swapped);
        require(approve(next + " add").equals(warning(who, "Boss", 2, next)) && two.equals(list().getProperty(key)),
                "a warning counts for the installation it was given about, not for the code alone");
        require(approve(next + " add").equals("Added: " + who + " now has 3 approved game installations on match server 6568.")
                && (two + " " + print(PORT, ADMIN, FOURTH_USID)).equals(list().getProperty(key)), "and the next time the word adds what the code stands for");
        nothingLeaked(server);
    }

    static void approvedArrivesWhileOtherIsOn() throws Exception {
        reset();
        hubAdmin(ADMIN, "Boss");
        Server server = new Server(PORT, ADMIN);
        server.approveFirst(ADMIN, USID, "Boss");

        // The other installation got in: the hub's list could not be read when it connected.
        byte[] good = Files.readAllBytes(LIST);
        Files.writeString(LIST, "approved.6568.x=\\u00zz\n");
        connections.remove(server.door(ADMIN, OTHER_USID, "Boss", ADDRESS));
        TestPlayer other = server.join(ADMIN, OTHER_USID, "Boss");
        require(!other.con.kicked && !other.admin, "with the list unreadable the other installation is a normal player");
        Files.write(LIST, good);

        // The admin arrives before the next look.
        TestCon real = server.door(ADMIN, USID, "Boss", OTHER_ADDRESS);
        require(other.con.kicked && other.link.kicks.size() == 1, "the other installation is removed at once");
        refusedCode(other.link);
        require(real.kicked && real.kicks.equals(List.of(OTHER_REMOVED)), "the arriving admin reads why, and to join again");
        require(kickTime(ADMIN, ADDRESS) == 0L && kickTime(ADMIN, OTHER_ADDRESS) == 0L, "neither kick leaves kick time behind");
        require(only(reportsOf("refused")).getProperty("address").equals(ADDRESS), "the hub is told of the one that was removed");

        // The game drops the two connections; the admin joins again.
        other.remove();
        connections.remove(real);
        server.admins.tick();
        TestCon back = server.door(ADMIN, USID, "Boss", OTHER_ADDRESS);
        require(!back.kicked && back.kicks.isEmpty(), "the second try passes the door");
        connections.remove(back);
        TestPlayer admin = new TestPlayer(ADMIN, USID, "Boss", OTHER_ADDRESS);
        server.admins.handleJoin(admin);
        require(admin.admin && !admin.con.kicked, "and is an admin");
        nothingLeaked(server);
    }

    static void tickRefusesConnectedOtherInstallation() throws Exception {
        reset();
        hubAdmin(ADMIN, "Boss");
        Server server = new Server(PORT, ADMIN);
        server.approveFirst(ADMIN, USID, "Boss");

        byte[] good = Files.readAllBytes(LIST);
        Files.writeString(LIST, "approved.6568.x=\\u00zz\n");
        TestPlayer other = server.join(ADMIN, OTHER_USID, "Boss");
        require(!other.con.kicked && !other.admin, "connected while the list could not be read");
        int lines = other.messages.size();
        Files.write(LIST, good);

        server.admins.tick();
        require(other.con.kicked && other.link.kicks.size() == 1 && !other.admin, "the next look removes the other installation");
        String code = refusedCode(other.link);
        require(other.messages.size() == lines, "with the kick screen, not a chat line");
        require(kickTime(ADMIN, ADDRESS) == 0L && reportsOf("refused").size() == 1, "without kick time, and the hub is told");
        server.admins.tick();
        require(other.link.kicks.size() == 1, "a connection kicked already is not kicked again");
        other.remove();
        server.admins.tick();

        // It can get as far as the join - the list unreadable at its connect, or the approval made after it:
        // refused there, and offered nothing.
        TestPlayer again = server.join(ADMIN, OTHER_USID, "Boss");
        require(again.con.kicked && refusedCode(again.link).equals(code), "at a join it is refused with the same code");
        require(again.messages.isEmpty() && !again.admin, "and reads no offer in the chat");
        require(reportsOf("refused").size() == 1, "the hub is not told twice");
        nothingLeaked(server);
    }

    static void refusedCodesAreBounded() throws Exception {
        reset();
        hubAdmin(ADMIN, "Boss");
        Server server = new Server(PORT, ADMIN);
        server.approveFirst(ADMIN, USID, "Boss");

        List<String> shown = new ArrayList<>();
        for (int host = 1; host <= 11; host++) {
            shown.add(refusedCode(server.door(ADMIN, OTHER_USID, "Boss", "198.51.100." + host)));
        }
        require(new HashSet<>(shown).size() == 11, "every address gets its own code");
        Properties requests = server.requests();
        require(requests.size() == 30 && !requests.containsKey(shown.get(0) + ".uuid"), "ten codes at most, the oldest goes");
        for (String code : shown.subList(1, 11)) require(requests.containsKey(code + ".uuid"), "the ten newest are kept");
        require(approve(shown.get(0) + " add").equals(NO_SUCH_CODE), "the code that went selects nothing");

        // Ten minutes after its last attempt a code dies.
        Map<?, ?> refused = (Map<?, ?>) get(server.admins, "refused");
        List<Object> entries = new ArrayList<>(refused.values());
        set(entries.get(0), "lastAttemptMillis", System.currentTimeMillis() - 600_001L);
        set(entries.get(1), "lastAttemptMillis", System.currentTimeMillis() - 590_000L);
        server.admins.tick();
        requests = server.requests();
        require(requests.size() == 27 && !requests.containsKey(shown.get(1) + ".uuid") && requests.containsKey(shown.get(2) + ".uuid"),
                "a code dies ten minutes after its last attempt, and not before");
        require(approve(shown.get(1) + " add").equals(NO_SUCH_CODE), "and cannot be used afterwards");

        // An attempt in time keeps the code.
        require(refusedCode(server.door(ADMIN, OTHER_USID, "Boss", "198.51.100.3")).equals(shown.get(2)), "another attempt reads the same code");
        require((long) get(entries.get(1), "lastAttemptMillis") > System.currentTimeMillis() - 5_000L, "and the ten minutes begin again");
        require(approveAnother(shown.get(10)).startsWith("Added: "), "a code that lives approves, with the word");
        nothingLeaked(server);
    }

    // The ten codes bound nothing by themselves: a pair that was pushed out counts as new at its next attempt.
    // What the ban log and the console hear has a limit of its own.
    @SuppressWarnings("unchecked")
    static void refusalReportsAreBounded() throws Exception {
        reset();
        hubAdmin(ADMIN, "Boss");
        Server server = new Server(PORT, ADMIN);
        server.approveFirst(ADMIN, USID, "Boss");

        // 11 addresses, twice round: each one is out of the ten codes again before its turn comes.
        Set<String> shown = new HashSet<>();
        for (int round = 1; round <= 2; round++) {
            for (int host = 1; host <= 11; host++) {
                shown.add(refusedCode(server.door(ADMIN, OTHER_USID, "Boss", "198.51.100." + host)));
            }
        }
        require(shown.size() == 22 && server.requests().size() == 30, "every attempt is refused with a new code, ten are kept");
        require(reportsOf("refused").size() == MatchAdmins.MAX_REFUSED && MatchAdmins.MAX_REFUSED == 10,
                "the ban log hears of ten refusals and no more, however many pairs try");
        require(count(REFUSED_LINE_END) == 10, "and so does the console");
        require(count(REPORT_LIMIT_LINE) == 1, "which says once that the limit is reached");

        // Ten minutes after a report its place is free again.
        Deque<Long> reported = (Deque<Long>) get(server.admins, "reportedRefusals");
        List<Long> times = new ArrayList<>(reported);
        reported.clear();
        for (int index = 0; index < times.size(); index++) {
            reported.add(index < 3 ? System.currentTimeMillis() - MatchAdmins.REFUSED_CODE_MILLIS - 1L : times.get(index));
        }
        for (int host = 12; host <= 16; host++) {
            refusedCode(server.door(ADMIN, OTHER_USID, "Boss", "198.51.100." + host));
        }
        require(reportsOf("refused").size() == 13 && count(REFUSED_LINE_END) == 13, "three reports were ten minutes old, so three more are told");
        require(count(REPORT_LIMIT_LINE) == 1, "the limit is said once in ten minutes, not at every refusal past it");

        set(server.admins, "limitSaidMillis", System.currentTimeMillis() - MatchAdmins.REFUSED_CODE_MILLIS - 1L);
        refusedCode(server.door(ADMIN, OTHER_USID, "Boss", "198.51.100.17"));
        refusedCode(server.door(ADMIN, OTHER_USID, "Boss", "198.51.100.18"));
        require(reportsOf("refused").size() == 13 && count(REPORT_LIMIT_LINE) == 2, "ten minutes later it is said once more");
        nothingLeaked(server);
    }

    // A value in the hub's list that holds anything but fingerprints counts as no approval. Read as "another
    // installation", it would kick the approved admin himself.
    static void damagedValueIsNoApproval() throws Exception {
        reset();
        hubAdmin(ADMIN, "Boss");
        Server server = new Server(PORT, ADMIN);
        TestPlayer admin = server.join(ADMIN, USID, "Boss");
        approve(server.codeOf(admin));
        server.admins.tick();
        require(admin.admin, "approved to begin with");
        String key = "approved.6568." + ADMIN;
        String good = print(PORT, ADMIN, USID);
        String damagedLine = "Match admins: the approvals stored for " + ADMIN + " on port 6568 are damaged and count as none."
                + " A new approval replaces them.";

        // Too short, too long, padded, a character Base64 has not, no fingerprint at all, and one bad among good.
        for (String damaged : List.of(good.substring(0, 42), good + "A", good.substring(0, 42) + "=", good.substring(0, 42) + "-",
                "x", good + " junk", "junk " + good, good + " " + good.substring(0, 20))) {
            Properties list = list();
            list.setProperty(key, damaged);
            store(LIST, list);
            long said = count(damagedLine);
            server.admins.tick();
            require(!admin.admin && admin.messages.get(admin.messages.size() - 1).equals(TAKEN), "a damaged value is no approval: " + damaged);
            require(!admin.con.kicked && admin.link.kicks.isEmpty(), "and the connected admin is not kicked for it: " + damaged);
            require(count(damagedLine) == said + 1, "the console says so once per look, however often the value is looked at");
            TestCon stranger = server.door(ADMIN, OTHER_USID, "Boss", OTHER_ADDRESS);
            TestCon owner = server.door(ADMIN, USID, "Boss", OTHER_ADDRESS);
            require(!stranger.kicked && !owner.kicked && !admin.con.kicked, "the door is open, for every installation of the account");
            connections.remove(stranger);
            connections.remove(owner);

            list.setProperty(key, good);
            store(LIST, list);
            server.admins.tick();
            require(admin.admin && !admin.con.kicked, "the whole value gives the rights back");
        }
        require(reportsOf("refused").isEmpty() && server.requests().isEmpty(), "nobody was refused and no code was made");

        // Damaged for good: at a join he is a normal player with a code, and a first approval overwrites the value.
        Properties list = list();
        list.setProperty(key, good + " junk");
        store(LIST, list);
        admin.remove();
        server.admins.tick();
        TestPlayer back = server.join(ADMIN, USID, "Boss");
        require(!back.admin && !back.con.kicked, "at a join as well: a normal player, not refused");
        String code = server.codeOf(back);
        require(MatchAdmins.openCodes().equals(List.of(
                "  " + code + "  port 6568  Boss (" + ADMIN + ")  - first approval on this port: approve " + code)),
                "the console lists it as a first approval");
        require(approve(code + " add").equals("This account has no approved game installation on match server 6568 yet."
                + " Send the code without the word add."), "there is nothing to add to");
        require(approve(code).equals("Approved: Boss (" + ADMIN + ") is an admin on match server 6568 now.")
                && list().size() == 1 && good.equals(list().getProperty(key)), "a first approval overwrites the damaged value");
        server.admins.tick();
        require(back.admin, "and he is an admin again");

        // The hub takes no fingerprint from a requests file that has not the shape of one.
        back.remove();
        server.admins.tick();
        byte[] before = Files.readAllBytes(LIST);
        for (String forged : List.of(good.substring(0, 42), good + "A", good.substring(0, 42) + "=", good.substring(0, 42) + "-",
                "x y", good + " " + print(PORT, ADMIN, OTHER_USID))) {
            Properties requests = new Properties();
            requests.setProperty("ABCDEF.uuid", ADMIN);
            requests.setProperty("ABCDEF.fingerprint", forged);
            requests.setProperty("ABCDEF.name", "Boss");
            store(server.requestsFile, requests);
            for (String typed : List.of("ABCDEF", "ABCDEF add")) {
                require(approve(typed).equals(NO_SUCH_CODE), "a request without a real fingerprint is no code: " + forged);
            }
            require(Arrays.equals(before, Files.readAllBytes(LIST)) && MatchAdmins.openCodes().isEmpty(),
                    "it reaches neither the hub's list nor the console's listing");
        }
        nothingLeaked(server);
    }

    static void unapprovedNoteOnce() throws Exception {
        reset();
        hubAdmin(ADMIN, "[red]Boss");
        hubAdmin(STRANGER, "Former");
        Server server = new Server(PORT, ADMIN, STRANGER);
        TestPlayer player = server.join(ADMIN, USID, "[red]Boss");
        Properties written = only(reportsOf("unapproved"));
        require("6568".equals(written.getProperty("port")) && ADMIN.equals(written.getProperty("uuid")) && "Boss".equals(written.getProperty("name")),
                "the first offer tells the hub that a hub admin plays unapproved");
        player.remove();
        server.admins.tick();
        server.join(ADMIN, USID, "Boss").remove();
        require(reportsOf("unapproved").size() == 1, "a rejoin in the same match writes no second report");

        List<MatchAdmins.Report> told = drain();
        require(told.size() == 1 && told.get(0).kind() == MatchAdmins.Kind.UNAPPROVED && told.get(0).port() == PORT
                && told.get(0).uuid().equals(ADMIN), "the ban log hears of it");
        require(list().size() == 1 && list().getProperty("noted.6568." + ADMIN, "").matches("\\d+"), "and the hub notes that it was told");

        // The next match on that port: the match server reports again, the hub stays quiet.
        Server next = new Server(PORT, ADMIN, STRANGER);
        next.join(ADMIN, USID, "Boss").remove();
        require(reportsOf("unapproved").size() == 1 && drain().isEmpty() && reportFiles().isEmpty(), "once per account and port, across matches");

        // Another port is told by itself.
        Server elsewhere = new Server(PORT + 1, ADMIN);
        elsewhere.join(ADMIN, USID, "Boss").remove();
        require(drain().size() == 1 && list().containsKey("noted.6569." + ADMIN), "another port is news once more");

        // Not an admin on the hub any more: nothing is told and nothing noted.
        Vars.netServer.admins.unAdminPlayer(STRANGER);
        next.join(STRANGER, OTHER_USID, "Former").remove();
        require(reportsOf("unapproved").size() == 1 && drain().isEmpty() && !list().containsKey("noted.6568." + STRANGER),
                "an account that is no hub admin is not written up");

        // An account with an approval on that port is not "unapproved", whatever a late report says.
        hubAdmin(ODD, "Odd");
        Server third = new Server(PORT + 2, ODD);
        TestPlayer odd = third.join(ODD, USID, "Odd");
        approve(third.codeOf(odd));
        require(drain().stream().noneMatch(report -> report.kind() == MatchAdmins.Kind.UNAPPROVED) && !list().containsKey("noted.6570." + ODD),
                "an approval that came first leaves nothing to note");

        // With the ban log off the reports are thrown away and nothing is noted: it is news when the log is on.
        Server fourth = new Server(PORT + 3, ADMIN);
        fourth.join(ADMIN, USID, "Boss").remove();
        MatchAdmins.drainReports(null);
        require(reportFiles().isEmpty() && !list().containsKey("noted.6571." + ADMIN), "without a ban log nothing is remembered");

        // Forgotten approvals forget the notes too.
        require(MatchAdmins.forget(ADMIN).startsWith("Forgot the approvals of Boss"), "the console forgets the account");
        require(!list().containsKey("noted.6568." + ADMIN) && !list().containsKey("noted.6569." + ADMIN), "and its notes");
        Server fifth = new Server(PORT, ADMIN);
        fifth.join(ADMIN, USID, "Boss").remove();
        require(drain().size() == 1, "so the next unapproved join is news again");
        nothingLeaked(server);
    }

    static void drainReports() throws Exception {
        reset();
        hubAdmin(ADMIN, "Boss");
        MatchAdmins.drainReports(report -> { throw new AssertionError("nothing to read without the folder"); });

        // More than 20 waiting: the oldest 20 now, the rest at the next look.
        for (int index = 0; index < 25; index++) writeReport(index, "refused", ADMIN, "n" + index);
        List<MatchAdmins.Report> first = drain();
        require(first.size() == 20 && first.get(0).name().equals("n0") && first.get(19).name().equals("n19"), "20 per look, the oldest first");
        require(first.get(0).kind() == MatchAdmins.Kind.REFUSED && first.get(0).port() == PORT && first.get(0).uuid().equals(ADMIN)
                && first.get(0).address().equals(ADDRESS) && first.get(0).actor().isEmpty() && first.get(0).count() == 0, "read as written");
        require(reportFiles().size() == 5, "every report read is deleted");
        List<MatchAdmins.Report> second = drain();
        require(second.size() == 5 && second.get(0).name().equals("n20") && reportFiles().isEmpty(), "the rest follows");

        // A broken file, a file that is no report, an unknown kind, a report without an account: deleted, not told.
        Files.writeString(REPORTS.resolve("0000000000000000001-00000000-broken.report"), "kind=\\u00zz\n");
        Files.writeString(REPORTS.resolve("0000000000000000002-00000000-empty.report"), "");
        writeReport(3, "nonsense", ADMIN, "x");
        writeReport(4, "refused", "", "x");
        Files.writeString(REPORTS.resolve("evict-match-admins-123.tmp"), "kind=refused\nuuid=" + ADMIN + "\n");
        require(drain().isEmpty(), "what is no report is not handed on");
        try (var left = Files.list(REPORTS)) {
            require(left.map(path -> path.getFileName().toString()).toList().equals(List.of("evict-match-admins-123.tmp")),
                    "and is deleted; a file that is still being written is left alone");
        }

        // A ban log that fails on one report still gets the others, and nothing is told twice.
        for (int index = 0; index < 3; index++) writeReport(index, "refused", ADMIN, "n" + index);
        List<String> got = new ArrayList<>();
        MatchAdmins.drainReports(report -> {
            got.add(report.name());
            if (report.name().equals("n0")) throw new IllegalStateException("ban log");
        });
        require(got.equals(List.of("n0", "n1", "n2")) && reportFiles().isEmpty(), "a failing ban log stops nothing and nothing is thrown");

        // Without a ban log: deleted unread.
        for (int index = 0; index < 3; index++) writeReport(index, "unapproved", ADMIN, "n" + index);
        MatchAdmins.drainReports(null);
        require(reportFiles().isEmpty() && !Files.exists(LIST), "with the ban log off they are deleted and nothing is noted");

        // Too many at once: 200 may wait, the rest is dropped with one warning.
        for (int index = 0; index < 230; index++) writeReport(index, "refused", ADMIN, "n" + index);
        List<MatchAdmins.Report> flood = drain();
        require(flood.size() == 20 && flood.get(0).name().equals("n0"), "a flood is read 20 at a time");
        require(reportFiles().size() == 180, "200 wait at most");
        require(count("Match admins: 30 report(s) dropped - too many at once.") == 1, "and the console says how many were dropped");
        MatchAdmins.drainReports(null);
        MatchAdmins.drainReports(null);
        require(reportFiles().size() == 140 && count("report(s) dropped", false) == 1, "below 200 nothing more is dropped");

        // Held for a ban log whose webhook is broken: nothing is read, deleted or noted, but what is above 200.
        deleteTree(REPORTS);
        for (int index = 0; index < 5; index++) writeReport(index, "unapproved", ADMIN, "n" + index);
        MatchAdmins.holdReports();
        MatchAdmins.holdReports();
        require(reportFiles().size() == 5 && !Files.exists(LIST), "held reports stay where they are, and nothing is noted");
        for (int index = 5; index < 225; index++) writeReport(index, "refused", ADMIN, "n" + index);
        MatchAdmins.holdReports();
        MatchAdmins.holdReports();
        require(reportFiles().size() == 200 && reportFiles().get(0).getProperty("name").equals("n0") && !Files.exists(LIST),
                "200 are held at most, the oldest stay");
        require(count("Match admins: 25 report(s) dropped - too many at once.") == 1 && count("report(s) dropped", false) == 2,
                "and the console says how many went, once");

        // The webhook is set anew: what was held is told now, and the note is made once.
        List<MatchAdmins.Report> held = drain();
        require(held.size() == 16 && held.get(0).kind() == MatchAdmins.Kind.UNAPPROVED && held.get(1).name().equals("n5"),
                "held reports are told later, an unapproved hub admin once");
        require(list().size() == 1 && list().containsKey("noted.6568." + ADMIN) && reportFiles().size() == 180, "and noted then");

        // The reports folder is not a folder: nothing is thrown.
        deleteTree(REPORTS);
        Files.writeString(REPORTS, "not a folder");
        require(drain().isEmpty(), "a broken reports folder is nothing to read");
        Files.delete(REPORTS);
    }

    static void forgetDropsEverything() throws Exception {
        reset();
        hubAdmin(ADMIN, "[red]Boss");
        hubAdmin(ODD, "Odd");
        Server server = new Server(PORT, ADMIN, ODD);
        Server elsewhere = new Server(PORT + 1, ADMIN);
        TestPlayer there = elsewhere.join(ADMIN, USID, "Boss");
        approve(elsewhere.codeOf(there));
        there.remove();
        elsewhere.admins.tick();
        TestPlayer boss = server.join(ADMIN, USID, "Boss");
        TestPlayer odd = server.join(ODD, OTHER_USID, "Odd");
        approve(server.codeOf(boss));
        approve(server.codeOf(odd));
        approveAnother(refusedCode(server.door(ADMIN, THIRD_USID, "Boss", OTHER_ADDRESS)));
        Properties noted = list();
        noted.setProperty("noted.6570." + ADMIN, "1");
        store(LIST, noted);
        server.admins.tick();
        require(boss.admin && odd.admin && list().size() == 4, "two accounts, one of them on two ports with a note on a third");
        deleteTree(REPORTS);

        String usage = "Use: approve forget <uuid> (the UUID is in the ban log and in 'playerinfo').";
        for (String typed : Arrays.asList(null, "", "  ", "Boss", "AAAAAAAAAAAAAAAAAAAAAA", ADMIN + " x")) {
            require(MatchAdmins.forget(typed).equals(usage) && list().size() == 4, "what is no UUID forgets nothing: " + typed);
        }
        require(MatchAdmins.forget(STRANGER).equals("Nothing is stored for " + STRANGER + ".") && list().size() == 4,
                "an account nothing is stored for is said to be so");

        require(MatchAdmins.forget(" " + ADMIN + " ").equals("Forgot the approvals of Boss (" + ADMIN + ") on 2 match-server port(s)."
                + " Every game installation of that account needs /approve again."), "the console forgets one account");
        Properties list = list();
        require(list.size() == 1 && list.containsKey("approved.6568." + ODD), "everything stored for it is gone, the other account's stays");
        Properties report = only(reportFiles());
        require("removed".equals(report.getProperty("kind")) && ADMIN.equals(report.getProperty("uuid"))
                && "[red]Boss".equals(report.getProperty("name")) && Bans.Origin.CONSOLE.equals(report.getProperty("actor")),
                "the ban log hears that the console removed them");

        server.admins.tick();
        require(!boss.admin && boss.messages.get(boss.messages.size() - 1).equals(TAKEN) && odd.admin, "the running match follows within one look");
        require(!server.door(ADMIN, THIRD_USID, "Boss", OTHER_ADDRESS).kicked, "and the door is open again for every installation");
        boss.remove();
        server.admins.tick();
        TestPlayer back = server.join(ADMIN, USID, "Boss");
        require(!back.admin && approve(server.codeOf(back)).startsWith("Approved: "), "each installation needs a first approval again");
        require(MatchAdmins.forget(ADMIN).contains(" on 1 match-server port(s).") && MatchAdmins.forget(ADMIN).equals("Nothing is stored for " + ADMIN + "."),
                "forgetting twice finds nothing the second time");

        // A list that cannot be read or written: nothing changes and it is said.
        Files.delete(LIST);
        Files.createDirectory(LIST);
        require(MatchAdmins.forget(ODD).equals("Could not save. Nothing changed."), "an unreadable list forgets nothing");
        Files.delete(LIST);
        nothingLeaked(server);
    }

    static void otherPortIsNormal() throws Exception {
        reset();
        hubAdmin(ADMIN, "Boss");
        Server one = new Server(PORT, ADMIN);
        TestPlayer player = one.join(ADMIN, USID, "Boss");
        MatchAdmins.approve(one.codeOf(player), "Mod (Discord)");
        one.admins.tick();
        require(player.admin, "approved on the first port");
        player.remove();
        one.admins.tick();

        Server two = new Server(PORT + 1, ADMIN);
        TestPlayer there = two.join(ADMIN, USID, "Boss");
        require(!there.admin, "an approval for one port is none for another");
        String code = two.codeOf(there);
        two.admins.tick();
        require(!there.admin, "and stays none");

        require(MatchAdmins.approve(code, "Mod (Discord)").equals("Approved: Boss (" + ADMIN + ") is an admin on match server 6569 now."),
                "each port is approved by itself");
        Properties list = list();
        require(list.size() == 2 && list.containsKey("approved.6568." + ADMIN) && list.containsKey("approved.6569." + ADMIN),
                "one approval per port");
        two.admins.tick();
        require(there.admin, "approved on the second port");
    }

    static void demotionRevokes() throws Exception {
        reset();
        hubAdmin(ADMIN, "Boss");
        hubAdmin(ODD, "Odd");
        Server server = new Server(PORT, ADMIN, ODD);
        Server elsewhere = new Server(PORT + 1, ADMIN);
        TestPlayer onOtherPort = elsewhere.join(ADMIN, USID, "Boss");
        MatchAdmins.approve(elsewhere.codeOf(onOtherPort), "Mod (Discord)");
        onOtherPort.remove();
        elsewhere.admins.tick();

        TestPlayer boss = server.join(ADMIN, USID, "Boss");
        TestPlayer odd = server.join(ODD, OTHER_USID, "Odd");
        MatchAdmins.approve(server.codeOf(boss), "Mod (Discord)");
        Properties beforeOdd = MatchAdmins.readList();
        MatchAdmins.approve(server.codeOf(odd), "Owner (Discord)");
        server.admins.tick();
        require(boss.admin && odd.admin && list().size() == 3, "both are approved, one of them on two ports");

        MatchAdmins.dropDemoted(MatchAdmins.readList());
        require(list().size() == 3, "nothing is dropped while both are admins on the hub");

        Vars.netServer.admins.unAdminPlayer(ADMIN);
        require(boss.admin, "the hub's demotion alone has not reached the match server yet");
        // The list as it was a moment ago, before the second approval: that approval must survive.
        MatchAdmins.dropDemoted(beforeOdd);
        Properties list = list();
        require(!list.containsKey("approved.6568." + ADMIN) && !list.containsKey("approved.6569." + ADMIN),
                "everything stored for the demoted account is gone, on every port");
        require(list.size() == 1 && list.containsKey("approved.6568." + ODD), "the other admin's approval is untouched");
        require(console.stream().filter(line -> line.endsWith(
                "Approvals of " + ADMIN + " removed: no longer an admin on the hub.")).count() == 1, "the hub's console says so, once");
        Properties removed = only(reportsOf("removed"));
        require(ADMIN.equals(removed.getProperty("uuid")) && "Boss".equals(removed.getProperty("name"))
                && removed.getProperty("actor").isEmpty(), "and the ban log hears of it once, for the account and not per port");

        server.admins.tick();
        require(!boss.admin, "the next look takes the flag in the running match");
        require(boss.messages.get(boss.messages.size() - 1).equals(TAKEN), "the demoted admin is told");
        require(odd.admin, "the other admin keeps the flag");

        hubAdmin(ADMIN, "Boss");
        MatchAdmins.dropDemoted(MatchAdmins.readList());
        server.admins.tick();
        require(!boss.admin, "a re-promotion on the hub still needs a new approval");

        MatchAdmins.dropDemoted(null);
        MatchAdmins.dropDemoted(new Properties());
        Properties junk = new Properties();
        junk.setProperty("approved.", "x");
        junk.setProperty("approved.6568", "x");
        junk.setProperty("something.else", "x");
        MatchAdmins.dropDemoted(junk);
        require(list().size() == 1, "an unreadable or odd list drops nothing and throws nothing");

        // A note without an approval goes with the demotion too, without a word in the ban log.
        Properties noted = list();
        noted.setProperty("noted.6570." + STRANGER, "1");
        store(LIST, noted);
        MatchAdmins.dropDemoted(MatchAdmins.readList());
        require(list().size() == 1 && reportsOf("removed").size() == 1, "a demoted account's note is dropped silently");

        // Demoted and promoted again while nothing looked: the approvals are still there. Only a look in
        // between, or the console's forget, takes them away.
        Vars.netServer.admins.unAdminPlayer(ODD);
        hubAdmin(ODD, "Odd");
        MatchAdmins.dropDemoted(MatchAdmins.readList());
        server.admins.tick();
        require(list().containsKey("approved.6568." + ODD) && odd.admin, "a demotion nobody saw takes nothing away");
        require(MatchAdmins.forget(ODD).startsWith("Forgot the approvals of Odd (" + ODD + ") on 1 match-server port(s)."),
                "the console's forget drops them for certain");
        server.admins.tick();
        require(list().isEmpty() && !odd.admin, "and the running match follows");
        nothingLeaked(server);
    }

    static void openCodesListing() throws Exception {
        reset();
        hubAdmin(ADMIN, "[red]Boss");
        hubAdmin(ODD, "Odd");
        hubAdmin(STRANGER, "[green]Former");
        require(MatchAdmins.openCodes().isEmpty(), "without a match server nothing waits");

        Server server = new Server(PORT, ADMIN, STRANGER, UNSEEN);
        Server elsewhere = new Server(PORT + 1, ODD);
        Vars.netServer.admins.unAdminPlayer(STRANGER);
        String boss = server.codeOf(server.join(ADMIN, USID, "Boss"));
        String former = server.codeOf(server.join(STRANGER, OTHER_USID, "Renamed"));
        String unseen = server.codeOf(server.join(UNSEEN, OTHER_USID, "[blue]Nobody"));
        String odd = elsewhere.codeOf(elsewhere.join(ODD, USID, "Odd"));

        require(new HashSet<>(MatchAdmins.openCodes()).equals(Set.of(
                "  " + boss + "  port 6568  Boss (" + ADMIN + ")  - first approval on this port: approve " + boss,
                "  " + former + "  port 6568  Former (" + STRANGER + ")  - not an admin on the hub: cannot be approved",
                "  " + unseen + "  port 6568  Nobody (" + UNSEEN + ")  - not an admin on the hub: cannot be approved",
                "  " + odd + "  port 6569  Odd (" + ODD + ")  - first approval on this port: approve " + odd
        )), "one line per open code, with the hub's name for the account and how to approve it: " + MatchAdmins.openCodes());

        // Approved: nothing waits for that code any more, even before the match server has looked.
        require(MatchAdmins.approve(boss, Bans.Origin.CONSOLE).equals("Approved: Boss (" + ADMIN + ") is an admin on match server 6568 now."),
                "the console approves with the line it was shown");
        require(count("the console approved Boss (" + ADMIN + ") as an admin on match server 6568.") == 1, "and the hub's console names it");
        require(MatchAdmins.openCodes().size() == 3 && MatchAdmins.openCodes().stream().noneMatch(line -> line.contains(boss)),
                "an approved installation's code is not listed");

        // Another installation of the approved account is listed without the word add: the code alone is
        // answered with the warning, and that hands out the line with the word.
        String second = refusedCode(server.door(ADMIN, THIRD_USID, "Boss", OTHER_ADDRESS));
        String line = "  " + second + "  port 6568  Boss (" + ADMIN + ")  - another game installation, 1 approved on this port: approve "
                + second + " (you will be asked to confirm)";
        require(MatchAdmins.openCodes().contains(line), "a refused installation's code says that a confirmation follows: " + MatchAdmins.openCodes());
        require(MatchAdmins.openCodes().stream().noneMatch(listed -> listed.endsWith(" add")), "no line of the listing ends with the word add");
        require(MatchAdmins.approve(second, Bans.Origin.CONSOLE).equals(warning("Boss (" + ADMIN + ")", "Boss", 1, second)),
                "the line it shows is answered with the warning");
        require(MatchAdmins.approve(second + " add", Bans.Origin.CONSOLE).startsWith("Added: "), "and the line the warning shows approves it");

        // A match server that stopped reporting lists nothing.
        Files.setLastModifiedTime(server.status, FileTime.fromMillis(System.currentTimeMillis() - 11_000L));
        require(MatchAdmins.openCodes().equals(List.of(
                "  " + odd + "  port 6569  Odd (" + ODD + ")  - first approval on this port: approve " + odd)), "a dead match server's codes are not listed");
        server.alive();
        nothingLeaked(server);
    }

    static void approveRefusals() throws Exception {
        reset();
        hubAdmin(ADMIN, "Boss");
        Server server = new Server(PORT, ADMIN, STRANGER);
        TestPlayer player = server.join(ADMIN, USID, "Boss");
        String code = server.codeOf(player);

        // Unknown code.
        char swapped = code.charAt(0) == 'A' ? 'B' : 'A';
        for (String typed : Arrays.asList(swapped + code.substring(1), "", null, "   ", code.substring(1), code + "A", "O0I1L!", code.substring(0, 5) + "!")) {
            require(MatchAdmins.approve(typed, "Mod (Discord)").equals(NO_SUCH_CODE), "an unknown code is refused: " + typed);
            require(!Files.exists(LIST), "and stores nothing");
        }

        // Dead server: its status file is old or gone.
        Files.setLastModifiedTime(server.status, FileTime.fromMillis(System.currentTimeMillis() - 11_000L));
        require(MatchAdmins.approve(code, "Mod (Discord)").equals(NO_SUCH_CODE), "a match server that stopped reporting is not approved on");
        Files.delete(server.status);
        require(MatchAdmins.approve(code, "Mod (Discord)").equals(NO_SUCH_CODE), "nor one without a status file");
        require(!Files.exists(LIST), "and nothing is stored");
        server.alive();

        // The same code waiting on two match servers.
        Server twin = new Server(PORT + 1, ADMIN);
        Files.copy(server.requestsFile, twin.requestsFile);
        require(MatchAdmins.approve(code, "Mod (Discord)").equals(NO_SUCH_CODE), "a code two match servers hold selects neither");
        Files.delete(twin.requestsFile);
        require(!Files.exists(LIST), "and nothing is stored");

        // A code with an account and no fingerprint: there is no installation to approve.
        Properties halves = new Properties();
        halves.setProperty("ABCDEF.uuid", ADMIN);
        halves.setProperty("ABCDEF.name", "Boss");
        halves.setProperty("GHJKMN.uuid", ADMIN);
        halves.setProperty("GHJKMN.fingerprint", "  ");
        halves.setProperty("PQRSTU.fingerprint", print(PORT + 1, ADMIN, USID));
        store(twin.requestsFile, halves);
        for (String typed : List.of("ABCDEF", "GHJKMN", "PQRSTU", "ABCDEF add")) {
            require(MatchAdmins.approve(typed, "Mod (Discord)").equals(NO_SUCH_CODE), "half a request is no code: " + typed);
            require(!Files.exists(LIST), "and stores nothing");
        }
        require(MatchAdmins.openCodes().stream().noneMatch(line -> line.contains("6569")), "nor is it listed at the console");
        Files.delete(twin.requestsFile);

        // Not an admin on the hub: on the match server's list from spawn, demoted since.
        TestPlayer demoted = server.join(STRANGER, OTHER_USID, "Former");
        require(MatchAdmins.approve(server.codeOf(demoted), "Mod (Discord)").equals(NOT_A_HUB_ADMIN),
                "an account that is not an admin on the hub right now is refused");
        require(!Files.exists(LIST), "and stores nothing");
        server.admins.tick();
        require(!demoted.admin && !player.admin, "so nobody became an admin");

        require(MatchAdmins.approve(code, "Mod (Discord)").startsWith("Approved: "), "the code itself was good all along");
        nothingLeaked(server);
    }

    static void unreadableListIsNoAdmin() throws Exception {
        reset();
        hubAdmin(ADMIN, "Boss");
        Server server = new Server(PORT, ADMIN);
        TestPlayer player = server.join(ADMIN, USID, "Boss");
        MatchAdmins.approve(server.codeOf(player), "Mod (Discord)");
        server.admins.tick();
        require(player.admin, "approved to begin with");
        byte[] good = Files.readAllBytes(LIST);

        // Half-written: the fingerprint is cut short.
        Properties cut = list();
        cut.setProperty("approved.6568." + ADMIN, cut.getProperty("approved.6568." + ADMIN).substring(0, 20));
        store(LIST, cut);
        server.admins.tick();
        require(!player.admin && player.messages.get(player.messages.size() - 1).equals(TAKEN), "half a fingerprint is no admin");
        Files.write(LIST, good);
        server.admins.tick();
        require(player.admin, "the whole list gives it back");

        // Unreadable: not a properties file any more.
        Files.writeString(LIST, "approved.6568.x=\\u00zz\n");
        require(MatchAdmins.readList() == null, "a broken list reads as unreadable, not as empty");
        server.admins.tick();
        require(!player.admin, "an unreadable list is no admin");
        player.remove();
        server.admins.tick();
        TestPlayer rejoined = server.join(ADMIN, USID, "Boss");
        require(!rejoined.admin, "nor at a join");
        require(MatchAdmins.approve(server.codeOf(rejoined), "Mod (Discord)").equals(COULD_NOT_SAVE),
                "and the hub refuses to write over a list it cannot read");
        MatchAdmins.dropDemoted(MatchAdmins.readList());

        // Unreadable: a folder where the file should be.
        Files.delete(LIST);
        Files.createDirectory(LIST);
        require(MatchAdmins.readList() == null, "a folder in its place is unreadable");
        server.admins.tick();
        require(!rejoined.admin, "which is no admin");
        require(MatchAdmins.approve(server.codeOf(rejoined), "Mod (Discord)").equals(COULD_NOT_SAVE), "and no approval");
        Files.delete(LIST);

        // Missing.
        server.admins.tick();
        require(!rejoined.admin && MatchAdmins.readList().isEmpty(), "a missing list is no admin");

        // The hub's config folder cannot be written.
        deleteTree(HUB_CONFIG);
        Files.writeString(HUB_CONFIG, "not a folder");
        require(MatchAdmins.approve(server.codeOf(rejoined), "Mod (Discord)").equals(COULD_NOT_SAVE), "a failed save is said");
        server.admins.tick();
        require(!rejoined.admin, "and gives nothing");
        Files.delete(HUB_CONFIG);

        Files.createDirectories(HUB_CONFIG);
        Files.write(LIST, good);
        server.admins.tick();
        require(rejoined.admin, "the readable list with this installation in it is an admin again");
    }

    static void listEntryWithoutHintIsNoAdmin() throws Exception {
        reset();
        hubAdmin(ADMIN, "Boss");
        Server server = new Server(PORT);
        Properties list = new Properties();
        list.setProperty("approved.6568." + ADMIN, print(PORT, ADMIN, USID));
        Files.createDirectories(HUB_CONFIG);
        store(LIST, list);

        TestPlayer player = new TestPlayer(ADMIN, USID, "Boss");
        server.admins.handleJoin(player);
        server.admins.tick();
        require(!player.admin, "an approval for an account the hub did not name at spawn is no admin");
        require(player.messages.isEmpty() && server.requests().isEmpty(), "and no code is offered");
    }

    static void leaverLosesCode() throws Exception {
        reset();
        hubAdmin(ADMIN, "Boss");
        Server server = new Server(PORT, ADMIN);
        TestPlayer player = server.join(ADMIN, USID, "Boss");
        String code = server.codeOf(player);
        require(server.requests().size() == 3, "the code is open");

        player.remove();
        server.admins.tick();
        require(server.requests().isEmpty(), "the code dies when its player leaves");
        require(MatchAdmins.approve(code, "Mod (Discord)").equals(NO_SUCH_CODE), "and cannot be approved afterwards");
        require(!Files.exists(LIST), "so nothing is stored");

        TestPlayer back = server.join(ADMIN, USID, "Boss");
        String next = server.codeOf(back);
        back.remove();
        TestPlayer quick = server.join(ADMIN, USID, "Boss");
        require(server.codeOf(quick).equals(next), "a rejoin before the next look keeps the code of the same installation");
        quick.remove();
        TestPlayer swapped = server.join(ADMIN, OTHER_USID, "Boss");
        require(server.requests().size() == 3 && print(PORT, ADMIN, OTHER_USID)
                .equals(server.requests().getProperty(server.codeOf(swapped) + ".fingerprint")), "another installation gets its own code, the old one is gone");
    }

    static void gameStoreCannotGrant() throws Exception {
        reset();
        // The store plays the match server's own here: the game sets the flag from it at connect.
        hubAdmin(ADMIN, "Boss");
        hubAdmin(STRANGER, "Stranger");
        Server server = new Server(PORT, ADMIN);

        TestPlayer listed = new TestPlayer(ADMIN, USID, "Boss");
        listed.admin = true;
        server.admins.handleJoin(listed);
        require(!listed.admin, "a flag the game set for a listed account is cleared at the join");
        require(listed.messages.size() == 1 && server.codeOf(listed) != null, "and the code is offered as to any hub admin");

        TestPlayer stranger = new TestPlayer(STRANGER, OTHER_USID, "Stranger");
        stranger.admin = true;
        server.admins.handleJoin(stranger);
        require(!stranger.admin && stranger.messages.isEmpty(), "a flag the game set for anyone else is cleared at the join");
        stranger.admin = true;
        listed.admin = true;
        server.admins.tick();
        require(!stranger.admin && !listed.admin, "and a flag set later is cleared at the next look");
        require(console.stream().anyMatch(line -> line.endsWith("Stranger (" + STRANGER + ") is no longer an admin here.")),
                "which the match server's console notes");

        MatchAdmins.emptyGameAdminList();
        require(Vars.netServer.admins.getAdmins().isEmpty(), "the game's own admin list is emptied");
        require(!Vars.netServer.admins.isAdmin(ADMIN, "hub-usid"), "so the game makes nobody an admin at connect");
        require(console.stream().anyMatch(line -> line.endsWith("Removed 2 admin(s) from this match server's own admin list.")),
                "and the console says how many went");
        MatchAdmins.emptyGameAdminList();
        require(Vars.netServer.admins.getAdmins().isEmpty(), "emptying an empty list is harmless");
    }

    static void fingerprintHidesUsid() throws Exception {
        String print = print(PORT, ADMIN, USID);
        byte[] hash = MessageDigest.getInstance("SHA-256").digest((PORT + "\n" + ADMIN + "\n" + USID).getBytes(StandardCharsets.UTF_8));
        require(print.equals(Base64.getEncoder().withoutPadding().encodeToString(hash)) && print.length() == 43,
                "SHA-256 over port, UUID and USID, in Base64 without padding");
        require(!print.contains(USID_CORE), "the fingerprint does not hold the USID");
        require(print.equals(print(PORT, ADMIN, USID)), "the same input gives the same fingerprint");
        require(!print.equals(print(PORT + 1, ADMIN, USID)) && !print.equals(print(PORT, ODD, USID))
                && !print.equals(print(PORT, ADMIN, OTHER_USID)), "another port, account or installation gives another");
        for (String blank : Arrays.asList("", "  ", null)) {
            require(print(PORT, blank, USID).isEmpty() && print(PORT, ADMIN, blank).isEmpty(), "a blank input gives no fingerprint");
        }

        // No fingerprint never matches, not even an empty entry in the list.
        reset();
        hubAdmin(ADMIN, "Boss");
        Server server = new Server(PORT, ADMIN);
        Properties empty = new Properties();
        empty.setProperty("approved.6568." + ADMIN, "");
        Files.createDirectories(HUB_CONFIG);
        store(LIST, empty);
        TestPlayer blank = new TestPlayer(ADMIN, "", "Boss");
        server.admins.handleJoin(blank);
        server.admins.tick();
        require(!blank.admin, "a connection without a USID is never an admin");
        require(blank.messages.isEmpty() && server.requests().isEmpty(), "and is offered no code that could not be approved");

        // A UUID with + / and = survives as part of a key.
        reset();
        hubAdmin(ODD, "Odd");
        Server odd = new Server(PORT, ODD);
        TestPlayer player = odd.join(ODD, USID, "Odd");
        require(MatchAdmins.approve(odd.codeOf(player), "Mod (Discord)").equals("Approved: Odd (" + ODD + ") is an admin on match server 6568 now."),
                "an account with + / = in its UUID is approved");
        Properties list = list();
        require(list.size() == 1 && print(PORT, ODD, USID).equals(list.getProperty("approved.6568." + ODD)), "its key reads back as written");
        odd.admins.tick();
        require(player.admin, "and the match server finds it");
        Vars.netServer.admins.unAdminPlayer(ODD);
        MatchAdmins.dropDemoted(MatchAdmins.readList());
        require(list().isEmpty(), "and a demotion finds it");
        nothingLeaked(odd);
    }

    static void loadAloneStartsNothing() throws Exception {
        reset();
        hubAdmin(ADMIN, "Boss");
        Server server = new Server(PORT, ADMIN);
        TestPlayer flagged = new TestPlayer(STRANGER, OTHER_USID, "Flagged");
        flagged.admin = true;
        server.admins.load();
        require(server.polls.isEmpty(), "load starts no poll");
        require(flagged.admin, "load sets no flag");
        require(!Files.exists(server.requestsFile) && !Files.exists(LIST), "load writes nothing");
        require(console.stream().anyMatch(line -> line.endsWith(
                "Admins on match servers: only after an approval - /approve in Discord or 'approve' at the hub's console (1 account(s) may ask on this server).")), "load says who may ask");

        // On the hub the same call finds no list of who may ask.
        List<Runnable> hubPolls = new ArrayList<>();
        MatchAdmins.OnMatchServer hub = new MatchAdmins.OnMatchServer(HUB_CONFIG, Path.of(""), () -> 6567, hubPolls::add);
        hub.load();
        require(hubPolls.isEmpty() && flagged.admin, "on the hub load starts and sets nothing either");
        require(console.stream().anyMatch(line -> line.endsWith(
                "Admins on match servers: only after an approval - /approve in Discord or 'approve' at the hub's console (0 account(s) may ask on this server).")), "and says so");

        TestPlayer player = new TestPlayer(ADMIN, USID, "Boss");
        server.admins.handleJoin(player);
        server.admins.handleJoin(null);
        server.admins.handleJoin(player);
        require(server.polls.size() == 1, "the first join starts the poll, once");
        require(player.messages.size() == 2 && player.messages.get(0).equals(player.messages.get(1)),
                "a second join of the same installation repeats the same code");

        MatchAdmins.approve(server.codeOf(player), "Mod (Discord)");
        server.polls.get(0).run();
        require(player.admin && !flagged.admin, "what the poll runs is the look at the list");
    }

    // Not in the plan's list: whatever breaks inside, a join and a look end without admin and throw nothing.
    static void brokenPartsEndWithoutAdmin() throws Exception {
        reset();
        hubAdmin(ADMIN, "Boss");
        hubAdmin(ODD, "Odd");
        Server good = new Server(PORT, ADMIN, ODD);
        TestPlayer player = good.join(ADMIN, USID, "Boss");
        TestPlayer second = good.join(ODD, OTHER_USID, "Odd");
        MatchAdmins.approve(good.codeOf(player), "Mod (Discord)");
        MatchAdmins.approve(good.codeOf(second), "Mod (Discord)");

        // A player who cannot be told still gets the right flag, and so does everyone after them.
        player.deaf = true;
        good.admins.tick();
        require(player.admin && second.admin, "a line that cannot be sent stops nothing");
        Vars.netServer.admins.unAdminPlayer(ADMIN);
        Vars.netServer.admins.unAdminPlayer(ODD);
        MatchAdmins.dropDemoted(MatchAdmins.readList());
        good.admins.tick();
        require(!player.admin && !second.admin, "nor a taking away");
        player.deaf = false;

        hubAdmin(ADMIN, "Boss");
        player.remove();
        good.admins.tick();
        TestPlayer back = good.join(ADMIN, USID, "Boss");
        MatchAdmins.approve(good.codeOf(back), "Mod (Discord)");
        good.admins.tick();
        require(back.admin, "approved again to begin with");

        MatchAdmins.OnMatchServer broken = new MatchAdmins.OnMatchServer(
                HUB_CONFIG,
                good.folder,
                () -> { throw new IllegalStateException("port"); },
                task -> { throw new IllegalStateException("poll"); }
        );
        broken.load();
        broken.handleJoin(back);
        require(!back.admin, "a join that cannot tell its port ends without admin");
        back.admin = true;
        broken.tick();
        require(!back.admin, "and so does a look");

        Player bare = Player.create();
        bare.admin = true;
        good.admins.handleJoin(bare);
        require(!bare.admin, "a player without a connection is no admin");

        // The requests file cannot be written: no code is shown that the hub could not find.
        reset();
        hubAdmin(ADMIN, "Boss");
        Server blocked = new Server(PORT, ADMIN);
        Files.createDirectory(blocked.requestsFile);
        Files.writeString(blocked.requestsFile.resolve("in-the-way"), "a folder that is not empty cannot be replaced");
        TestPlayer unlucky = new TestPlayer(ADMIN, USID, "Boss");
        blocked.admins.handleJoin(unlucky);
        blocked.admins.tick();
        require(!unlucky.admin && unlucky.messages.isEmpty(), "a code that could not be written is not shown");
    }

    // The door is wired by load(): once, and only where the role property says that this is a match server.
    // Runs last: the listener stays for the rest of the run.
    static void doorListensOnAMatchServerOnly() throws Exception {
        reset();
        hubAdmin(ADMIN, "Boss");
        Server server = new Server(PORT, ADMIN);
        server.approveFirst(ADMIN, USID, "Boss");
        int[] looks = {0};
        MatchAdmins.OnMatchServer wired = new MatchAdmins.OnMatchServer(
                HUB_CONFIG, server.folder, () -> { looks[0]++; return PORT; }, task -> { });
        String role = System.getProperty("evict.duelWorker");

        try {
            // Without the property - the hub - load() listens to nothing.
            System.clearProperty("evict.duelWorker");
            wired.load();
            TestCon onHub = new TestCon(ADDRESS);
            Events.fire(new ConnectPacketEvent(onHub, packet(ADMIN, OTHER_USID, "Boss")));
            require(!onHub.kicked && onHub.kicks.isEmpty() && looks[0] == 0, "without the role property no connect is looked at");
            require(reportsOf("refused").isEmpty() && server.requests().isEmpty(), "and nothing is written");

            // With it, and load() called twice: one event, one kick, one report.
            System.setProperty("evict.duelWorker", "true");
            wired.load();
            wired.load();
            TestCon other = new TestCon(ADDRESS);
            Events.fire(new ConnectPacketEvent(other, packet(ADMIN, OTHER_USID, "Boss")));
            require(other.kicked && other.kicks.size() == 1, "on a match server the event reaches the door: one kick");
            String code = refusedCode(other);
            require(reportsOf("refused").size() == 1 && count(REFUSED_LINE_END) == 1 && server.requests().containsKey(code + ".uuid"),
                    "one report, one console line, one code");

            // A second listener would find that connection kicked already and hide. An approved installation
            // is not kicked, so every listener there is looks at it.
            int before = looks[0];
            TestCon real = new TestCon(OTHER_ADDRESS);
            Events.fire(new ConnectPacketEvent(real, packet(ADMIN, USID, "Boss")));
            require(!real.kicked && looks[0] == before + 1, "load() twice is one listener: a connect is looked at once");
        } finally {
            if (role == null) {
                System.clearProperty("evict.duelWorker");
            } else {
                System.setProperty("evict.duelWorker", role);
            }
        }
        require(Objects.equals(System.getProperty("evict.duelWorker"), role), "the role property is as it was");
        nothingLeaked(server);
    }

    // No line a player reads - chat or kick screen - holds a USID, a fingerprint or an address, no kick screen
    // holds the word add, and no file or console line holds a USID. A fingerprint is in the hub's list and the requests file only. An address is in
    // the match server's "Refused" console line and in a refused report only. The plugin logs no code. The
    // game's own line for a kick repeats the kick text with the address in front; that one is the game's.
    static void nothingLeaked(Server server) throws IOException {
        List<String> usids = List.of(USID_CORE, OTHER_USID_CORE, THIRD_USID_CORE, FOURTH_USID_CORE);
        List<String> prints = new ArrayList<>();
        for (int port = PORT; port <= PORT + 3; port++) {
            for (String uuid : List.of(ADMIN, ODD, STRANGER, UNSEEN)) {
                for (String usid : List.of(USID, OTHER_USID, THIRD_USID, FOURTH_USID)) prints.add(print(port, uuid, usid));
            }
        }

        List<String> read = new ArrayList<>();
        for (TestPlayer player : players) read.addAll(player.messages);
        for (TestCon con : everyConnection) {
            read.addAll(con.kicks);
            for (String screen : con.kicks) requireNoLineToType(screen);
        }
        for (String line : read) {
            for (String usid : usids) require(!line.contains(usid), "a line a player reads holds a USID: " + line);
            for (String start : ADDRESS_STARTS) require(!line.contains(start), "a line a player reads holds an address: " + line);
            for (String print : prints) require(!line.contains(print), "a line a player reads holds a fingerprint: " + line);
        }

        for (String line : console) {
            boolean gameKick = line.contains(GAME_KICK_LINE);
            boolean refusal = line.contains("[EvictMapGenerator] Refused ") && line.endsWith(": the account is approved here for another game installation.");
            for (String usid : usids) require(!line.contains(usid), "the console holds a USID: " + line);
            for (String print : prints) require(!line.contains(print), "the console holds a fingerprint: " + line);
            for (String start : ADDRESS_STARTS) require(gameKick || refusal || !line.contains(start), "a console line holds an address: " + line);
            for (String code : codes) require(gameKick || !line.contains(code), "a line of the plugin holds a code: " + line);
        }

        for (Path file : List.of(LIST, server.requestsFile)) {
            if (!Files.isRegularFile(file)) continue;
            String text = Files.readString(file);
            for (String usid : usids) require(!text.contains(usid), "a file holds a USID: " + file);
            for (String start : ADDRESS_STARTS) require(!text.contains(start), "a file holds an address: " + file);
        }

        for (Properties report : reportFiles()) {
            String text = report.toString();
            for (String usid : usids) require(!text.contains(usid), "a report holds a USID: " + text);
            for (String print : prints) require(!text.contains(print), "a report holds a fingerprint: " + text);
            for (String code : codes) require(!text.contains(code), "a report holds a code: " + text);
            for (String start : ADDRESS_STARTS) {
                require("refused".equals(report.getProperty("kind")) || !text.contains(start), "a report that is no refusal holds an address: " + text);
            }
        }
    }

    static String print(int port, String uuid, String usid) {
        return MatchAdmins.fingerprint(port, uuid, usid);
    }

    static String approve(String typed) {
        return MatchAdmins.approve(typed, "Mod (Discord)");
    }

    // The two steps another installation takes: the code alone meets the warning, then the word add counts.
    static String approveAnother(String code) {
        require(approve(code).startsWith("Nothing approved yet: "), "the code alone is answered with the warning first");
        return approve(code + " add");
    }

    // What the code of another installation is answered with before the word add counts.
    static String warning(String who, String name, int approved, String code) {
        return "Nothing approved yet: " + who + " already has " + approved + " approved game installation(s) on match server 6568,"
                + " and this code comes from another one. That is a second device or a fresh install - or somebody faking the account."
                + " Only when " + name + " has told you personally that it is theirs, send the code again with the word add: " + code + " add";
    }

    // The code on a kick screen; the screen has to be the refusal, word for word.
    static String refusedCode(TestCon con) {
        require(!con.kicks.isEmpty(), "the connection was kicked");
        Matcher screen = REFUSED_SCREEN.matcher(con.kicks.get(con.kicks.size() - 1));
        require(screen.matches(), "the kick screen reads as planned: " + con.kicks.get(con.kicks.size() - 1));
        codes.add(screen.group(1));
        return screen.group(1);
    }

    // A kick screen names neither the command nor the word add: whoever approves meets the warning first.
    // Codes are capital letters and digits, so the small word cannot be part of one.
    static void requireNoLineToType(String screen) {
        require(!screen.contains("add") && !screen.contains("/approve"), "a kick screen hands out no line to type: " + screen);
    }

    static ConnectPacket packet(String uuid, String usid, String name) {
        ConnectPacket packet = new ConnectPacket();
        packet.uuid = uuid;
        packet.usid = usid;
        packet.name = name;
        return packet;
    }

    // The time until which the game would refuse this account or address after a kick; 0 when there is none.
    static long kickTime(String uuid, String address) {
        return Vars.netServer.admins.getKickTime(uuid, address);
    }

    static long count(String text) {
        return count(text, true);
    }

    // Console lines that end with the text, or hold it anywhere.
    static long count(String text, boolean atTheEnd) {
        return console.stream().filter(line -> atTheEnd ? line.endsWith(text) : line.contains(text)).count();
    }

    static <T> T only(List<T> found) {
        require(found.size() == 1, "exactly one was expected: " + found);
        return found.get(0);
    }

    // The reports waiting for the hub, the oldest first, read without taking them away.
    static List<Properties> reportFiles() throws IOException {
        List<Properties> found = new ArrayList<>();
        if (!Files.isDirectory(REPORTS)) return found;
        try (var paths = Files.list(REPORTS)) {
            for (Path file : paths.filter(path -> path.getFileName().toString().endsWith(".report")).sorted().toList()) {
                found.add(load(file));
            }
        }
        return found;
    }

    static List<Properties> reportsOf(String kind) throws IOException {
        return reportFiles().stream().filter(report -> kind.equals(report.getProperty("kind"))).toList();
    }

    // What the hub's ban log would be handed now.
    static List<MatchAdmins.Report> drain() {
        List<MatchAdmins.Report> told = new ArrayList<>();
        MatchAdmins.drainReports(told::add);
        return told;
    }

    static void writeReport(int serial, String kind, String uuid, String name) throws IOException {
        Properties values = new Properties();
        values.setProperty("kind", kind);
        values.setProperty("port", Integer.toString(PORT));
        values.setProperty("uuid", uuid);
        values.setProperty("name", name);
        values.setProperty("address", ADDRESS);
        values.setProperty("actor", "");
        values.setProperty("count", "0");
        Files.createDirectories(REPORTS);
        store(REPORTS.resolve(String.format("%019d-%08d-test.report", 1000L, serial)), values);
    }

    static Object get(Object target, String name) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        return field.get(target);
    }

    static void set(Object target, String name, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    static Object getStatic(Class<?> owner, String name) throws Exception {
        Field field = owner.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(null);
    }

    static void hubAdmin(String uuid, String name) {
        Vars.netServer.admins.adminPlayer(uuid, "hub-usid");
        Vars.netServer.admins.getInfo(uuid).lastName = name;
    }

    static Properties list() throws IOException {
        return load(LIST);
    }

    static Properties load(Path file) throws IOException {
        Properties values = new Properties();
        if (!Files.exists(file)) return values;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            values.load(reader);
        }
        return values;
    }

    static void store(Path file, Properties values) throws IOException {
        try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            values.store(writer, "test");
        }
    }

    static void deleteTree(Path root) throws IOException {
        if (!Files.exists(root)) return;
        try (var paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.delete(path);
        }
    }

    // A fresh hub and no match server: no players, no files, no admins, an empty console.
    static void reset() throws IOException {
        for (TestPlayer player : new ArrayList<>(players)) player.remove();
        players.clear();
        connections.clear();
        everyConnection.clear();
        Groups.player.clear();
        deleteTree(HUB_CONFIG);
        deleteTree(Path.of("duel-workers"));
        for (Administration.PlayerInfo info : Vars.netServer.admins.getAdmins()) Vars.netServer.admins.unAdminPlayer(info.id);
        for (Administration.PlayerInfo info : Vars.netServer.admins.getBanned()) Vars.netServer.admins.unbanPlayerID(info.id);
        console.clear();
        codes.clear();
    }

    // One match server's folder and its half of MatchAdmins, with the poll caught instead of started.
    static final class Server {
        final Path folder;
        final Path status;
        final Path requestsFile;
        final List<Runnable> polls = new ArrayList<>();
        final MatchAdmins.OnMatchServer admins;

        Server(int port, String... mayAsk) throws IOException {
            folder = MatchFolder.dir(port).toPath();
            status = folder.resolve("status.properties");
            requestsFile = folder.resolve("admin-requests.properties");
            Files.createDirectories(folder.resolve("config"));
            Properties hint = new Properties();
            for (String uuid : mayAsk) hint.setProperty(uuid, "admin");
            store(folder.resolve("config/evict-admins.properties"), hint);
            alive();
            admins = new MatchAdmins.OnMatchServer(HUB_CONFIG, folder, () -> port, polls::add);
            admins.load();
        }

        // What a running match server does every second.
        void alive() throws IOException {
            Files.writeString(status, "state=running\n");
        }

        void label(String label) throws IOException {
            Properties handshake = new Properties();
            handshake.setProperty("label", label);
            store(folder.resolve(MatchHandshake.FILE_NAME), handshake);
        }

        TestPlayer join(String uuid, String usid, String name) {
            TestPlayer player = new TestPlayer(uuid, usid, name);
            admins.handleJoin(player);
            return player;
        }

        // A connect packet arriving at the door, from a connection that is no player yet.
        TestCon door(String uuid, String usid, String name, String address) {
            TestCon con = new TestCon(address);
            admins.atTheDoor(con, packet(uuid, usid, name));
            return con;
        }

        // The account's first installation: joins, is approved, is an admin, and leaves again.
        void approveFirst(String uuid, String usid, String name) {
            TestPlayer player = join(uuid, usid, name);
            require(approve(codeOf(player)).startsWith("Approved: "), "the first installation is approved");
            admins.tick();
            require(player.admin, "and is an admin");
            player.remove();
            admins.tick();
        }

        Properties requests() throws IOException {
            return load(requestsFile);
        }

        // The code in the last line the player read; that line has to be the offer, word for word.
        String codeOf(TestPlayer player) {
            require(!player.messages.isEmpty(), "the player was offered a code");
            Matcher line = CODE_LINE.matcher(player.messages.get(player.messages.size() - 1));
            require(line.matches(), "the offer reads as planned: " + player.messages.get(player.messages.size() - 1));
            codes.add(line.group(1));
            return line.group(1);
        }
    }

    // A connection as the game holds it: what it was kicked with is the kick screen its player reads.
    static final class TestCon extends NetConnection {
        final List<String> kicks = new ArrayList<>();

        TestCon(String address) {
            super(address);
            connections.add(this);
            everyConnection.add(this);
        }

        @Override public void send(Object packet, boolean reliable) {
            if (packet instanceof KickCallPacket kick) kicks.add(kick.reason);
        }

        @Override public void close() { }
    }

    static final class TestPlayer extends Player {
        final List<String> messages = new ArrayList<>();
        final TestCon link;
        boolean deaf;

        TestPlayer(String uuid, String usid, String nickname) {
            this(uuid, usid, nickname, ADDRESS);
        }

        TestPlayer(String uuid, String usid, String nickname, String address) {
            name = nickname;
            link = new TestCon(address);
            con = link;
            con.player = this;
            con.uuid = uuid;
            con.usid = usid;
            add();
            players.add(this);
        }

        @Override public void sendMessage(String message) {
            if (deaf) throw new IllegalStateException("cannot be told");
            messages.add(message);
        }

        // The game drops the connection with its player.
        @Override public void remove() {
            super.remove();
            connections.remove(link);
        }
    }
}
