// Plays a scripted round inside a running dedicated server and writes what happened into round.txt.
// Loaded once by the console (see compare.ps1), the same file for every jar. It names no class of the round:
// a part is found among the fields of the mod's main object, a piece of state by its field name in whichever
// part has it - or whichever object of the round a part holds -, a question by the public method of that name
// in a part. What a scene may call is the object R below.
var R = (function () {
    var System = java.lang.System;
    var NetConnection = Packages.mindustry.net.NetConnection;
    var NetServer = Packages.mindustry.core.NetServer;
    var CoreBuild = Packages.mindustry.world.blocks.storage.CoreBlock.CoreBuild;
    var EventType = Packages.mindustry.game.EventType;
    var mainThread = java.lang.Thread.currentThread();
    var matchServer = "true".equals(System.getProperty("evict.duelWorker"));

    var FALLEN = 14;
    var NOBODY = 0;

    var api = {};
    var transcript = new Fi("round.txt");
    var recording = false;
    var pending = [];           // lines of the step that is running, in the order things happened
    var seenLog = [];           // the log lines of the step that is running, for conditions that wait for one
    var offThread = new java.util.concurrent.ConcurrentLinkedQueue();
    var players = [];           // the scripted players, in the order of their first join
    var steps = [];
    var sceneName = "";
    var stepIndex = -1;
    var waiting = null;
    var roundAtStepStart = 0;
    var finished = false;

    // ------------------------------------------------------------------ the transcript

    // What a clock decides is masked here, in the transcript, so two runs of one jar give the same bytes.
    function masked(text) {
        return String(text)
            .replace(/(Round time: (?:\[[a-z]*\])*)(?:\d+h )?(?:\d+m )?\d+s/g, "$1<time>")
            .replace(/(first-join time: (?:\[[a-z]*\])*)(?:\d+h )?(?:\d+m )?\d+s/g, "$1<time>")
            .replace(/time = \d+/g, "time = <seconds>")
            .replace(/Prepared random seed -?\d+/g, "Prepared random seed <seed>");
    }

    function oneLine(text) {
        return masked(text).replace(/\u001b\[[0-9;]*m/g, "").replace(/\r/g, "").replace(/\n/g, "\\n");
    }

    function emit(line) {
        if (recording) pending.push(line);
    }

    function flush() {
        if (pending.length == 0) return;
        transcript.writeString(pending.join("\n") + "\n", true);
        pending = [];
    }

    // ------------------------------------------------------------------ the log

    var serverLogger = Log.logger;

    function logged(level, text, where) {
        var line = oneLine(text);
        // The numbers a hub prints about itself once a minute.
        if (line.indexOf("[EvictMapGenerator] metrics") >= 0) return;
        // Our own marks are for the console, not for the comparison.
        if (line.indexOf("__ROUND__") >= 0) return;
        seenLog.push(line);
        emit("  log " + String(level).charAt(0).toUpperCase() + where + " " + line);
    }

    Log.logger = new Packages.arc.util.Log.LogHandler({
        log: function (level, text) {
            serverLogger.log(level, text);
            if (java.lang.Thread.currentThread() == mainThread) {
                logged(level, text, "");
            } else {
                offThread.add([String(level), String(text)]);
            }
        }
    });

    // ------------------------------------------------------------------ the plugin's parts

    var main = null;
    Vars.mods.list().each(function (mod) {
        if (mod.main != null && mod.main.getClass().getName().startsWith("Extinction.")) main = mod.main;
    });

    function declaredField(object, name) {
        var type = object.getClass();
        while (type != null) {
            try {
                var field = type.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (missing) {
                type = type.getSuperclass();
            }
        }
        return null;
    }

    // The plugin's parts: every field of the main object that holds an object of the plugin.
    function parts() {
        var result = [];
        var fields = main.getClass().getDeclaredFields();
        for (var i = 0; i < fields.length; i++) {
            if (!fields[i].getType().getName().startsWith("Extinction.")) continue;
            fields[i].setAccessible(true);
            var part = fields[i].get(main);
            if (part != null) result.push(part);
        }
        return result;
    }

    // One part, by the name of the main object's field that holds it.
    function part(fieldName) {
        var field = declaredField(main, fieldName);
        if (field == null) throw "the plugin has no part " + fieldName;
        return field.get(main);
    }

    function isOurs(type) {
        return String(type.getName()).indexOf("Extinction.") == 0;
    }

    // A class of the round itself, not one nested in another: Teams, Hexes, RoundTime and their like.
    function isRoundClass(type) {
        var name = String(type.getName());
        return name.indexOf("Extinction.round.") == 0 && name.indexOf("$") < 0;
    }

    // Every object of the plugin that can be reached from the main object: from object to object through the
    // fields of the plugin's own classes, what a lambda holds included. Not through lists, maps or arrays, not
    // through static fields, and not into the game's own objects.
    function reachable() {
        var seen = new java.util.IdentityHashMap();
        var found = [];
        var queue = [main];
        seen.put(main, java.lang.Boolean.TRUE);
        while (queue.length > 0) {
            var object = queue.shift();
            found.push(object);
            for (var type = object.getClass(); type != null && isOurs(type); type = type.getSuperclass()) {
                var fields = type.getDeclaredFields();
                for (var i = 0; i < fields.length; i++) {
                    if (java.lang.reflect.Modifier.isStatic(fields[i].getModifiers())) continue;
                    if (fields[i].getType().isPrimitive()) continue;
                    var held;
                    try {
                        fields[i].setAccessible(true);
                        held = fields[i].get(object);
                    } catch (closed) {
                        continue;
                    }
                    if (held == null || typeof held != "object" || typeof held.getClass != "function") continue;
                    if (!isOurs(held.getClass()) || seen.containsKey(held)) continue;
                    seen.put(held, java.lang.Boolean.TRUE);
                    queue.push(held);
                }
            }
        }
        return found;
    }

    // Where a field of state is looked for: the parts, and every object of a round class reachable from them -
    // a part may hold a part. Found anew before each step and before each state; the conditions between use it.
    var holdersNow = null;

    function holders() {
        if (holdersNow == null) {
            var result = parts();
            var known = new java.util.IdentityHashMap();
            for (var i = 0; i < result.length; i++) known.put(result[i], java.lang.Boolean.TRUE);
            var all = reachable();
            for (var r = 0; r < all.length; r++) {
                if (isRoundClass(all[r].getClass()) && !known.containsKey(all[r])) {
                    known.put(all[r], java.lang.Boolean.TRUE);
                    result.push(all[r]);
                }
            }
            holdersNow = result;
        }
        return holdersNow;
    }

    // Fields that step 5 of the restructure gave another name: the name a jar from before it has, and the name
    // of now. Such a field is looked for under both and written under the first, so one transcript fits both jars.
    // The table goes when restructure/ goes.
    var renamed = {
        duelMode: "inMatch",
        duelSurrenderRestoresFallenCores: "matchSurrenderRestoresFallenCores",
        duelEliminationHandler: "matchEliminationHandler",
        duelMinimumTeams: "matchMinimumTeams",
        inviteManager: "invites"
    };

    // Every holder that has a field of this name - or of the name it has since step 5 -, with the field.
    function places(name) {
        var result = [];
        var all = holders();
        var names = renamed[name] ? [name, renamed[name]] : [name];
        for (var i = 0; i < all.length; i++) {
            for (var n = 0; n < names.length; n++) {
                var field = declaredField(all[i], names[n]);
                if (field != null) result.push({part: all[i], field: field});
            }
        }
        return result;
    }

    // How many objects each class of the round has among everything reachable. Which classes there are changes
    // from one jar to the next - a class is cut out of another, or is held elsewhere - so the line cannot name
    // those with one object. It names those with more: there must be none.
    function roundObjects() {
        var counts = {};
        var all = reachable();
        for (var i = 0; i < all.length; i++) {
            if (!isRoundClass(all[i].getClass())) continue;
            var name = String(all[i].getClass().getSimpleName());
            counts[name] = (counts[name] || 0) + 1;
        }
        var twice = [];
        for (var counted in counts) if (counts[counted] > 1) twice.push(counts[counted] + " x " + counted);
        twice.sort();
        return twice.length == 0 ? "no class has more than one" : twice.join(", ");
    }

    // The value of a field of state, or undefined when no holder or more than one has it.
    function value(name) {
        var found = places(name);
        return found.length == 1 ? found[0].field.get(found[0].part) : undefined;
    }

    // A field of the part that holds another, named field: for names too plain to search for.
    function neighbour(anchor, name) {
        var found = places(anchor);
        if (found.length != 1) return undefined;
        var field = declaredField(found[0].part, name);
        return field == null ? undefined : field.get(found[0].part);
    }

    // Every part with a public method of this name.
    function askers(name) {
        var result = [];
        var all = parts();
        for (var i = 0; i < all.length; i++) {
            if (typeof all[i][name] == "function") result.push(all[i]);
        }
        return result;
    }

    // Asks the one part that has a public method of this name; the answer, or the text not-found.
    function ask(name, args) {
        var found = askers(name);
        if (found.length == 0) return "not-found";
        if (found.length > 1) {
            var where = [];
            for (var i = 0; i < found.length; i++) where.push(found[i].getClass().getSimpleName());
            return "in " + found.length + " places - " + where.join(", ");
        }
        return found[0][name].apply(found[0], args || []);
    }

    // ------------------------------------------------------------------ how a value is written

    function hexChecksum(list) {
        var text = "";
        for (var i = 0; i < list.size(); i++) {
            var hex = list.get(i);
            text += hex.col + "," + hex.row + "," + hex.x + "," + hex.y + "," + hex.protectedSides + ";";
        }
        var crc = new java.util.zip.CRC32();
        crc.update(new java.lang.String(text).getBytes());
        return list.size() + " hexes, checksum " + crc.getValue();
    }

    // The team generator cannot be read, but it can be written out the way Java stores an object: the checksum of
    // that is its state. It changes with every draw, so a draw too many or too few shows in the step it is made.
    function generatorChecksum(generator) {
        var bytes = new java.io.ByteArrayOutputStream();
        var out = new java.io.ObjectOutputStream(bytes);
        out.writeObject(generator);
        out.close();
        var crc = new java.util.zip.CRC32();
        crc.update(bytes.toByteArray());
        return "checksum " + crc.getValue();
    }

    var writers = {
        text: function (v) { return String(v); },
        hexes: function (v) { return hexChecksum(v); },
        clock: function (v) { return v == 0 ? "zero" : "set"; },
        reference: function (v) { return v == null ? "null" : "set"; },
        generator: function (v) { return generatorChecksum(v); },
        keys: function (v) { return String(v.keySet()); }
    };

    // Every field of the round's state, by name: "The state" in restructure/PLAN.md, step 4e. The three clock
    // fields are written as zero or set, what cannot be printed as null or set.
    var stateFields = [
        ["slots", "hexes"], ["locationHexes", "hexes"], ["maximumOwnedHexesByTeamId", "text"],
        ["roundActive", "text"], ["resetting", "text"], ["roundSerial", "text"],
        ["roundStartedAtMillis", "clock"], ["roundPausedMillis", "clock"], ["pauseStartedAtMillis", "clock"],
        ["teamIdByPlayerUuid", "text"], ["playerNameByTeamId", "text"], ["leaderUuidByTeamId", "text"],
        ["usedPersonalTeamIds", "text"], ["personalTeamCreationOrder", "text"], ["random", "generator"],
        ["roundActivated", "text"], ["minimumStartDistance", "text"], ["teammateUuidsResolver", "reference"],
        ["eliminatedTeamIds", "text"], ["claimTeamIdByPlayerUuid", "text"], ["capturesByDefenderTeamId", "text"],
        ["duelMode", "text"], ["duelSurrenderRestoresFallenCores", "text"], ["duelEliminationHandler", "reference"],
        ["inviteManager", "reference"],
        ["lastVictoryDescription", "text"], ["victoryHandler", "reference"], ["duelMinimumTeams", "text"],
        ["suppressCoreChangeEvents", "text"], ["firstJoinByPlayerUuid", "keys"],
        ["joinRequests", "text"], ["claimedOrderByPlayerUuid", "text"]
    ];

    function stateText(name, kind) {
        var found = places(name);
        if (found.length == 0) return "not-found";
        if (found.length == 1) return writers[kind](found[0].field.get(found[0].part));
        var where = [];
        for (var i = 0; i < found.length; i++) {
            where.push(found[i].part.getClass().getSimpleName() + ": " + writers[kind](found[i].field.get(found[i].part)));
        }
        return "in " + found.length + " places - " + where.join(" | ");
    }

    function shown(text) {
        return text === undefined ? "not-found" : String(text);
    }

    function coreAt(slot) {
        var tile = Vars.world.tile(slot.x, slot.y);
        if (tile == null) return "no-tile";
        if (!(tile.build instanceof CoreBuild)) return "none";
        return tile.build.block.name + " of #" + tile.build.team.id + (tile.build.health <= 0 ? " without health" : "");
    }

    function isPlainFallen(slot) {
        return slot.ownerTeamId == FALLEN && !slot.capturing && slot.pendingCaptureTeamId == FALLEN && !slot.extinct
            && coreAt(slot) == "core-nucleus of #" + FALLEN;
    }

    function hexName(slot) {
        return "(" + slot.col + "," + slot.row + ")";
    }

    function writeState() {
        holdersNow = null;
        for (var i = 0; i < stateFields.length; i++) {
            emit("  state " + stateFields[i][0] + " = " + stateText(stateFields[i][0], stateFields[i][1]));
        }

        // Names too plain to search every part for: read from the part that holds a field nobody else has.
        emit("  state invites: sequence = " + shown(neighbour("joinRequests", "sequence"))
            + ", sandboxJoinMode = " + shown(neighbour("joinRequests", "sandboxJoinMode")));
        emit("  state wave: running = " + shown(neighbour("startedAtMillis", "running"))
            + ", triggered = " + shown(neighbour("startedAtMillis", "triggered"))
            + ", nextWarning = " + shown(neighbour("startedAtMillis", "nextWarning")));

        emit("  state objects of the round: " + roundObjects());

        var slots = value("slots");
        if (slots !== undefined) {
            var plain = 0;
            var lines = [];
            for (var s = 0; s < slots.size(); s++) {
                var slot = slots.get(s);
                if (isPlainFallen(slot)) { plain++; continue; }
                lines.push("  hex " + hexName(slot) + " owner=#" + slot.ownerTeamId
                    + " capturing=" + slot.capturing + " pending=#" + slot.pendingCaptureTeamId
                    + " extinct=" + slot.extinct + " core=" + coreAt(slot));
            }
            emit("  hexes: " + plain + " of " + slots.size() + " are Fallen's and untouched; the others:");
            for (var l = 0; l < lines.length; l++) emit(lines[l]);
        }

        for (var p = 0; p < players.length; p++) {
            var record = players[p];
            emit("  player " + record.key + ": team=#" + record.player.team().id
                + " listed=" + record.player.isAdded() + " online=" + record.online
                + " admin=" + record.player.admin + " name=" + oneLine(record.player.name));
        }

        var game = "  game: paused=" + Vars.state.isPaused() + " gameOver=" + Vars.state.gameOver
            + " players=" + Groups.player.size();
        if (matchServer) {
            game += " match=" + ask("stateName") + " mode=" + ask("matchMode").id()
                + " participants=" + ask("participantUuids") + " out=" + ask("outUuids");
        }
        emit(game);
    }

    // ------------------------------------------------------------------ scripted players

    var netField = Vars.net.getClass().getDeclaredField("provider");
    netField.setAccessible(true);
    var realProvider = netField.get(Vars.net);
    var connections = new java.util.concurrent.CopyOnWriteArrayList();

    // Whatever the server sends to everyone goes through the provider's connection list: ours stand in it.
    var providerType = java.lang.reflect.Array.newInstance(java.lang.Class, 1);
    providerType[0] = java.lang.Class.forName("mindustry.net.Net$NetProvider", true, realProvider.getClass().getClassLoader());
    netField.set(Vars.net, java.lang.reflect.Proxy.newProxyInstance(
        realProvider.getClass().getClassLoader(),
        providerType,
        new java.lang.reflect.InvocationHandler({
            invoke: function (proxy, method, args) {
                if (method.getName().equals("getConnections")) return connections;
                return method.invoke(realProvider, args);
            }
        })
    ));

    var dropped = {};

    // What one player reads: chat lines and dialogs with their text; menus, kicks and connects by name, with
    // what they carry. Everything else - the world, units, the HUD popups a clock drives - is dropped.
    function received(record, packet) {
        var type = String(packet.getClass().getSimpleName());
        if (type.indexOf("SendMessageCallPacket") == 0) {
            emit("  " + record.key + " < " + oneLine(packet.message));
        } else if (type.indexOf("InfoMessageCallPacket") == 0) {
            emit("  " + record.key + " < (dialog) " + oneLine(packet.message));
        } else if (type.indexOf("MenuCallPacket") == 0) {
            emit("  " + record.key + " < (" + type + " " + packet.menuId + ") " + oneLine(packet.title) + " | " + oneLine(packet.message));
        } else if (type.indexOf("Menu") == 0) {
            emit("  " + record.key + " < (" + type + ")");
        } else if (type.indexOf("KickCallPacket") == 0) {
            emit("  " + record.key + " < (" + type + ") " + oneLine(packet.reason));
        } else if (type.indexOf("ConnectCallPacket") == 0) {
            emit("  " + record.key + " < (" + type + ") " + packet.ip + ":" + packet.port);
        } else if (type.indexOf("Kick") == 0 || type.indexOf("Connect") == 0) {
            emit("  " + record.key + " < (" + type + ")");
        } else {
            dropped[type] = (dropped[type] || 0) + 1;
        }
    }

    function find(key) {
        for (var i = 0; i < players.length; i++) if (players[i].key == key) return players[i];
        throw "no scripted player " + key;
    }

    // A player joins: a new player object on a new connection, then what the game does at a join.
    // key is the account; a second join with the same key is a reconnect, under whatever name.
    api.join = function (key, shownName) {
        var name = shownName || key;
        var uuid = "uuid-" + key;
        var record = null;
        for (var i = 0; i < players.length; i++) if (players[i].key == key) record = players[i];
        if (record == null) {
            record = {key: key, uuid: uuid};
            players.push(record);
        }

        var con = new JavaAdapter(NetConnection, {
            send: function (object, reliable) { received(record, object); },
            close: function () {}
        }, "127.0.0.1");
        var player = Player.create();
        player.con = con;
        con.player = player;
        con.uuid = uuid;
        con.usid = "usid-" + key;
        player.name = name;
        player.locale = "en";

        record.player = player;
        record.con = con;
        record.online = true;
        connections.add(con);
        emit("  " + key + " joins" + (name == key ? "" : " as " + name));

        Vars.netServer.admins.updatePlayerJoined(uuid, con.address, name);
        player.team(Vars.netServer.assignTeam(player));
        NetServer.connectConfirm(player);
        return player;
    };

    api.leave = function (key) {
        var record = find(key);
        emit("  " + key + " leaves");
        connections.remove(record.con);
        record.online = false;
        NetServer.onDisconnect(record.player, "left");
    };

    // After a world reload the game has taken every player out of its list; a client that has received the
    // new world confirms again. In the order of the first joins.
    api.confirmAll = function () {
        for (var i = 0; i < players.length; i++) {
            if (!players[i].online) continue;
            emit("  " + players[i].key + " has the new world");
            NetServer.connectConfirm(players[i].player);
        }
    };

    api.player = function (key) { return find(key).player; };
    api.team = function (key) { return find(key).player.team(); };

    api.say = function (key, command) {
        emit("  " + key + " > " + command);
        Vars.netServer.clientCommands.handleMessage(command, find(key).player);
    };

    api.console = function (line) {
        emit("  console > " + line);
        Packages.mindustry.server.ServerControl.instance.handler.handleMessage(line);
    };

    // An account is locked the way the lock gate locks one: through the lock's own method, no verdict.
    api.lock = function (key) {
        emit("  the account of " + key + " is locked");
        part("playerLock").lock("uuid-" + key, key, "127.0.0.1", null, 1);
    };

    // ------------------------------------------------------------------ the hexes and their cores

    api.hex = function (col, row) {
        var slots = value("slots");
        for (var i = 0; i < slots.size(); i++) {
            if (slots.get(i).col == col && slots.get(i).row == row) return slots.get(i);
        }
        throw "no hex (" + col + "," + row + ")";
    };

    function coreOf(slot) {
        var tile = Vars.world.tile(slot.x, slot.y);
        if (tile == null || !(tile.build instanceof CoreBuild)) throw "no core at hex " + hexName(slot);
        return tile.build;
    }

    function teamOf(who) {
        return typeof who == "string" ? find(who).player.team() : Team.get(who);
    }

    // The hexes of the list that a team owns, in the list's order. who: a scripted player, or a team number.
    api.hexesOf = function (who) {
        var id = teamOf(who).id;
        var slots = value("slots");
        var result = [];
        for (var i = 0; i < slots.size(); i++) if (slots.get(i).ownerTeamId == id) result.push(slots.get(i));
        return result;
    };

    // A core falls: the game's own way from damage to the tile events. where: a hex, or [col, row].
    api.destroy = function (where, attacker) {
        var slot = where.length === undefined ? where : api.hex(where[0], where[1]);
        var team = teamOf(attacker);
        emit("  the core at " + hexName(slot) + " is destroyed by #" + team.id);
        coreOf(slot).damage(team, 1e9);
    };

    // Cores lose their health without being damaged, before a step that removes cores on purpose: the plugin
    // hands a removed core on only when it has no health, so only then does the capture switch decide anything.
    api.withoutHealth = function (hexes) {
        var names = [];
        for (var i = 0; i < hexes.length; i++) {
            coreOf(hexes[i]).health = 0;
            names.push(hexName(hexes[i]));
        }
        emit("  without health: the cores at " + names.join(" "));
    };

    // And get it back, where the core still stands.
    api.healthBack = function () {
        var slots = value("slots");
        var names = [];
        for (var i = 0; i < slots.size(); i++) {
            var tile = Vars.world.tile(slots.get(i).x, slots.get(i).y);
            if (tile != null && tile.build instanceof CoreBuild && tile.build.health <= 0) {
                tile.build.health = tile.build.maxHealth;
                names.push(hexName(slots.get(i)));
            }
        }
        emit("  health back: the cores at " + names.join(" "));
    };

    // ------------------------------------------------------------------ the clock jumps

    // Minute ten: the one long timer waiting in the game's list of delayed runs is due now. The game runs it
    // later in this same tick, so by the next tick it has spoken or it never will.
    api.minuteTen = function () {
        var runsField = java.lang.Class.forName("arc.util.Time").getDeclaredField("runs");
        runsField.setAccessible(true);
        var runs = runsField.get(null);
        var found = 0;
        for (var i = 0; i < runs.size; i++) {
            var delay = runs.get(i).getClass().getDeclaredField("delay");
            delay.setAccessible(true);
            if (delay.getFloat(runs.get(i)) > 30000) {
                delay.setFloat(runs.get(i), 0);
                found++;
            }
        }
        emit("  minute ten: " + (found == 1 ? "the one long timer is due" : "not-found, " + found + " long timers"));
    };

    // Extinction, once it runs: its start is put ten minutes back, so it eats its full share every tick.
    api.hurryWave = function () {
        var found = places("startedAtMillis");
        if (found.length != 1) { emit("  the wave: not-found"); return; }
        found[0].field.setLong(found[0].part, found[0].field.getLong(found[0].part) - 600000);
        emit("  the wave's start is put ten minutes back");
    };

    api.waveRunning = function () { return neighbour("startedAtMillis", "running") == true; };
    api.waveWarnings = function () { return neighbour("startedAtMillis", "nextWarning"); };

    // ------------------------------------------------------------------ the questions

    function teamName(team) {
        return team == null ? "null" : "#" + team.id;
    }

    function earlyEnd(status) {
        if (typeof status == "string") return status;
        var blockers = [];
        for (var i = 0; i < status.blockers().size(); i++) {
            var blocker = status.blockers().get(i);
            blockers.push("#" + blocker.team().id + " with " + blocker.remainingCores());
        }
        return "eligible=" + status.eligible() + " owned=" + status.ownedCores()
            + " needed=" + status.additionalCoresNeededForHalf() + " blockers=[" + blockers.join(", ") + "]";
    }

    // Asked of whichever part has a public method of that name, for every team and every scripted player.
    api.questions = function () {
        emit("  ask compactStatus = " + ask("compactStatus"));
        emit("  ask roundSerial = " + ask("roundSerial") + ", isRoundActiveForSystems = " + ask("isRoundActiveForSystems"));
        var cores = ask("snapshotSlotCores");
        emit("  ask snapshotSlotCores = " + (typeof cores == "string" ? cores : cores.size() + " cores"));
        var eligible = ask("eligibleEarlyEndTeam");
        emit("  ask eligibleEarlyEndTeam = " + (typeof eligible == "string" ? eligible : teamName(eligible)));

        var teamIds = [FALLEN, NOBODY];
        var order = value("personalTeamCreationOrder");
        for (var i = 0; order !== undefined && i < order.size(); i++) teamIds.push(order.get(i));
        for (var t = 0; t < teamIds.length; t++) {
            var team = Team.get(teamIds[t]);
            emit("  ask #" + team.id + ": displayTeam = " + oneLine(ask("displayTeam", [team]))
                + ", isActivePersonalTeam = " + ask("isActivePersonalTeam", [team.id])
                + ", leaderUuidOf = " + ask("leaderUuidOf", [team])
                + ", playerUuidsForTeam = " + ask("playerUuidsForTeam", [team]));
            emit("  ask #" + team.id + ": earlyEndStatus = " + earlyEnd(ask("earlyEndStatus", [team])));
        }
        for (var p = 0; p < players.length; p++) {
            emit("  ask " + players[p].key + ": isLeader = " + ask("isLeader", [players[p].player])
                + ", isPersonalRoundPlayer = " + ask("isPersonalRoundPlayer", [players[p].player]));
        }
    };

    // Steps between two hexes of the grid; the rows with seven hexes stand half a hex to the right.
    function gridDistance(a, b) {
        var aq = a.col - (a.row + (a.row & 1)) / 2;
        var bq = b.col - (b.row + (b.row & 1)) / 2;
        var dq = bq - aq;
        var dr = b.row - a.row;
        return (Math.abs(dq) + Math.abs(dq + dr) + Math.abs(dr)) / 2;
    }

    function distanceToTeam(hex, owned) {
        var best = 99;
        for (var i = 0; i < owned.length; i++) best = Math.min(best, gridDistance(hex, owned[i]));
        return best;
    }

    // The two questions with a unit: a unit of the player's team, set down - not added to the game - on the
    // centre of an own hex, of a neighbour's, of a filled hex beside the own one, and of a hex two steps away.
    api.unitQuestions = function (key) {
        var team = find(key).player.team();
        var slots = value("slots");
        var all = value("locationHexes");
        var owned = api.hexesOf(key);
        if (owned.length == 0) { emit("  unit of " + key + ": the team owns no hex"); return; }

        var spots = [["own", owned[0]]];
        var beside = null, filled = null, far = null;
        for (var i = 0; i < slots.size(); i++) {
            var slot = slots.get(i);
            if (beside == null && distanceToTeam(slot, owned) == 1) beside = slot;
            if (far == null && distanceToTeam(slot, owned) == 2) far = slot;
        }
        for (var f = slots.size(); f < all.size(); f++) {
            if (filled == null && gridDistance(all.get(f), owned[0]) == 1) filled = all.get(f);
        }
        if (filled == null && all.size() > slots.size()) filled = all.get(slots.size());
        spots.push(["a neighbour's", beside], ["a filled hex", filled], ["two steps away", far]);

        var snapshot = ask("snapshotSlotCores");
        for (var s = 0; s < spots.length; s++) {
            var hex = spots[s][1];
            if (hex == null) { emit("  unit of " + key + " on " + spots[s][0] + ": no such hex"); continue; }
            var unit = UnitTypes.dagger.create(team);
            unit.set(hex.x * Vars.tilesize, hex.y * Vars.tilesize);
            var enemy = ask("closestEnemyCore", [unit, snapshot]);
            var enemyText = enemy == null ? "null" : typeof enemy == "string" ? enemy
                : enemy.block.name + " of #" + enemy.team.id + " at tile " + enemy.tile.x + "," + enemy.tile.y;
            emit("  unit of " + key + " on " + spots[s][0] + ", " + hexName(hex) + ", "
                + distanceToTeam(hex, owned) + " from its hexes: isWithinOneHexOfOwnedCore = "
                + ask("isWithinOneHexOfOwnedCore", [unit]) + ", closestEnemyCore = " + enemyText);
        }
    };

    // ------------------------------------------------------------------ the moment of victory

    // The hub's victory handler fires this event after its round-end report: what the report found.
    Events.on(EventType.GameOverEvent, cons(function (event) {
        emit("  event GameOverEvent: winner=" + teamName(event.winner)
            + ", lastVictoryDescription = " + stateText("lastVictoryDescription", "text")
            + ", roundActive = " + stateText("roundActive", "text")
            + ", resetting = " + stateText("resetting", "text"));
    }));

    // A file the server wrote, line for line; the date a properties file carries in its second line is masked.
    // (No {n} in a pattern here: this server's script engine fails on it.)
    api.file = function (name) {
        var file = new Fi(name);
        if (!file.exists()) { emit("  file " + name + ": not-found"); return; }
        var lines = String(file.readString()).replace(/\r/g, "").split("\n");
        for (var i = 0; i < lines.length; i++) {
            if (lines[i] == "") continue;
            var isDate = /^#[A-Za-z]+ [A-Za-z]+ [0-9]+ [0-9]+:[0-9]+:[0-9]+ /.test(lines[i]);
            emit("  file " + name + ": " + (isDate ? "#<date>" : lines[i]));
        }
    };

    // ------------------------------------------------------------------ the start-up

    // Lines of the start-up log whose place is not steady, by a part of their text. The player database writes
    // two from its own thread, anywhere between the plugin's first line and the first round's last. The hub's
    // once-a-minute numbers come with its first tick, before or after the console lines are read. They are kept,
    // sorted, in a block of their own; later lines of the numbers are dropped, as a clock decides when they come.
    var unsteadyAtStartup = ["Player data storage ready", "One-time stats repair done", "] metrics hubPlayers="];

    // Everything the plugin logged from the server's start to the first step, read from the server's own log
    // file: the first round begins while the map is hosted, before this helper is loaded.
    function writeStartup() {
        var file = Packages.mindustry.server.ServerControl.instance.currentLogFile;
        if (file == null || !file.exists()) { emit("  the server's log file: not-found"); return; }
        var lines = String(file.readString()).replace(/\r/g, "").split("\n");
        var unsteady = [];
        var ours = false;
        for (var i = 0; i < lines.length; i++) {
            var read = /^\[[0-9-]+ [0-9:]+\] \[(.)\] (.*)$/.exec(lines[i]);
            if (read == null) {
                // No time in front: the rest of the line before it, as a stack trace has.
                if (ours && lines[i] != "") emit("  log   " + oneLine(lines[i]));
                continue;
            }
            ours = read[2].indexOf("[EvictMapGenerator]") >= 0;
            if (!ours) continue;
            var line = "  log " + read[1] + " " + oneLine(read[2]);
            var steady = true;
            for (var u = 0; u < unsteadyAtStartup.length; u++) {
                if (line.indexOf(unsteadyAtStartup[u]) >= 0) steady = false;
            }
            if (steady) {
                emit(line);
            } else {
                unsteady.push(line);
                ours = false;
            }
        }
        unsteady.sort();
        if (unsteady.length > 0) emit("  sorted, their place in the log is not steady:");
        for (var k = 0; k < unsteady.length; k++) emit(unsteady[k]);
    }

    // ------------------------------------------------------------------ conditions

    api.noCapture = function () {
        var slots = value("slots");
        for (var i = 0; i < slots.size(); i++) if (slots.get(i).capturing) return false;
        return true;
    };

    api.roundRunning = function () { return value("roundActive") == true && value("resetting") == false; };
    api.roundOver = function () { return !api.roundRunning(); };

    // No building of a team that is out still stands. A surrender takes the team's buildings down ring by ring
    // over the next ticks; a step that begins before the last ring finds some of them or not by chance.
    api.noRuins = function () {
        var out = value("eliminatedTeamIds").toArray();
        for (var i = 0; i < out.length; i++) {
            if (Team.get(out[i]).data().buildings.size > 0) return false;
        }
        return true;
    };

    // Nothing a step set going is still under way, or the round is over.
    api.settled = function () { return !api.roundRunning() || (api.noCapture() && api.noRuins()); };

    // The round number is another one than when the step began: the next world is loaded and its round begun.
    api.nextRound = function () { return value("roundSerial") != roundAtStepStart; };

    // Every scripted player who is online has a team noted: the plugin's scan has been through.
    api.everyoneNoted = function () {
        var noted = value("teamIdByPlayerUuid");
        for (var i = 0; i < players.length; i++) {
            if (players[i].online && !noted.containsKey(players[i].uuid)) return false;
        }
        return true;
    };

    // Every scripted player who is online has a first-join time noted. A guest of a match server gets it from the
    // plugin's scan, which comes by every fifteen ticks while the game runs: a step that lets a guest in waits for
    // it, or the note is there or not by chance.
    api.everyoneRemembered = function () {
        var noted = value("firstJoinByPlayerUuid");
        for (var i = 0; i < players.length; i++) {
            if (players[i].online && !noted.containsKey(players[i].uuid)) return false;
        }
        return true;
    };

    // A log line with this text has come since the step began.
    api.sawLog = function (text) {
        return function () {
            for (var i = 0; i < seenLog.length; i++) if (seenLog[i].indexOf(text) >= 0) return true;
            return false;
        };
    };

    api.matchIs = function (state) {
        return function () { return String(ask("stateName")) == state; };
    };

    api.both = function (first, second) {
        return function () { return first() && second(); };
    };

    // ------------------------------------------------------------------ the steps

    api.value = value;
    api.ask = ask;
    api.emit = emit;

    // A step: what is done, and the condition that must hold before the state is written and the next begins.
    // Without a condition: no hex is being captured and no ruin of a team that is out stands, or the round is over.
    api.step = function (title, action, until, limitSeconds) {
        steps.push({title: title, action: action, until: until, limit: (limitSeconds || 120) * 1000});
    };

    function drainOffThread() {
        var entry;
        while ((entry = offThread.poll()) != null) logged(entry[0], entry[1], " (another thread)");
    }

    function end(lastLine) {
        finished = true;
        emit(lastLine);
        flush();
        var names = [];
        for (var type in dropped) names.push(type + " " + dropped[type]);
        names.sort();
        new Fi("dropped.txt").writeString(names.join("\n") + "\n");
        Log.info("__ROUND__ " + lastLine);
        Vars.net.dispose();
        Core.app.exit();
    }

    function fail(what) {
        emit("  " + what);
        try { writeState(); } catch (error) { emit("  ERROR while writing the state: " + error); }
        end("__FAILED__");
    }

    function tick() {
        if (finished) return;
        drainOffThread();

        if (waiting != null) {
            var holds;
            try {
                holds = waiting.until ? waiting.until() : api.settled();
            } catch (error) {
                fail("ERROR in the condition: " + error);
                return;
            }
            if (!holds) {
                if (System.currentTimeMillis() - waiting.startedAt > waiting.limit) {
                    fail("TIMEOUT: the condition of this step did not come within " + (waiting.limit / 1000) + " seconds");
                }
                return;
            }
            try {
                writeState();
            } catch (error) {
                fail("ERROR while writing the state: " + error);
                return;
            }
            flush();
            waiting = null;
        }

        if (stepIndex == -1) {
            recording = true;
            emit("== " + sceneName + ", start-up: what the plugin logged before the first step");
            try {
                writeStartup();
                writeState();
            } catch (error) {
                fail("ERROR while writing the start-up: " + error);
                return;
            }
            flush();
        }

        stepIndex++;
        if (stepIndex >= steps.length) {
            end("__DONE__");
            return;
        }

        var next = steps[stepIndex];
        holdersNow = null;
        seenLog = [];
        roundAtStepStart = value("roundSerial");
        emit("== " + sceneName + ", step " + (stepIndex + 1) + ": " + next.title);
        next.startedAt = System.currentTimeMillis();
        try {
            next.action();
        } catch (error) {
            fail("ERROR in the step: " + error);
            return;
        }
        waiting = next;
    }

    // The scene file calls this last. From the next tick on the steps run, each followed by its condition.
    api.play = function (name) {
        sceneName = name;
        transcript.writeString("");
        Events.run(EventType.Trigger.update, new java.lang.Runnable({run: tick}));
        Log.info("__ROUND__ playing " + name + ", " + steps.length + " steps");
        return "playing " + name;
    };

    return api;
})();
"loaded";
