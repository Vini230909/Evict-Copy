// Admins on a match server: nobody by default; a hub admin is approved in Discord or at the hub's console, per port and game installation.
package Extinction.matches;

import Extinction.Config;
import Extinction.bans.Bans;
import Extinction.players.Players;
import Extinction.shared.PluginLog;
import Extinction.shared.PropertiesFile;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.IntSupplier;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import arc.Core;
import arc.Events;
import arc.util.Strings;
import mindustry.Vars;
import mindustry.game.EventType.ConnectPacketEvent;
import mindustry.gen.Groups;
import mindustry.gen.Player;
import mindustry.net.Administration;
import mindustry.net.NetConnection;
import mindustry.net.Packets.ConnectPacket;

// The rules are in docs/GAMEPLAY.md, Matches, "Admins on a match server". Whatever goes wrong - a missing or
// unreadable file, an exception - ends without admin rights.
public final class MatchAdmins {

    // The hub's list of approvals, in the hub's config folder. Only the hub writes it; a match server reads it.
    static final String LIST_FILE_NAME = "evict-match-admins.properties";

    // A match server's open codes, in its own folder. The hub reads them when /approve is typed.
    static final String REQUESTS_FILE_NAME = "admin-requests.properties";

    // What the ban log is to be told, one file each, in the hub's config folder. Both roles write, the hub reads.
    static final String REPORTS_FOLDER_NAME = "evict-match-admin-reports";

    // Who may ask on a match server: the hub's admins at spawn (MatchFolder.provision). It grants nothing.
    private static final String MAY_ASK_FILE = "config/evict-admins.properties";

    // approved.<port>.<uuid> = <fingerprint> <fingerprint> <fingerprint>, in the order of approval.
    private static final String APPROVED = "approved.";

    // noted.<port>.<uuid> = <millis>: the ban log was told once that this hub admin plays there unapproved.
    private static final String NOTED = "noted.";

    // Game installations one account may have approved on one port.
    static final int MAX_INSTALLATIONS = 3;

    // Refused installations a match server keeps a code for, and how long after the last attempt.
    static final int MAX_REFUSED = 10;
    static final long REFUSED_CODE_MILLIS = 600_000L;

    // Reports the hub takes per look, and how many may wait before the rest is thrown away.
    private static final int REPORTS_PER_DRAIN = 20;
    private static final int MAX_WAITING_REPORTS = 200;

    // Without I, L, O, 0 and 1: the code is read off the game's chat and typed into Discord.
    private static final String CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 6;

    // A fingerprint is 32 bytes in Base64 without padding: 43 characters.
    private static final Pattern FINGERPRINT = Pattern.compile("[A-Za-z0-9+/]{43}");

    // A match server whose status file is older than this is gone; a code it left behind is not accepted.
    private static final long STATUS_FRESH_MILLIS = 10_000L;

    private static final int POLL_SECONDS = 2;

    private static final Path HUB_LIST = Path.of("config", LIST_FILE_NAME);
    private static final Path HUB_REPORTS = Path.of("config", REPORTS_FOLDER_NAME);

    private static final String COULD_NOT_SAVE = "Could not save the approval. Nothing changed.";
    private static final String COULD_NOT_FORGET = "Could not save. Nothing changed.";

    // What a refused connection reads; with a code, the code follows on a line of its own.
    private static final String REFUSED = "This admin account is approved on this match server for another game"
            + " installation, so this one cannot join with it.\n\nIs this your own second device, or a fresh install?";
    private static final String REFUSED_WITH_CODE = REFUSED + " Then give a Discord Administrator this code:\n";
    private static final String REFUSED_WITHOUT_CODE = REFUSED + " Join again in a moment to get a code.";
    private static final String OTHER_REMOVED =
            "Another game installation was connected with your account and has been removed. Join again now.";

    private static int reportSerial;

    // One open code as the hub found it in a match server's folder.
    private record Waiting(int port, String uuid, String fingerprint) {
    }

    // The codes approve has answered with its warning in this run of the hub, and what each stood for. Only
    // these are taken with the word add; a code that is no longer open is dropped.
    private static final Map<String, Waiting> warned = new HashMap<>();

    // The list a damaged value was last warned about: one warning per read of the list, not one per look at it.
    private static Properties warnedDamaged;

    // One line for the ban log. Port, address, actor and count are filled where the kind has them.
    public record Report(Kind kind, int port, String uuid, String name, String address, String actor, int count) {
    }

    public enum Kind {
        REFUSED, UNAPPROVED, APPROVED, REMOVED
    }

    private MatchAdmins() {
    }

    // Discord's /approve and the console's approve, on the hub's main thread: "CODE" or "CODE add". Returns the
    // reply. No line logged here holds the code.
    public static String approve(String typedCode, String actor) {
        String[] words = (typedCode == null ? "" : typedCode.trim().toUpperCase(Locale.ROOT)).split("\\s+");
        boolean add = words.length == 2 && "ADD".equals(words[1]);
        String code = words[0];

        if ((words.length != 1 && !add) || !isCode(code)) {
            return noSuchCode(actor);
        }

        Waiting found = null;
        int hits = 0;

        for (int offset = 0; offset < Config.duelMaxWorkers; offset++) {
            Waiting waiting = waiting(Config.duelServerPort + offset, code);

            if (waiting != null) {
                found = waiting;
                hits++;
            }
        }

        if (hits != 1) {
            return noSuchCode(actor);
        }

        String uuid = found.uuid();
        int port = found.port();
        Administration.PlayerInfo info = hubAdmin(uuid);

        if (info == null) {
            audit(actor, "Discord: @ tried /approve for @, which is not an admin on the hub.", actor, uuid);
            return "That account is not an admin on the hub, so it gets no admin rights on a match server.";
        }

        Properties list = readList();

        if (list == null) {
            return COULD_NOT_SAVE;
        }

        List<String> listed = installations(list, port, uuid);
        String name = info.plainLastName();
        String who = name + " (" + uuid + ")";

        if (listed.contains(found.fingerprint())) {
            return "That game installation is already approved on match server " + port + ".";
        }

        // The first installation is approved by the code alone; the word add would be a habit, so it is refused.
        if (listed.isEmpty()) {
            if (add) {
                return "This account has no approved game installation on match server " + port
                        + " yet. Send the code without the word add.";
            }

            list.setProperty(approvedKey(port, uuid), found.fingerprint());

            if (!write(HUB_LIST, list)) {
                return COULD_NOT_SAVE;
            }

            String label = matchLabel(port);

            report(HUB_REPORTS, new Report(Kind.APPROVED, port, uuid, info.lastName, "", actor, 1));
            PluginLog.info("@ approved @ (@) as an admin on match server @.", actor, name, uuid, port);

            return "Approved: " + who + " is an admin on match server " + port + " now"
                    + (label.isEmpty() ? "" : " (" + label + ")") + ".";
        }

        if (listed.size() >= MAX_INSTALLATIONS) {
            return who + " already has " + MAX_INSTALLATIONS + " approved game installations on match server " + port
                    + ", the most allowed. The server console can drop them all: approve forget " + uuid;
        }

        // Another installation of an approved account is the owner's second device or somebody faking the
        // account, so the code alone approves nothing, and the word add counts only after this warning.
        warned.entrySet().removeIf(entry -> !entry.getValue().equals(waiting(entry.getValue().port(), entry.getKey())));

        if (!add || !found.equals(warned.get(code))) {
            warned.put(code, found);

            return "Nothing approved yet: " + who + " already has " + listed.size()
                    + " approved game installation(s) on match server " + port + ", and this code comes from another one."
                    + " That is a second device or a fresh install - or somebody faking the account. Only when " + name
                    + " has told you personally that it is theirs, send the code again with the word add: " + code + " add";
        }

        listed.add(found.fingerprint());
        list.setProperty(approvedKey(port, uuid), String.join(" ", listed));

        if (!write(HUB_LIST, list)) {
            return COULD_NOT_SAVE;
        }

        warned.remove(code);
        report(HUB_REPORTS, new Report(Kind.APPROVED, port, uuid, info.lastName, "", actor, listed.size()));
        PluginLog.info(
                "@ approved another game installation of @ (@) on match server @ (@ now).",
                actor, name, uuid, port, listed.size()
        );

        return "Added: " + who + " now has " + listed.size() + " approved game installations on match server " + port + ".";
    }

    private static String noSuchCode(String actor) {
        audit(actor, "Discord: @ used /approve with a code no match server is waiting for.", actor);
        return "No match server is waiting for that code. The player gets a new one by rejoining the match.";
    }

    // The console's lines about a refused Discord /approve. The console prints its own answer, so it gets none.
    private static void audit(String actor, String line, Object... args) {
        if (!Bans.Origin.CONSOLE.equals(actor)) {
            PluginLog.info(line, args);
        }
    }

    // The game installations approved for an account on a port, in the order of approval. Never null. A value
    // holding anything that is no fingerprint is damaged and counts as no approval: read as "another
    // installation", it would turn the door against the account's real owner.
    static List<String> installations(Properties list, int port, String uuid) {
        List<String> found = new ArrayList<>();

        if (list == null || uuid == null) {
            return found;
        }

        for (String installation : list.getProperty(approvedKey(port, uuid), "").trim().split("\\s+")) {
            if (installation.isEmpty()) {
                continue;
            }

            if (!isFingerprint(installation)) {
                if (warnedDamaged != list) {
                    warnedDamaged = list;
                    PluginLog.warn(
                            "Match admins: the approvals stored for @ on port @ are damaged and count as none."
                                    + " A new approval replaces them.",
                            uuid, port
                    );
                }

                return new ArrayList<>();
            }

            found.add(installation);
        }

        return found;
    }

    // The shape fingerprint() gives: a SHA-256 in Base64 without padding.
    private static boolean isFingerprint(String text) {
        return FINGERPRINT.matcher(text).matches();
    }

    // The console's listing: one line per code a running match server waits with, and how to approve it.
    public static List<String> openCodes() {
        List<String> lines = new ArrayList<>();

        try {
            Properties list = readList();

            for (int offset = 0; offset < Config.duelMaxWorkers; offset++) {
                int port = Config.duelServerPort + offset;
                Properties requests = requests(port);

                if (requests == null) {
                    continue;
                }

                for (String key : new TreeSet<>(requests.stringPropertyNames())) {
                    if (!key.endsWith(".uuid")) {
                        continue;
                    }

                    String code = key.substring(0, key.length() - ".uuid".length());
                    String uuid = requests.getProperty(key, "").trim();
                    String fingerprint = requests.getProperty(code + ".fingerprint", "").trim();
                    List<String> listed = installations(list, port, uuid);

                    // A code nothing is waiting for any more: its installation was approved a moment ago.
                    if (!isCode(code) || uuid.isEmpty() || !isFingerprint(fingerprint) || listed.contains(fingerprint)) {
                        continue;
                    }

                    String known = Strings.stripColors(hubName(uuid)).trim();
                    String name = known.isEmpty() ? requests.getProperty(code + ".name", "").trim() : known;
                    String line = "  " + code + "  port " + port + "  " + (name.isEmpty() ? "unknown" : name)
                            + " (" + uuid + ")  - ";

                    if (hubAdmin(uuid) == null) {
                        lines.add(line + "not an admin on the hub: cannot be approved");
                    } else if (listed.isEmpty()) {
                        lines.add(line + "first approval on this port: approve " + code);
                    } else {
                        lines.add(line + "another game installation, " + listed.size()
                                + " approved on this port: approve " + code + " (you will be asked to confirm)");
                    }
                }
            }
        } catch (Exception exception) {
            failed("listing the open codes", exception);
        }

        return lines;
    }

    // The console's approve forget <uuid>: drops everything stored for one account, on every port. Never throws.
    public static String forget(String typedUuid) {
        try {
            String uuid = typedUuid == null ? "" : typedUuid.trim();

            if (!Players.isUuid(uuid)) {
                return "Use: approve forget <uuid> (the UUID is in the ban log and in 'playerinfo').";
            }

            Properties list = readList();

            if (list == null) {
                return COULD_NOT_FORGET;
            }

            int ports = 0;
            boolean stored = false;

            for (String key : new ArrayList<>(list.stringPropertyNames())) {
                if (uuid.equals(uuidOf(key))) {
                    list.remove(key);
                    stored = true;

                    if (key.startsWith(APPROVED)) {
                        ports++;
                    }
                }
            }

            if (!stored) {
                return "Nothing is stored for " + uuid + ".";
            }

            if (!write(HUB_LIST, list)) {
                return COULD_NOT_FORGET;
            }

            String name = Strings.stripColors(hubName(uuid)).trim();

            if (ports > 0) {
                report(HUB_REPORTS, new Report(Kind.REMOVED, 0, uuid, hubName(uuid), "", Bans.Origin.CONSOLE, 0));
            }

            return "Forgot the approvals of " + (name.isEmpty() ? "unknown" : name) + " (" + uuid + ") on " + ports
                    + " match-server port(s). Every game installation of that account needs /approve again.";
        } catch (Exception exception) {
            failed("forgetting an account's approvals", exception);
            return COULD_NOT_FORGET;
        }
    }

    // Hands the waiting reports to the ban log, the oldest first. Hub, main thread, once a second; never throws.
    // Without a sink (ban log off) they are deleted unread and nothing is remembered.
    public static void drainReports(Consumer<Report> sink) {
        try {
            List<Path> files = waitingReports();

            for (Path file : files.subList(0, Math.min(files.size(), REPORTS_PER_DRAIN))) {
                Properties values = sink == null ? null : read(file);

                // Deleted before it is handed on: a report that cannot be deleted must not be told every second.
                if (!delete(file) || values == null) {
                    continue;
                }

                try {
                    Report report = parse(values);

                    if (report != null && (report.kind() != Kind.UNAPPROVED || noteOnce(report))) {
                        sink.accept(report);
                    }
                } catch (Exception exception) {
                    failed("handing a report to the ban log", exception);
                }
            }
        } catch (Exception exception) {
            failed("reading the reports", exception);
        }
    }

    // Leaves the waiting reports unread for a later drainReports, 200 of them at most: the ban log's webhook
    // is broken and may be set anew. Hub, main thread, once a second; never throws.
    public static void holdReports() {
        try {
            waitingReports();
        } catch (Exception exception) {
            failed("reading the reports", exception);
        }
    }

    // The reports found waiting, the oldest first. More than 200: the rest is deleted, with one warning.
    private static List<Path> waitingReports() throws IOException {
        if (!Files.isDirectory(HUB_REPORTS)) {
            return List.of();
        }

        List<Path> files;

        try (Stream<Path> paths = Files.list(HUB_REPORTS)) {
            files = paths
                    .filter(path -> path.getFileName().toString().endsWith(".report"))
                    .sorted(Comparator.comparing(path -> path.getFileName().toString()))
                    .toList();
        }

        if (files.size() > MAX_WAITING_REPORTS) {
            int dropped = 0;

            for (Path file : files.subList(MAX_WAITING_REPORTS, files.size())) {
                if (delete(file)) {
                    dropped++;
                }
            }

            if (dropped > 0) {
                PluginLog.warn("Match admins: @ report(s) dropped - too many at once.", dropped);
            }
        }

        return files;
    }

    private static boolean delete(Path file) {
        try {
            Files.deleteIfExists(file);
            return true;
        } catch (IOException | RuntimeException exception) {
            PluginLog.err("Could not delete @: @", file, exception.getMessage());
            return false;
        }
    }

    // Null for a file that is no report.
    private static Report parse(Properties values) {
        String uuid = values.getProperty("uuid", "").trim();
        Kind kind = null;

        for (Kind known : Kind.values()) {
            if (known.name().equalsIgnoreCase(values.getProperty("kind", "").trim())) {
                kind = known;
            }
        }

        if (kind == null || uuid.isEmpty()) {
            return null;
        }

        return new Report(
                kind,
                (int) MatchReports.parseLong(values.getProperty("port")),
                uuid,
                values.getProperty("name", ""),
                values.getProperty("address", ""),
                values.getProperty("actor", ""),
                (int) MatchReports.parseLong(values.getProperty("count"))
        );
    }

    // "A hub admin plays unapproved" is told once per account and port: only for an account that is a hub admin
    // now and has no approval there, and only after noted.<port>.<uuid> is on disk.
    private static boolean noteOnce(Report report) {
        Properties list = readList();
        String key = NOTED + report.port() + "." + report.uuid();

        if (list == null || hubAdmin(report.uuid()) == null || list.containsKey(key)
                || !installations(list, report.port(), report.uuid()).isEmpty()) {
            return false;
        }

        list.setProperty(key, Long.toString(System.currentTimeMillis()));
        return write(HUB_LIST, list);
    }

    // One report file, named so that the hub reads them in the order they were written. Never throws.
    private static boolean report(Path folder, Report report) {
        try {
            Properties values = new Properties();

            values.setProperty("kind", report.kind().name().toLowerCase(Locale.ROOT));
            values.setProperty("port", Integer.toString(report.port()));
            values.setProperty("uuid", report.uuid() == null ? "" : report.uuid());
            values.setProperty("name", report.name() == null ? "" : report.name());
            values.setProperty("address", report.address() == null ? "" : report.address());
            values.setProperty("actor", report.actor() == null ? "" : report.actor());
            values.setProperty("count", Integer.toString(report.count()));

            String file = String.format(
                    "%019d-%08d-%s.report", System.currentTimeMillis(), reportSerial++, UUID.randomUUID()
            );

            return write(folder.resolve(file), values);
        } catch (Exception exception) {
            failed("writing a report for the ban log", exception);
            return false;
        }
    }

    private static boolean isCode(String code) {
        if (code.length() != CODE_LENGTH) {
            return false;
        }

        for (int index = 0; index < code.length(); index++) {
            if (CODE_ALPHABET.indexOf(code.charAt(index)) < 0) {
                return false;
            }
        }

        return true;
    }

    // What a running match server on this port holds for the code, or null. A request whose fingerprint has
    // not the shape of one is no request: it must never reach the hub's list.
    private static Waiting waiting(int port, String code) {
        Properties requests = requests(port);

        if (requests == null) {
            return null;
        }

        String uuid = requests.getProperty(code + ".uuid", "").trim();
        String fingerprint = requests.getProperty(code + ".fingerprint", "").trim();

        return uuid.isEmpty() || !isFingerprint(fingerprint) ? null : new Waiting(port, uuid, fingerprint);
    }

    // The open codes of the match server on this port; null when none is running there or the file is unreadable.
    private static Properties requests(int port) {
        File folder = MatchFolder.dir(port);
        File status = new File(folder, "status.properties");

        if (!status.exists() || System.currentTimeMillis() - status.lastModified() > STATUS_FRESH_MILLIS) {
            return null;
        }

        return read(new File(folder, REQUESTS_FILE_NAME).toPath());
    }

    // The hub's own record of the account while it is an admin on the hub, else null. Main thread.
    private static Administration.PlayerInfo hubAdmin(String uuid) {
        Administration.PlayerInfo info = Vars.netServer.admins.getInfoOptional(uuid);
        return info != null && info.admin ? info : null;
    }

    // The account's last name on the hub, colour tags and all; empty when the hub never saw it join.
    private static String hubName(String uuid) {
        Administration.PlayerInfo info = Vars.netServer.admins.getInfoOptional(uuid);

        // "<unknown>" is what the game puts into a record it made for an account that never joined.
        return info == null || info.lastName == null || "<unknown>".equals(info.lastName) ? "" : info.lastName;
    }

    // The match's label from its handshake, colours stripped; empty when there is none to read.
    private static String matchLabel(int port) {
        try {
            File handshake = new File(MatchFolder.dir(port), MatchHandshake.FILE_NAME);
            return Strings.stripColors(MatchHandshake.read(handshake).label).trim();
        } catch (Exception exception) {
            return "";
        }
    }

    // The hub's list as it is on disk: empty when there is none yet, null when it cannot be read. Any thread.
    static Properties readList() {
        return read(HUB_LIST);
    }

    // Takes everything stored for accounts that are no longer admins on the hub. Hub, main thread; never throws.
    static void dropDemoted(Properties list) {
        try {
            if (list == null || list.isEmpty() || Vars.netServer == null || Vars.netServer.admins == null) {
                return;
            }

            Set<String> demoted = new LinkedHashSet<>();

            for (String key : list.stringPropertyNames()) {
                String uuid = uuidOf(key);

                if (uuid != null && hubAdmin(uuid) == null) {
                    demoted.add(uuid);
                }
            }

            if (demoted.isEmpty()) {
                return;
            }

            // Read again: the list handed in may be a second old, and an approval made since must not be lost.
            Properties current = readList();

            if (current == null) {
                return;
            }

            // The accounts that had an approval; a note alone goes without a word.
            Set<String> dropped = new LinkedHashSet<>();
            boolean changed = false;

            for (String key : new ArrayList<>(current.stringPropertyNames())) {
                String uuid = uuidOf(key);

                if (uuid != null && demoted.contains(uuid)) {
                    current.remove(key);
                    changed = true;

                    if (key.startsWith(APPROVED)) {
                        dropped.add(uuid);
                    }
                }
            }

            if (!changed || !write(HUB_LIST, current)) {
                return;
            }

            for (String uuid : dropped) {
                PluginLog.info("Approvals of @ removed: no longer an admin on the hub.", uuid);
                report(HUB_REPORTS, new Report(Kind.REMOVED, 0, uuid, hubName(uuid), "", "", 0));
            }
        } catch (Exception exception) {
            failed("dropping the approvals of demoted admins", exception);
        }
    }

    // Names one game installation on one port without storing its USID. A blank input gives "", which never matches.
    static String fingerprint(int port, String uuid, String usid) {
        if (uuid == null || uuid.isBlank() || usid == null || usid.isBlank()) {
            return "";
        }

        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest((port + "\n" + uuid + "\n" + usid).getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().withoutPadding().encodeToString(hash);
        } catch (Exception exception) {
            return "";
        }
    }

    // The game makes a player an admin at connect from its own list, so a match server empties it at start.
    // Never on the hub: there this is the list of the hub's admins. One caller, Referee.install.
    public static void emptyGameAdminList() {
        if (Vars.netServer == null || Vars.netServer.admins == null) {
            return;
        }

        int removed = 0;

        for (Administration.PlayerInfo info : Vars.netServer.admins.getAdmins()) {
            if (info != null && info.id != null && Vars.netServer.admins.unAdminPlayer(info.id)) {
                removed++;
            }
        }

        if (removed > 0) {
            PluginLog.info("Removed @ admin(s) from this match server's own admin list.", removed);
        }
    }

    private static String approvedKey(int port, String uuid) {
        return APPROVED + port + "." + uuid;
    }

    // The account a key of the hub's list belongs to, or null for a key that is neither an approval nor a note.
    private static String uuidOf(String key) {
        String prefix = key.startsWith(APPROVED) ? APPROVED : key.startsWith(NOTED) ? NOTED : null;

        if (prefix == null) {
            return null;
        }

        int dot = key.indexOf('.', prefix.length());
        return dot < 0 ? null : key.substring(dot + 1);
    }

    // Empty when the file is missing, null when it cannot be read: null must never read as "nobody is listed".
    private static Properties read(Path file) {
        Properties values = new Properties();

        try {
            if (!Files.exists(file)) {
                return values;
            }

            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                values.load(reader);
            }

            return values;
        } catch (IOException | RuntimeException exception) {
            PluginLog.err("Could not read @: @", file, exception.getMessage());
            return null;
        }
    }

    // Through a temporary file and a move: the reader in the other process never sees half a file.
    private static boolean write(Path file, Properties values) {
        Path temporary = null;

        try {
            Path parent = file.toAbsolutePath().getParent();
            Files.createDirectories(parent);
            temporary = Files.createTempFile(parent, "evict-match-admins-", ".tmp");

            try (Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                values.store(writer, "Extinction match admins - see docs/GAMEPLAY.md, Admins on a match server.");
            }

            try {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException unavailable) {
                Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING);
            }

            return true;
        } catch (IOException | RuntimeException exception) {
            PluginLog.err("Could not write @: @", file, exception.getMessage());
            return false;
        } finally {
            if (temporary != null) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException ignored) {
                }
            }
        }
    }

    private static void failed(String what, Exception exception) {
        PluginLog.err("Match admins: " + what + " failed.", exception);
    }

    // The match server's half: who may ask, the door, the open codes, and every connected player's admin flag.
    static final class OnMatchServer {

        // The code one player was shown, and the installation it stands for.
        private record Request(String code, String fingerprint, String name) {
        }

        // The code a refused installation was shown on its kick screen, and when it last tried.
        private static final class Refused {
            final String code;
            final String fingerprint;
            final String uuid;
            final String name;
            long lastAttemptMillis;

            Refused(String code, String fingerprint, String uuid, String name) {
                this.code = code;
                this.fingerprint = fingerprint;
                this.uuid = uuid;
                this.name = name;
            }
        }

        private final Path hubList;
        private final Path reports;
        private final Path requestsFile;
        private final File mayAskFile;

        // Asked every time, never kept: the hub types the port in after start-up.
        private final IntSupplier port;

        private final Consumer<Runnable> every;

        private final Set<String> mayAsk = new HashSet<>();

        // UUID -> open code, for connected players only. The requests file is this map and the next written out.
        private final Map<String, Request> open = new LinkedHashMap<>();

        // "uuid|address" -> the code of the installation refused from there, the oldest first.
        private final Map<String, Refused> refused = new LinkedHashMap<>();

        // Accounts whose first offer in this run was reported to the hub.
        private final Set<String> reportedUnapproved = new HashSet<>();

        // When the last refusals were reported, the oldest first, and when the console last said that the
        // limit was reached.
        private final ArrayDeque<Long> reportedRefusals = new ArrayDeque<>();
        private long limitSaidMillis;

        private final SecureRandom random = new SecureRandom();

        private boolean doorRegistered;
        private boolean pollStarted;
        private boolean requestsChanged;

        // The hub's config folder lies two folders up from duel-workers/duel-<port>/.
        OnMatchServer() {
            this(
                    Path.of("..", "..", "config"),
                    Path.of(""),
                    () -> Administration.Config.port.num(),
                    OnMatchServer::everyTwoSeconds
            );
        }

        OnMatchServer(
                Path hubConfig,
                Path ownFolder,
                IntSupplier port,
                Consumer<Runnable> every
        ) {
            this.hubList = hubConfig.resolve(LIST_FILE_NAME);
            this.reports = hubConfig.resolve(REPORTS_FOLDER_NAME);
            this.requestsFile = ownFolder.resolve(REQUESTS_FILE_NAME);
            this.mayAskFile = ownFolder.resolve(MAY_ASK_FILE).toFile();
            this.port = port;
            this.every = every;
        }

        // Real time, on the main thread: a match server's game is paused while it waits for its players.
        private static void everyTwoSeconds(Runnable task) {
            ScheduledExecutorService scheduler =
                    Executors.newSingleThreadScheduledExecutor(runnable -> {
                        Thread thread = new Thread(runnable, "evict-match-admins");
                        thread.setDaemon(true);
                        return thread;
                    });

            scheduler.scheduleAtFixedRate(
                    () -> Core.app.post(task),
                    POLL_SECONDS,
                    POLL_SECONDS,
                    TimeUnit.SECONDS
            );
        }

        // Runs on the hub too, at start-up: it only reads who may ask. No poll is started and no flag is set.
        // On a match server it also puts the door in front of the game's connect handler, once.
        void load() {
            mayAsk.clear();

            try {
                mayAsk.addAll(PropertiesFile.load(mayAskFile).stringPropertyNames());
            } catch (RuntimeException exception) {
                PluginLog.err("Could not read @: @", mayAskFile.getPath(), exception.getMessage());
            }

            PluginLog.info(
                    "Admins on match servers: only after an approval - /approve in Discord or 'approve' at the hub's"
                            + " console (@ account(s) may ask on this server).",
                    mayAsk.size()
            );

            if (!doorRegistered && "true".equals(System.getProperty("evict.duelWorker"))) {
                doorRegistered = true;
                Events.on(ConnectPacketEvent.class, event -> atTheDoor(event.connection, event.packet));
            }
        }

        // The door: a connection that claims an account approved on this port from a game installation that is
        // not approved is turned away before it is a player. Without a readable list holding an approval for
        // this port and account it does nothing. Never throws: it runs inside the game's connect handler.
        void atTheDoor(NetConnection con, ConnectPacket packet) {
            try {
                if (con == null || packet == null || con.kicked || packet.uuid == null || packet.usid == null) {
                    return;
                }

                String uuid = packet.uuid;

                // A banned account reads the ban screen, which listens after this.
                if (Vars.netServer.admins.isIDBanned(uuid)) {
                    return;
                }

                Properties list = read(hubList);

                if (list == null) {
                    return;
                }

                int ownPort = port.getAsInt();
                List<String> listed = installations(list, ownPort, uuid);

                if (listed.isEmpty()) {
                    return;
                }

                if (!listed.contains(fingerprint(ownPort, uuid, packet.usid))) {
                    refuse(con, packet.name, uuid, packet.usid);
                    return;
                }

                // An approved installation arrives while another one sits on the account. The game would answer
                // "already connected" for as long as that one stays, so it goes, and this one joins again.
                boolean removed = false;

                for (NetConnection other : Vars.net.getConnections()) {
                    if (other == null || other == con || other.kicked || !uuid.equals(other.uuid)
                            || listed.contains(fingerprint(ownPort, uuid, other.usid))) {
                        continue;
                    }

                    refuse(other, other.player == null ? "" : other.player.name, uuid, other.usid);
                    removed = true;
                }

                if (removed) {
                    con.kick(OTHER_REMOVED, 0);
                }
            } catch (Exception exception) {
                failed("the check at the door", exception);
            }
        }

        // Turns one connection away, with a code for a Discord Administrator on the kick screen. The ban log and
        // the console hear of an account and address once while the code lives (mayReportRefusal). Never throws.
        // The kick is always kick(text, 0): kick time on the account or the address would lock its real owner out.
        private void refuse(NetConnection con, String name, String uuid, String usid) {
            if (con == null || con.kicked) {
                return;
            }

            String text = REFUSED_WITHOUT_CODE;

            try {
                // The code has to die ten minutes later even when nobody ever joins.
                startPoll();

                int ownPort = port.getAsInt();
                String installation = fingerprint(ownPort, uuid, usid);
                String key = uuid + "|" + con.address;
                Refused entry = refused.get(key);
                boolean first = entry == null;
                long now = System.currentTimeMillis();

                if (first && refused.size() >= MAX_REFUSED) {
                    refused.remove(refused.keySet().iterator().next());
                }

                // The same installation keeps its code; another one from that address takes the entry over.
                if (first || !entry.fingerprint.equals(installation)) {
                    entry = new Refused(newCode(), installation, uuid, plain(name));
                    refused.put(key, entry);
                    requestsChanged = true;
                }

                entry.lastAttemptMillis = now;

                // Another attempt with the code it has already changes nothing in the file.
                boolean written = !requestsChanged || writeRequests();

                if (first && mayReportRefusal(now)) {
                    report(reports, new Report(Kind.REFUSED, ownPort, uuid, entry.name, con.address, "", 0));
                    PluginLog.info(
                            "Refused @ (@) from @: the account is approved here for another game installation.",
                            entry.name, uuid, con.address
                    );
                }

                if (written && !installation.isEmpty()) {
                    text = REFUSED_WITH_CODE + entry.code;
                }
            } catch (Exception exception) {
                failed("refusing another game installation", exception);
            }

            try {
                con.kick(text, 0);
            } catch (Exception exception) {
                failed("kicking a refused connection", exception);
            }
        }

        // True when one more refusal may be told to the ban log and the console now: MAX_REFUSED per
        // REFUSED_CODE_MILLIS at most. A pair pushed out of the ten codes counts as new at its next attempt, so
        // the codes alone bound nothing. Past the limit the console says so, once per REFUSED_CODE_MILLIS.
        private boolean mayReportRefusal(long now) {
            while (!reportedRefusals.isEmpty() && now - reportedRefusals.peekFirst() > REFUSED_CODE_MILLIS) {
                reportedRefusals.removeFirst();
            }

            if (reportedRefusals.size() < MAX_REFUSED) {
                reportedRefusals.addLast(now);
                return true;
            }

            if (now - limitSaidMillis > REFUSED_CODE_MILLIS) {
                limitSaidMillis = now;
                PluginLog.warn(
                        "Match admins: @ refusals reported within @ minutes, the limit - further ones are refused"
                                + " without a report or a console line.",
                        MAX_REFUSED, REFUSED_CODE_MILLIS / 60_000L
                );
            }

            return false;
        }

        // A name as a connect packet carries it, before the game has cut and cleaned it: one line, no colours,
        // no longer than the game lets a name be.
        private static String plain(String name) {
            String plain = name == null ? "" : Strings.stripColors(name).replaceAll("\\p{Cntrl}", " ").trim();
            return plain.length() > Vars.maxNameLength ? plain.substring(0, Vars.maxNameLength) : plain;
        }

        // A join on the match server: admin at once when approved earlier, else a code for whoever may ask.
        // Never throws: the plugin's join handler calls it unguarded.
        void handleJoin(Player player) {
            startPoll();

            try {
                if (player == null) {
                    return;
                }

                Properties list = read(hubList);

                settle(player, list, false);

                if (player.admin) {
                    return;
                }

                // Only when the door could not read the list at his connect, or he connected before the account
                // was approved on this port.
                if (otherInstallation(player, list)) {
                    refuse(player.con, player.name, player.uuid(), player.usid());
                } else if (mayAsk.contains(player.uuid())) {
                    offer(player);
                }
            } catch (Exception exception) {
                failed("handling a join", exception);
            }
        }

        // Every 2 s on the main thread: each player's flag follows the hub's list, and codes nobody needs go.
        // Never throws: an exception on the game loop stops the server.
        void tick() {
            try {
                Properties list = read(hubList);
                List<Player> players = new ArrayList<>();
                Set<String> connected = new HashSet<>();

                Groups.player.each(player -> {
                    if (player != null) {
                        players.add(player);
                        connected.add(player.uuid());
                    }
                });

                // A code dies when its player leaves.
                if (open.keySet().removeIf(uuid -> !connected.contains(uuid))) {
                    requestsChanged = true;
                }

                for (Player player : players) {
                    settle(player, list, true);
                }

                for (Player player : players) {
                    if (player.admin && open.remove(player.uuid()) != null) {
                        requestsChanged = true;
                    }
                }

                // Somebody the door did not catch: connected on an approved account from another installation.
                for (Player player : players) {
                    if (!player.admin && otherInstallation(player, list)) {
                        refuse(player.con, player.name, player.uuid(), player.usid());
                    }
                }

                long now = System.currentTimeMillis();

                if (refused.values().removeIf(entry -> now - entry.lastAttemptMillis > REFUSED_CODE_MILLIS)) {
                    requestsChanged = true;
                }

                if (requestsChanged) {
                    writeRequests();
                }
            } catch (Exception exception) {
                failed("the check every " + POLL_SECONDS + " seconds", exception);
            }
        }

        private void startPoll() {
            if (pollStarted) {
                return;
            }

            try {
                every.accept(this::tick);
                pollStarted = true;
            } catch (Exception exception) {
                failed("starting the check every " + POLL_SECONDS + " seconds", exception);
            }
        }

        // The only place in the plugin that sets a player's admin flag: it becomes what the hub's list says,
        // whatever it was. Never throws.
        private void settle(Player player, Properties list, boolean tell) {
            boolean approved = approved(player, list);
            boolean was = player.admin;

            player.admin = approved;

            if (was == approved) {
                return;
            }

            try {
                if (approved) {
                    PluginLog.info("@ (@) is an admin here.", player.plainName(), player.uuid());

                    if (tell) {
                        player.sendMessage("[green]You are an admin on this match server now.[]");
                    }
                } else {
                    PluginLog.info("@ (@) is no longer an admin here.", player.plainName(), player.uuid());

                    if (tell) {
                        player.sendMessage("[scarlet]You are no longer an admin on this match server.[]");
                    }
                }
            } catch (Exception exception) {
                failed("telling about a change of admin rights", exception);
            }
        }

        // Approved: the hub named the account at spawn, and its list holds this very installation for this port.
        private boolean approved(Player player, Properties list) {
            try {
                if (list == null || player.con == null) {
                    return false;
                }

                String uuid = player.uuid();

                if (uuid == null || !mayAsk.contains(uuid)) {
                    return false;
                }

                int ownPort = port.getAsInt();
                String installation = fingerprint(ownPort, uuid, player.usid());

                return !installation.isEmpty() && installations(list, ownPort, uuid).contains(installation);
            } catch (Exception exception) {
                return false;
            }
        }

        // True for a connected player whose account has approved installations on this port, his not among them.
        // Never throws.
        private boolean otherInstallation(Player player, Properties list) {
            try {
                if (list == null || player.con == null || player.con.kicked || player.uuid() == null) {
                    return false;
                }

                int ownPort = port.getAsInt();
                List<String> listed = installations(list, ownPort, player.uuid());

                return !listed.isEmpty() && !listed.contains(fingerprint(ownPort, player.uuid(), player.usid()));
            } catch (Exception exception) {
                return false;
            }
        }

        // Shows a hub admin the code for Discord. The line is sent only once the hub can find the code.
        private void offer(Player player) {
            String uuid = player.uuid();
            int ownPort = port.getAsInt();
            String installation = fingerprint(ownPort, uuid, player.usid());

            if (installation.isEmpty()) {
                return;
            }

            Request request = open.get(uuid);

            if (request == null || !request.fingerprint().equals(installation)) {
                request = new Request(newCode(), installation, player.plainName());
                open.put(uuid, request);
            }

            if (!writeRequests()) {
                open.remove(uuid);
                requestsChanged = true;
                return;
            }

            player.sendMessage(
                    "[accent]You are a normal player on this match server. For admin rights here: [white]/approve "
                            + request.code() + "[accent] in Discord.[]"
            );
            PluginLog.info("Admin code offered to @ (@).", player.plainName(), uuid);

            // The ban log hears of it once; the hub decides whether it is news (noteOnce).
            if (!reportedUnapproved.contains(uuid)
                    && report(reports, new Report(Kind.UNAPPROVED, ownPort, uuid, player.plainName(), "", "", 0))) {
                reportedUnapproved.add(uuid);
            }
        }

        // A code neither a waiting player nor a refused installation holds.
        private String newCode() {
            while (true) {
                StringBuilder code = new StringBuilder(CODE_LENGTH);

                for (int index = 0; index < CODE_LENGTH; index++) {
                    code.append(CODE_ALPHABET.charAt(random.nextInt(CODE_ALPHABET.length())));
                }

                String candidate = code.toString();

                if (open.values().stream().noneMatch(request -> request.code().equals(candidate))
                        && refused.values().stream().noneMatch(entry -> entry.code.equals(candidate))) {
                    return candidate;
                }
            }
        }

        // <code>.uuid, <code>.fingerprint, <code>.name for every open code, a refused installation's too.
        private boolean writeRequests() {
            Properties values = new Properties();

            for (Map.Entry<String, Request> entry : open.entrySet()) {
                Request request = entry.getValue();

                values.setProperty(request.code() + ".uuid", entry.getKey());
                values.setProperty(request.code() + ".fingerprint", request.fingerprint());
                values.setProperty(request.code() + ".name", request.name());
            }

            for (Refused entry : refused.values()) {
                values.setProperty(entry.code + ".uuid", entry.uuid);
                values.setProperty(entry.code + ".fingerprint", entry.fingerprint);
                values.setProperty(entry.code + ".name", entry.name);
            }

            if (!write(requestsFile, values)) {
                return false;
            }

            requestsChanged = false;
            return true;
        }
    }
}
