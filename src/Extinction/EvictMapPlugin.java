package Extinction;

import Extinction.bans.BanMenu;
import Extinction.bans.BanScreen;
import Extinction.bans.Bans;
import Extinction.bans.Evasion;
import Extinction.bans.RemoteBan;
import Extinction.bans.WorkerBans;
import Extinction.discord.BanLog;
import Extinction.discord.DiscordModeration;
import Extinction.discord.DiscordStatus;
import Extinction.discord.chatlog.ChatLogCapture;
import Extinction.map.EvictRuntimeState;
import Extinction.map.EvictTerrainGenerator;
import Extinction.matches.WorkerFolder.AdminSync;
import Extinction.matches.MatchMode;
import Extinction.matches.Matches;
import Extinction.matches.WorkerFolder;
import Extinction.matches.menus.Matchmaking;
import Extinction.matches.menus.SpectateMenu;
import Extinction.matches.worker.MatchChat;
import Extinction.matches.worker.Referee;
import Extinction.matches.worker.TrainingRestart;
import Extinction.moderation.Mutes;
import Extinction.moderation.Warnings;
import Extinction.moderation.WordFilter;
import Extinction.players.History;
import Extinction.players.Leaderboard;
import Extinction.players.MatchHistory;
import Extinction.players.PlayerDb;
import Extinction.players.Playtime;
import Extinction.players.StoredPlayers;
import Extinction.players.Players.PlayerNames;
import Extinction.players.PlayerStats;
import Extinction.round.Attrition;
import Extinction.round.CoreCapture;
import Extinction.round.Elimination;
import Extinction.round.ExtinctionWave;
import Extinction.round.FullAssault;
import Extinction.round.HexGrid;
import Extinction.round.InviteManager;
import Extinction.round.RoundEnd;
import Extinction.round.RoundTime;
import Extinction.round.Rules;
import Extinction.round.TeamManager;
import Extinction.server.Metrics;
import Extinction.server.Restart;
import Extinction.vpn.FreeMenu;
import Extinction.vpn.LockGate;
import Extinction.vpn.PlayerLock;
import Extinction.vpn.VpnScan;

import arc.Core;
import arc.Events;
import arc.util.CommandHandler;
import arc.util.Log;
import arc.util.Time;
import mindustry.Vars;
import mindustry.gen.Groups;
import mindustry.game.EventType.GameOverEvent;
import mindustry.game.EventType.PlayEvent;
import mindustry.game.EventType.PlayerJoin;
import mindustry.game.EventType.PlayerLeave;
import mindustry.game.EventType.TileChangeEvent;
import mindustry.game.EventType.TilePreChangeEvent;
import mindustry.game.EventType.Trigger;
import mindustry.game.EventType.WorldLoadEvent;
import mindustry.game.Team;
import mindustry.gen.Player;
import mindustry.mod.Plugin;
import mindustry.world.blocks.storage.CoreBlock;
import Extinction.commands.*;
import Extinction.shared.MessageIdFilter;
import Extinction.shared.PluginLog;

import java.util.HashMap;

// Plugin lifecycle and direct event wiring.
public class EvictMapPlugin extends Plugin {

    private static final float CONNECTED_PLAYER_SCAN_INITIAL_DELAY_TICKS = 1f;
    private static final float CONNECTED_PLAYER_SCAN_INTERVAL_TICKS = 15f;
    private static final int CONNECTED_PLAYER_SCAN_ATTEMPTS = 120;
    // Worker chat, playtime and ban requests share this background status poll.
    private static final long ADVERTISED_COUNT_REFRESH_MILLIS = 1000L;

    // Declared first because the systems below depend on the hub/worker role.
    private final boolean duelWorker =
            "true".equals(System.getProperty("evict.duelWorker"));

    private final EvictRuntimeState runtime = new EvictRuntimeState();

    // What the server remembers about players (config/evict-players.db). PlayerDb owns the file and its one
    // writer thread; the four below it queue their jobs there.
    private final PlayerDb playerDb = new PlayerDb();
    private final Playtime playtime = new Playtime(playerDb);
    private final StoredPlayers storedPlayers = new StoredPlayers(playerDb, playtime);
    private final Leaderboard leaderboard = new Leaderboard(playerDb, storedPlayers);
    private final MatchHistory matchHistory = new MatchHistory(playerDb, leaderboard);
    private final AdminSync adminSync = new AdminSync();

    // The round on the hex map. Each is handed the ones above it; bootstrap() introduces those that call each
    // other in a circle.
    private final RoundTime roundTime = new RoundTime();
    private final HexGrid hexGrid = new HexGrid();
    private final CoreCapture coreCapture = new CoreCapture(roundTime, hexGrid);
    private final TeamManager teamManager = new TeamManager(roundTime, hexGrid, coreCapture);
    private final Elimination elimination = new Elimination(roundTime, hexGrid, coreCapture, teamManager);

    private final Referee duelWorkerReferee = new Referee();

    private final MatchChat duelChat = new MatchChat(duelWorkerReferee);

    private final Attrition attrition = new Attrition(roundTime, hexGrid);

    private final InviteManager inviteManager =
            new InviteManager(roundTime, teamManager, elimination);

    private final RoundEnd roundEnd =
            new RoundEnd(roundTime, hexGrid, teamManager, elimination, duelWorkerReferee, this::handleVictory);

    // The late-game collapse. Driven by the round clock alone; there is no command that starts it.
    private final ExtinctionWave extinctionWave =
            new ExtinctionWave(roundTime, hexGrid, coreCapture, elimination, roundEnd);

    private final FullAssault fullAssault = new FullAssault(roundTime, hexGrid);

    private final TrainingRestart trainingRestart =
            new TrainingRestart(runtime, roundTime, hexGrid, teamManager, duelWorkerReferee);

    /**
     * Hub-only Discord chat mirror (one channel for the hub, one per worker
     * port). Constructed on a worker too, but never started there - a worker
     * reports its chat through its chat.log file instead.
     */
    private final Extinction.discord.chatlog.ChatLogReporter chatLogReporter =
            new Extinction.discord.chatlog.ChatLogReporter();

    /** Worker only: where captured chat lines go for the hub to relay. */
    private final Extinction.discord.chatlog.ChatLogFile chatLogFile =
            new Extinction.discord.chatlog.ChatLogFile();

    /**
     * Captures chat, commands, joins and leaves for the chat mirror. The sink
     * is the only difference between the roles: the hub queues lines for
     * Discord directly, a worker appends them to its chat.log.
     */
    private final ChatLogCapture chatLogCapture =
            new ChatLogCapture(
                    duelWorker ? chatLogFile::append : chatLogReporter::hubLine
            );

    // The hub's match worker pool; inert on a worker (its copied settings blank the ip).
    private final Matches matches =
            new Matches(playtime, matchHistory, this::seedBan, chatLogReporter);

    private final Metrics metrics = new Metrics(matches);

    private final Matchmaking matchmaking = new Matchmaking(matches);
    private final SpectateMenu spectateMenu = new SpectateMenu(matches, duelWorkerReferee);

    private final History history = new History(matchHistory);

    /**
     * /ban works on the hub and on a match server; a worker's ban is applied
     * locally and forwarded to the hub, which owns bans.
     */
    private final BanMenu banMenu =
            new BanMenu(storedPlayers, !duelWorker, this::seedBan);

    private final EvictTerrainGenerator terrainGenerator =
            new EvictTerrainGenerator();

    private final Restart restart = new Restart(matches, roundTime);

    // Hub-only live status message in Discord; constructed on a worker too, but only the hub starts it.
    private final DiscordStatus discordStatus =
            new DiscordStatus(leaderboard, roundTime, extinctionWave, matches, restart);

    // Hub-only ban log; constructed on a worker too, but only the hub starts it.
    private final BanLog banLog = new BanLog();

    private final Mutes mutes = new Mutes(!duelWorker, storedPlayers, duelWorker ? null : banLog);
    private final Warnings warnings = new Warnings(!duelWorker, storedPlayers, duelWorker ? null : banLog);
    private final PlayerStats playerStats = new PlayerStats(storedPlayers, leaderboard, mutes, warnings);

    /**
     * Hub-only VPN lookup, asked by the lock gate about new and locked
     * accounts only. It writes no line of its own: the lock's lines (locked,
     * locked account joined, freed) are the only ones.
     */
    private final VpnScan vpnScan =
            new VpnScan(
                    banLog::logVpnHit,
                    banLog::logVpnTest,
                    banLog::isConfigured,
                    storedPlayers::findPlayerInfoByUuid
            );

    /**
     * The lock itself, both roles: what a locked account cannot do, and who
     * is locked. The hub owns the list and writes it; a worker follows it.
     */
    private final PlayerLock playerLock =
            new PlayerLock(
                    !duelWorker,
                    () -> Config.banAppealUrl,
                    // A freed player who is online gets their team and hex
                    // the way a fresh join would.
                    teamManager::releaseLocked,
                    duelWorker ? null : banLog::logLock
            );

    /**
     * Hub only: the decision at the door - a first join through a VPN is
     * parked until its verdict is in and locked when the verdict says so.
     */
    private final LockGate lockGate =
            new LockGate(
                    playerLock,
                    vpnScan,
                    teamManager::assignLocked,
                    teamManager::releaseLocked
            );

    // /free: the in-game way to free a locked account, with /ban's picker UX.
    private final FreeMenu freeMenu = new FreeMenu(playerLock);

    /**
     * What a banned player reads: the ban plus the Discord invite to appeal it.
     * Every ban kick goes through it, on the hub and on a match server, and it
     * refuses a banned player's later join attempts - on the hub also telling Evasion.
     */
    private final BanScreen banScreen = new BanScreen(duelWorker ? null : refusal -> this.evasion.refused(refusal));

    /**
     * Widens every ban to the accounts and addresses linked to it, and writes
     * the result where the duel workers can see it. Hub only: the hub decides
     * who is banned, the workers apply it.
     */
    private final Bans bans =
            new Bans(
                    banLog::log,
                    banLog::logImport,
                    // The ban announcement was visible in the hub's chat, so
                    // the chat mirror shows the same line.
                    line -> chatLogReporter.hubLine(
                            Extinction.discord.DiscordFormat.playerText(line)
                    ),
                    banScreen
            );

    // Hub only: a banned address or account that tries again is written up; a banned account's new address is banned.
    private final Evasion evasion = new Evasion(bans, vpnScan, banScreen, banLog::logEvasion);

    // Turns a Discord /ban or /unban into an ordinary ban, widened, kicked, synced, announced and logged like any other.
    private final RemoteBan remoteBan = new RemoteBan(bans);

    /**
     * Hub-only Discord slash commands. The hub is the single writer of bans,
     * and one bot answering per match server would be four answers to one
     * command.
     */
    private final DiscordModeration discordModCommands =
            new DiscordModeration(
                    remoteBan::ban,
                    remoteBan::unban,
                    (target, actor) -> playerLock.free(target.trim(), actor).line(),
                    mutes::mute,
                    mutes::unmute
            );

    /**
     * Worker only: applies the hub's ban list here and hands a ban made here
     * to the hub. Without the forward the ban lives only in this worker's
     * throwaway admin store and is lifted again by the next sync.
     */
    private final WorkerBans workerBans =
            new WorkerBans(duelWorkerReferee, banScreen);

    /** Bans anyone using a filtered word in chat or in their name. */
    private final WordFilter wordFilter = new WordFilter(!duelWorker, this::seedBan, banScreen);

    private boolean refreshingWorldIndexes = false;
    private long connectedPlayerScanSerial = 0L;
    private int advertisedPlayerCount = -1;
    private long advertisedPlayerCountRefreshedAtMillis = 0L;

    // pre-changing detector
    private final HashMap<Integer, CoreBlock.CoreBuild> prechanged =
            new HashMap<>();

    @Override
    public void init() {
        bootstrap();

        // Both roles: a banned player who comes back reads the appeal link; the ban button asks /ban's reason.
        banScreen.install();
        banMenu.install();
        warnings.install();

        // Both roles: a locked account can watch and nothing else - the hub
        // decides who, every server enforces it off the hub's list. The
        // chat mirror marks their lines with a padlock.
        playerLock.install();
        chatLogCapture.setLockMarker(player -> playerLock.isLocked(player.uuid()));

        if (duelWorker) {
            configureWorkerReferee();

            // A ban made on a match server - /ban, the hammer, the console -
            // only sticks if the hub hears about it.
            workerBans.install();
        } else {
            // Hub only: a server update means a new jar + a restart, so on
            // startup bring every existing duel-worker folder onto the current
            // jar. This keeps idle workers off a version-mismatched server
            // without deleting the folders and losing their logs.
            WorkerFolder.refreshJars();

            // Hub only: the next round stays on the Extinction map.
            RoundEnd.pinNextMap();

            // Hub only: one live status message in Discord. Workers must stay
            // out of it - they would all edit the same message.
            discordStatus.start();

            // Hub only: the hub is the single source of truth for bans. It
            // widens them, writes the list the workers read, and logs them.
            bans.install();

            // Hub only: whether a new account arrives through a VPN. The lookup starts at the
            // connect packet (account known, join not counted yet), so the verdict is in before the join.
            vpnScan.start();
            Events.on(mindustry.game.EventType.ConnectPacketEvent.class, event -> {
                if (event.connection != null && event.packet != null) {
                    guarded("vpn prefetch", () -> lockGate.prefetch(event.packet.uuid, event.connection.address));
                }
            });

            // Hub only: the Discord chat mirror. Worker chat arrives through
            // the chat.log files the duel manager tails.
            chatLogReporter.start();

            // Hub only: Discord's /ban and /unban. Started after the mirror,
            // which shares the same bot token out of the secrets file.
            discordModCommands.start();
        }

        Events.on(WorldLoadEvent.class, event -> {
            if (!runtime.autoGenerate || refreshingWorldIndexes) {
                return;
            }

            long seed = runtime.consumeNextSeed();

            Log.info(
                    "[EvictMapGenerator] World loaded. Generating Evict terrain with seed @.",
                    seed
            );

            try {
                // World (re)load: the vanilla world snapshot already carries the
                // generated terrain to clients, so skip the per-tile client sync.
                // That redundant flood, layered on the snapshot stream, is what
                // dropped connected players with "(error)" at match end.
                generate(seed, false);
            } catch (Exception exception) {
                Log.err(
                        "[EvictMapGenerator] Generation failed.",
                        exception
                );
            }
        });

        Events.on(PlayEvent.class, event -> {
            duelWorkerReferee.begin();

            if (!runtime.autoGenerate) {
                return;
            }

            scheduleConnectedPlayerAssignmentScan();

            if (duelWorker) {

                // The handshake is loaded now, so the referee knows the mode:
                // gate the victory check on the full roster count, and open
                // the sandbox /invite flow for spectators.
                roundEnd.setDuelMinimumTeams(
                        duelWorkerReferee.victoryMinimumTeams()
                );

                // FFA and Teams matches keep running after a surrender, so
                // the surrendered hexes need their Fallen backup cores back;
                // 1v1/Training/Sandbox end right away and leave them derelict.
                MatchMode workerMatchMode = duelWorkerReferee.matchMode();
                elimination.setDuelSurrenderRestoresFallenCores(
                        workerMatchMode.restoresFallenCoresOnSurrender()
                );

                // FFA has no participant cap; the normal start-hex distance
                // could run every safe hex out before everyone got a start
                // once enough players piled into one duel-worker FFA.
                teamManager.setDuelFfaReducedStartDistance(
                        workerMatchMode.reducedStartDistance()
                );

                if (workerMatchMode.allowsSpectatorInvites()) {
                    inviteManager.enableSandboxJoinMode(
                            duelWorkerReferee.sandbox::addParticipant
                    );
                }
            }

            Rules.apply();

            // Rules.apply resets what a mode changes (sandbox resources, its
            // buildable processors), so the mode's own pass runs after it.
            if (duelWorker) {
                Rules.applyMatchMode(duelWorkerReferee.matchMode());
            }
        });

        Events.on(PlayerJoin.class, event -> {
            guarded("warning join", () -> warnings.handlePlayerJoin(event.player));
            // First: a hit bans and kicks, so there is nothing to onboard.
            if (wordFilter.checkName(event.player)) {
                return;
            }

            // On a duel worker, restore admin for players the hub synced over;
            // the worker has no access to the hub's own admin list.
            if (duelWorker) {
                adminSync.markSyncedAdmin(event.player);

                // A locked player who hopped over to watch is reminded here
                // too; the list came from the hub.
                guarded("lock join", () -> playerLock.handlePlayerJoin(event.player));
            }

            // On the hub: a player who is mid-duel is bounced straight back to
            // their worker instead of being onboarded into the FFA round.
            if (
                    !duelWorker
                            && matches.tryReturnToActiveDuel(event.player)
            ) {
                return;
            }

            // On a duel worker anyone who is not a rostered participant is a
            // /spectate spectator: park them on derelict (no cores) and skip the
            // normal FFA onboarding so they only watch.
            if (
                    duelWorker
                            && !duelWorkerReferee.isParticipant(event.player.uuid())
            ) {
                guarded("spectator assign", () -> teamManager.assignSpectator(event.player));
                guarded("duelWorker join", () -> duelWorkerReferee.handlePlayerJoin(event.player));
                event.player.sendMessage(
                        "[accent]Spectating this match. Use [white]/s[accent] to return to the lobby.[]"
                );

                if (duelWorkerReferee.matchMode().allowsSpectatorInvites()) {
                    event.player.sendMessage(
                            "[accent]This is a sandbox - use [white]/invite[accent] to ask to join it.[]"
                    );

                    // Tell the sandbox players someone arrived who could be
                    // invited in.
                    String viewerName =
                            PlayerNames.displayName(event.player);

                    Groups.player.each(online -> {
                        if (
                                online != null
                                        && online != event.player
                                        && duelWorkerReferee.isParticipant(online.uuid())
                        ) {
                            online.sendMessage(
                                    "[accent]" + viewerName
                                            + "[accent] is watching your sandbox. They can ask to join with [white]/invite[accent]; use [white]/invite[accent] to accept requests.[]"
                            );
                        }
                    });
                }

                return;
            }

            // Each handler runs isolated: one failing must not starve the ones
            // after it - above all the referee's disconnect-pause bookkeeping,
            // which has to see every join or a paused match never resumes.
            guarded("playerData join", () -> playtime.handlePlayerJoin(event.player));
            guarded("roundTime join", () -> roundTime.handlePlayerJoin(event.player));

            // Hub: the lock gate looks at the join first. A locked account
            // stays on the Fallen team; a first join through a VPN is parked
            // until its verdict is in; everyone else is onboarded right away.
            // Only new and locked accounts are looked up at all.
            boolean[] onboardNow = {true};

            if (!duelWorker) {
                guarded("lock gate", () -> onboardNow[0] = lockGate.handlePlayerJoin(event.player));
            }

            if (onboardNow[0]) {
                guarded("teamManager join", () -> teamManager.handlePlayerJoin(event.player));
            }

            guarded("duelWorker join", () -> duelWorkerReferee.handlePlayerJoin(event.player));
        });

        Events.on(PlayerLeave.class, event -> {
            guarded("playerData leave", () -> playtime.handlePlayerLeave(event.player));
            guarded("invite leave", () -> inviteManager.handlePlayerLeave(event.player));
            guarded("matchmaking leave", () -> matchmaking.handlePlayerLeave(event.player));
            guarded("spectate leave", () -> spectateMenu.handlePlayerLeave(event.player));
            guarded("history leave", () -> history.handlePlayerLeave(event.player));
            guarded("info leave", () -> playerStats.handlePlayerLeave(event.player));
            guarded("ban leave", () -> banMenu.handlePlayerLeave(event.player));
            guarded("free leave", () -> freeMenu.handlePlayerLeave(event.player));
            guarded("duelWorker leave", () -> duelWorkerReferee.handlePlayerLeave(event.player));
        });

        Events.on(TilePreChangeEvent.class, tilePreChangeEvent -> {
            if (!(tilePreChangeEvent.tile.build instanceof CoreBlock.CoreBuild coreBuild)) {
                return;
            }
            if (coreBuild.health > 0f) {
                return;
            }

            prechanged.put(tilePreChangeEvent.tile.pos(), coreBuild);
        });

        Events.on(TileChangeEvent.class, tileChangeEvent -> {
            CoreBlock.CoreBuild coreBuild = prechanged.remove(tileChangeEvent.tile.pos());
            if (coreBuild == null) {
                return;
            }

            coreCapture.handleCoreChange(coreBuild, attrition);
        });

        Events.run(Trigger.update, () -> {
            // First, so the managers below already see pause-corrected time.
            roundTime.updatePauseTracking();

            // Scrubs blueprints queued during a disconnect pause; must run in
            // this trigger because it fires even while the game is paused.
            if (duelWorker) workerBans.update();
            duelWorkerReferee.update();

            // Both roles: a worker follows the hub's lock list, and locked
            // players are kept slow.
            playerLock.update();
            banMenu.freeze.update();
            mutes.update();
            warnings.update();

            attrition.update();
            fullAssault.update();
            extinctionWave.update();

            // Only the hub is listed in the multiplayer browser; keep its
            // advertised count folded with the players inside the duel workers.
            if (!duelWorker) {
                refreshAdvertisedPlayerCount();

                // Lets a queued restart fire once the hub runs empty, instead
                // of only when the round ends.
                restart.update();

                metrics.update();
                discordStatus.update();

                // Runs the one-off import of pre-existing bans once the admin
                // store exists, then paces the ban log's queue.
                bans.update();
                banLog.update();
                chatLogReporter.update();
            }
        });

        // After plugin joins: a name already banned stays out of the mirror.
        Events.on(mindustry.game.EventType.PlayerChatEvent.class, e -> chatLogCapture.handleRawMessage(e.player, e.message));
        Events.on(PlayerJoin.class, e -> mutes.handlePlayerJoin(e.player));
        Events.on(PlayerLeave.class, e -> warnings.handlePlayerLeave(e.player));
        Events.on(PlayerLeave.class, e -> mutes.handlePlayerLeave(e.player));
        Events.on(PlayerJoin.class, e -> chatLogCapture.handleJoin(e.player));
        Events.on(PlayerLeave.class, e -> chatLogCapture.handleLeave(e.player));

        Log.info(
                "[EvictMapGenerator] Loaded. Code revision 1.15.32. Use 'help' for the commands and 'oregen' for the generator settings."
        );
    }

    /**
     * Puts one account into the ban system, wherever this process happens to
     * be. On the hub {@code Bans} widens, kicks, syncs, announces and
     * logs it; on a match server it takes effect at once and is forwarded to
     * the hub, which does all of that there.
     *
     * <p>The request carries who decided the ban and, for the word filter, what
     * it saw, so the log entry says more than "an account was banned".
     */
    private void seedBan(Bans.Request request) {
        if (request == null || request.isEmpty()) {
            return;
        }

        if (duelWorker) {
            workerBans.ban(request);
        } else {
            bans.ban(request);
        }
    }

    /** Loads persisted state and applies the fixed round rules and team wiring. */
    private void bootstrap() {
        // Console readability only, and the first thing set up so it covers
        // everything logged after it. The server installs its own log formatter
        // in the ServerControl constructor, which has already run by now.
        MessageIdFilter.install();

        Config.load();
        adminSync.load();

        // A duel worker has no player database of its own: it reads the hub's
        // (it runs in duel-workers/duel-<port>/, so the hub config is two levels
        // up) so /info, /top and /history show real numbers on a match
        // server, and it never writes - the hub stays the single writer. Set
        // before start(), which would otherwise create a throwaway local DB.
        if (duelWorker) {
            playerDb.useHubDatabase(
                    new java.io.File("../../config/evict-players.db")
            );
        }

        playerDb.start();
        if (!duelWorker) banLog.start();

        // Freeze first; the mirror still sees ordinary word-filter hits.
        banMenu.freeze.install();
        mutes.install();
        chatLogCapture.suppress(banMenu.freeze::frozen);
        chatLogCapture.installChatFilter();

        // Before every remaining chat filter, so a hit is dropped rather than
        // handed on to whatever the next filter would do with it.
        wordFilter.install();

        if (duelWorker) {
            // The worker's session bookkeeping is published in status.properties
            // for the hub to credit, so match time counts as playtime.
            duelWorkerReferee.setPlaytimeSource(
                    playtime::sessionPlaytimeSnapshot
            );

            // After the word filter: a blocked message must be gone before
            // the ranked routing can deliver it to the spectators.
            duelChat.installChatFilter();
        } else {
            // A finished ranked match must show up on the Discord ladder now,
            // not whenever its slow refresh comes round.
            leaderboard.setEloChangeListener(
                    discordStatus::markLadderStale
            );
        }

        Rules.apply();

        // The round's parts that are built first meet the later ones here.
        coreCapture.setElimination(elimination);
        coreCapture.setRoundEnd(roundEnd);
        teamManager.setElimination(elimination);
        elimination.setInviteManager(inviteManager);
        elimination.setRoundEnd(roundEnd);
        elimination.setDuelMode(duelWorker);
    }

    /**
     * Duel-worker-only: teach the team system the roster rules for the match
     * mode - how teammates group, when a leaver pauses the match, and what
     * happens to a wiped-out team (freed as a spectator, or a deciding loss).
     */
    private void configureWorkerReferee() {
        // Teams-mode workers put a whole handshake roster on one Mindustry
        // team; on the hub (and in other modes) the resolver finds no
        // teammates and normal per-player assignment applies.
        teamManager.setTeammateResolver(duelWorkerReferee::rosterTeammates);

        // A leaving participant only pauses the match while their team is
        // still in the running; an eliminated FFA player walking out must
        // not freeze the survivors.
        elimination.setDuelEliminationHandler(this::freeEliminatedDuelTeam);

        duelWorkerReferee.setStillCompeting(
                player -> player != null
                        && elimination.isActivePersonalTeam(player.team().id)
        );
    }

    /**
     * A knocked-out FFA or Teams player is free: demoted to a spectator, they
     * can watch, /s back to the lobby, or disconnect - the hub will let them
     * join the main round normally instead of bouncing them back into this
     * match. In two-team games the deciding elimination fires this too,
     * harmlessly: the victory resolves right after from the unchanged rosters.
     */
    private void freeEliminatedDuelTeam(Team team) {
        MatchMode workerMode = duelWorkerReferee.matchMode();

        if (!workerMode.eliminatesWipedTeams()) {
            return;
        }

        for (String uuid : teamManager.playerUuidsForTeam(team)) {
            duelWorkerReferee.demoteToSpectator(uuid);

            Player member = Extinction.players.Players.byUuid(uuid);

            if (member != null) {
                teamManager.assignSpectator(member);
                member.sendMessage(
                        "[scarlet]You are out of the "
                                + workerMode.label()
                                + " match.[] [accent]You are now spectating - use [white]/s[accent] to return to the lobby.[]"
                );
            }
        }
    }

    /**
     * Keeps the hub's advertised player count in sync with the FFA hub plus the
     * players in every duel worker. Mindustry's server ping reports the
     * "totalPlayers" setting, falling back to the live hub count, so folding the
     * duel players in makes the multiplayer menu show everyone online.
     *
     * <p>Driven from the persistent {@link Trigger#update} hook rather than a
     * self-rescheduling {@link Time#run} chain: {@code Logic.reset()} calls
     * {@code Time.clear()} on every map/round reload, which would silently
     * destroy such a chain and freeze the count at its last (hub-only) value.
     * The wall-clock throttle keeps the per-frame work cheap.
     */
    private void refreshAdvertisedPlayerCount() {
        if (Time.timeSinceMillis(advertisedPlayerCountRefreshedAtMillis)
                < ADVERTISED_COUNT_REFRESH_MILLIS) {
            return;
        }

        advertisedPlayerCountRefreshedAtMillis = Time.millis();

        int total =
                Groups.player.size() + matches.connectedDuelPlayers();

        if (total != advertisedPlayerCount) {
            advertisedPlayerCount = total;
            Core.settings.put("totalPlayers", total);
        }
    }

    @Override
    public void registerClientCommands(CommandHandler handler) {
        Extinction.commands.Admin.register(handler, banMenu, freeMenu, mutes, warnings);

        // No locked account in any /play picker (an invite is a
        // menu, which the lock's command gate cannot refuse).
        matchmaking.excludeFromPickers(player -> playerLock.isLocked(player.uuid()) || warnings.busy(player));
        Extinction.commands.Player.register(handler, matchmaking, spectateMenu, roundEnd, roundTime, history, playerStats, leaderboard, fullAssault, inviteManager, trainingRestart);

        // On a duel worker, replace vanilla /t so a ranked match can invert it
        // for casting admins. The hub keeps vanilla /t untouched. Registering
        // last wins: CommandHandler.register replaces any earlier command.
        if (duelWorker) {
            duelChat.registerTeamChatCommand(handler);
        }
    }

    @Override
    public void registerServerCommands(CommandHandler handler) {
        Console.register(
                handler,
                runtime,
                terrainGenerator,
                // oregen gen regenerates the live map in place with no fresh snapshot,
                // so connected clients only see the new terrain via the per-tile sync.
                seed -> generate(seed, true),
                duelWorker ? null : chatLogReporter,
                matches, roundTime, teamManager, playerStats, restart, duelWorker ? null : banLog, duelWorker ? null : discordStatus, duelWorker ? null : playerLock, duelWorker ? null : bans, storedPlayers, duelWorker ? null : discordModCommands, duelWorker ? null : vpnScan, mutes, warnings
        );
    }

    /**
     * @param syncToClients whether the generated terrain is pushed to connected
     *                      clients tile-by-tile. Pass {@code false} for generation triggered by a
     *                      world (re)load - the vanilla world snapshot already carries the terrain,
     *                      and the extra per-tile flood is what dropped connected players with
     *                      "(error)" at match end. Pass {@code true} for in-place regeneration
     *                      (duel restart, oregen gen) where no fresh snapshot is sent.
     */
    private void generate(long seed, boolean syncToClients) {
        EvictTerrainGenerator.GeneratedRound round =
                terrainGenerator.generate(seed, syncToClients);

        refreshWorldIndexes();

        hexGrid.beginRound(round.slots(), round.filledSlots());
        elimination.beginRound();
        roundTime.startRound();
        teamManager.beginRound(seed);
        playtime.beginRound();
        attrition.beginRound();
        fullAssault.beginRound();
        inviteManager.beginRound();
        roundEnd.beginRound();
        roundTime.beginRound();
        extinctionWave.beginRound();
        assignConnectedPlayersAndRecordStats();

        runtime.lastSeed = seed;

        // Hub only: one line in the chat mirror per round. A worker's match
        // is framed by the hub's start/end embeds instead.
        if (!duelWorker) {
            chatLogReporter.hubLine(
                    "🌍 A new round has started (seed " + seed + ")."
            );
        }

        Log.info(
                "[EvictMapGenerator] Done. seed=@ normalHexes=@ filledHexes=@ nucleusCores=@ repairedConnectivityEdges=@ resources=@ teams=@",
                seed,
                round.normalHexes(),
                round.filledHexes(),
                round.normalHexes(),
                round.repairedConnectivityEdges(),
                round.resources().compact(),
                teamManager.compactStatus()
        );
    }

    private void scheduleConnectedPlayerAssignmentScan() {
        long scanSerial = ++connectedPlayerScanSerial;

        scheduleConnectedPlayerAssignmentScan(
                scanSerial,
                CONNECTED_PLAYER_SCAN_ATTEMPTS,
                CONNECTED_PLAYER_SCAN_INITIAL_DELAY_TICKS
        );

        Log.info(
                "[EvictMapGenerator] Scheduled connected-player start assignment scan for up to 30 seconds."
        );
    }

    private void scheduleConnectedPlayerAssignmentScan(
            long scanSerial,
            int attemptsRemaining,
            float delayTicks
    ) {
        Time.run(
                delayTicks,
                () -> {
                    if (
                            !runtime.autoGenerate
                                    || scanSerial != connectedPlayerScanSerial
                                    || attemptsRemaining <= 0
                    ) {
                        return;
                    }

                    assignConnectedPlayersAndRecordStats();

                    if (attemptsRemaining > 1) {
                        scheduleConnectedPlayerAssignmentScan(
                                scanSerial,
                                attemptsRemaining - 1,
                                CONNECTED_PLAYER_SCAN_INTERVAL_TICKS
                        );
                    }
                }
        );
    }

    /**
     * Routes a victory to the duel referee on a worker, or to the normal
     * next-round reset on the hub.
     */
    private void handleVictory(Team winner) {
        if (duelWorker) {
            duelWorkerReferee.handleVictory(winner);
            return;
        }

        handleRoundVictory(winner);
    }

    private void handleRoundVictory(Team winner) {
        runtime.nextSeed = runtime.randomSeed();

        Log.info(
                "[EvictMapGenerator] Round winner: team #@. Prepared random seed @ for the next generated round.",
                winner.id,
                runtime.nextSeed
        );

        reportRoundEnd(winner);

        Events.fire(new GameOverEvent(winner));

        // Best moment for a queued update restart: the fresh process will
        // generate the next round, so no player loses progress.
        restart.onRoundEnded();
    }

    /**
     * The chat mirror's round-end entry: who won, with whom, how, and how
     * long the round ran. Read here, before the reset tears the round state
     * down.
     */
    private void reportRoundEnd(Team winner) {
        boolean fallenWon = winner == TeamManager.FALLEN_TEAM;
        String leaderUuid = teamManager.leaderUuidOf(winner);
        StringBuilder members = new StringBuilder();

        if (!fallenWon) {
            for (String uuid : teamManager.playerUuidsForTeam(winner)) {
                if (!members.isEmpty()) {
                    members.append('\n');
                }

                members.append(
                        Extinction.discord.DiscordFormat.playerName(
                                storedPlayerName(uuid)
                        )
                );

                if (uuid.equals(leaderUuid)) {
                    members.append(" 👑");
                }
            }
        }

        chatLogReporter.roundEnded(
                Extinction.discord.DiscordFormat.playerName(
                        teamManager.displayTeam(winner)
                ),
                members.toString(),
                roundTime.roundRuntimeMillis() / 1000L,
                roundEnd.lastVictoryDescription(),
                fallenWon
        );
    }

    /**
     * A round participant's name for the round-end entry: the live name when
     * connected, the admin store's last name otherwise.
     */
    private static String storedPlayerName(String uuid) {
        Player online = Extinction.players.Players.byUuid(uuid);

        if (online != null) {
            return online.name;
        }

        mindustry.net.Administration.PlayerInfo info =
                Vars.netServer == null
                        ? null
                        : Vars.netServer.admins.getInfoOptional(uuid);

        return info == null || info.lastName == null || info.lastName.isBlank()
                ? uuid
                : info.lastName;
    }

    private void assignConnectedPlayersAndRecordStats() {
        roundTime.rememberConnectedPlayers();
        teamManager.assignConnectedPlayers(this::isDuelSpectator, this::isLockedOrHeld);
    }

    /** On the hub, a locked account - or one still waiting for its verdict - stays on Fallen. */
    private boolean isLockedOrHeld(Player player) {
        return !duelWorker
                && player != null
                && (playerLock.isLocked(player.uuid()) || lockGate.isHeld(player.uuid()));
    }

    /**
     * On a duel worker, anyone who is not one of the two duelists is a viewer.
     */
    private boolean isDuelSpectator(Player player) {
        return duelWorker
                && player != null
                && !duelWorkerReferee.isParticipant(player.uuid());
    }

    // Runs one player-event handler isolated: a throwing listener would otherwise silently skip
    // every handler after it (and the vanilla ones), so the failure is logged with its stage instead.
    private static void guarded(String stage, Runnable handler) {
        try {
            handler.run();
        } catch (Exception exception) {
            PluginLog.err(
                    "Player event handler '" + stage + "' failed.",
                    exception
            );
        }
    }

    private void refreshWorldIndexes() {
        refreshingWorldIndexes = true;

        try {
            Events.fire(new WorldLoadEvent());

            Log.info(
                    "[EvictMapGenerator] Rebuilt vanilla world indexes after runtime terrain generation."
            );
        } finally {
            refreshingWorldIndexes = false;
        }
    }
}
