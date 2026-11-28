# The restructure

Working notes for the one-time restructure on branch `restructure`. This folder is
deleted before the branch is merged into `main`.

## What it is

The plugin as it is today, built cleanly: every file in a folder named after its
feature, small files joined, the big old files cut along their topics, names and
comments a person can read. No new features, no new ideas.

One go on this branch, one commit per step. At the end one push, one GitHub
build, one test on the server by the owner.

## What never changes

- Commands (player, admin, console): names, arguments, descriptions, answers.
- `config/evict-map-generator.properties`: every key and its default.
- The player database `config/evict-players.db`: tables and columns.
- `config/evict.env`, the ban, lock, mute and warning files, and every file
  that travels between the hub and a match server.
- The launch switch `-Devict.duelWorker=true`, the jar name
  `EvictMapGenerator.jar`, the plugin name in `plugin.json`.
- Log lines.
- Gameplay: `docs/GAMEPLAY.md` is the spec.
- The order of event handlers, chat filters and static initialisers, and the
  sequence of random-number calls in map generation.

**One exception: step 1b.** The owner ordered Pure matches and Nerf removed
before any file is moved. That step changes commands, texts and two keys of
the handshake file, and nothing else in this list. From step 2 on the list
holds again, measured against the state after step 1b.

## How a step is checked

`restructure/verify.sh` — build, then four comparisons against the frozen
`-before` lists (written when the restructure began, written anew once after
step 1b):

| Check | What it shows |
|---|---|
| Texts and numbers | Every string and number in the code is still there, exactly as often (`inventory-before.txt`). Moved code passes; lost or doubled code does not. |
| Tests | The scripts in `tests/`: eleven before step 1b, nine after it. |
| Real servers | A real dedicated server boots with the plugin as the hub, and a second one as a match server from a handshake file. |
| Commands and map | The hub lists the same commands (89 before step 1b, 88 after it) and builds the same map from a fixed seed; the match server builds that map on world load; a server without the plugin receives it intact (`smoke-before.txt`: five lines for the maps, two for the order in which the commands are registered - the order `help` prints - then the commands sorted). It also puts a leftover Nerf patch file into the match-server folder and checks that the clean-up deletes it and no patch is loaded. Game version v157.4 only. |

A step that is meant to change one of these lists says so in its plan, names
the lines, and the `-before` file is written anew when the Chef signs off.

## How a step runs

1. **Chef** writes the step below: what moves where, what must not change, what
   is risky.
2. **Coder** does it, runs `restructure/verify.sh`, stages everything, commits nothing.
3. **Reviewer** judges the staged result and runs `restructure/verify.sh` again.
4. **Chef** signs off. The session the owner talks to commits.

## Steps

| # | Step | State |
|---|---|---|
| 0 | Branch, rules, roles, the checks above | done |
| 1 | Target tree: where each file goes, how the big files are cut | done |
| 1b | Remove Pure matches and Nerf completely - the one step that changes behaviour | done |
| 2 | Move every file into its folder — nothing but package, imports, access | done |
| 3 | Join small files that belong together, folder by folder | done |
| 4a | `commands/ConsoleCommands` dissolved: its three entries to `commands/Console`, the work to `map/EvictRuntimeState` and `round/Rules` | done |
| 4b | `map/EvictSettings` dissolved into `Config` | done |
| 4c | `players/PlayerDataManager` cut: database, playtime, stored players, ladder, match history | planned, see "Step 4c" |
| 4d | The two generators cut: layout, walls, liquids, ores | open |
| 4e | `round/TeamManager` cut, with `CoreCapture` and `InviteManager` | open |
| 4f | `EvictMapPlugin`, last | open |
| 5 | Names and comments | open |
| 6 | Docs: `GAMEPLAY.md` readable, `CLAUDE.md`, a short `README.md` | open |
| 7 | Version, clean build, all checks, push | open |

One commit per row: each of 4a to 4f is planned, built, reviewed and
committed on its own.

## Step 1b - remove Pure and Nerf

> **Amendment - the owner's decision after this plan was written.** The
> `/spectate` list keeps its two lines: the names above, the mode below. Only
> the game family goes from the second line (`Extinction • 1v1` becomes
> `1v1`), together with the Pure map and the Nerf mark.
>
> - `SpectateMenu.matchLabel` stays, as one method
>   `matchLabel(String label, MatchMode mode)`. The `map` and `nerf`
>   parameters, the three-argument overload, the Pure arms, ` on <map>` and
>   ` (Nerf)` go. It returns `label + "\n[lightgray]" + mode.label() + "[]"`.
>   The part that strips the old `(mode)` suffix from the names line stays and
>   keeps doing for these modes what it does today.
> - Its callers (`Matches.activeDuels`, `WorkerStatus`) keep calling it, with
>   the shorter argument list.
> - `docs/GAMEPLAY.md`: "`/spectate` (`/s`) lists each match as one button with
>   two lines: the player names above, the game mode below."
> - The expected differences change with it: of the strings in `matchLabel`
>   only the family words, the separator, ` on ` and ` (Nerf)` disappear.
>
> Where the text below says the `/spectate` list goes back to one line, or
> that `matchLabel` is deleted, this amendment wins.
>
> **Second amendment - a piece the plan missed, found by the Coder.**
> `Warnings.MENU_COMMANDS` lists `"maps"`. `/maps` no longer exists, so the
> entry goes; the text comparison then shows `"maps"` two times fewer, not
> one.

The owner: "It was a stop-gap until someone else reopened a real server. Remove
all remains, adapt the UIs." One commit, before step 2. It is the only step on
this branch that changes what a player sees.

- **Pure goes:** the four `PURE_*` modes, the `Extinction | Pure` question at
  the start of `/play`, the map picker, the roster grid, `/maps` and the map
  vetoes, everything a match server does only for a Pure match, and the word
  "Pure" in `/spectate`, announcements and Discord.
- **Nerf goes:** `/play nerf` (`/p nerf`, `/play none`), its option words, its
  marks in menus, invitations, announcements and Discord, the `patch` key of
  the handshake, the patch file a match server is given.
- **Stays, and does what it does today:** Unranked, 1v1 (ranked, with its ELO),
  Teams, Random Teams, FFA, Training, Sandbox; `/play`, `/spectate`, `/restart`
  in Training; map generation; everything outside matches.
- **Not in this step:** no other cleanup, no rename of code, no moved file, no
  new version (`plugin.json` and the revision line stay 1.15.32; step 7 sets
  the version). Delete rather than rewrite: text that stays is not reworded,
  even where it could be shorter now. The Coder changes nothing under
  `restructure/` and nothing in `CLAUDE.md`.

### Two pieces stay, on purpose

Both came with Pure or Nerf. Both protect the live server from files the
update leaves behind, so they move into a file that stays instead of going.

**1. The Nerf patch clean-up.** The game's own loader applies every file in a
server's `config/patches` (newer servers: `config/assets/patches`) to every
map that server hosts; no plugin code is involved. A match-server folder whose
last match was a Nerf match still holds `extinction-nerf.hjson` there. Today
`Nerf.provision` deletes it at that folder's next spawn. Without that, the
next match in the folder - a ranked one included - would be nerfed and nobody
would be told. So the deleting half of `Nerf.provision` stays, in
`WorkerFolder`, run at every spawn before the server is launched. `provision`
is the only way to `launch`, so no match server can start with the file. The
owner has nothing to do. Open point 5 says when it may go.

**2. The hub's map pin.** `PureMaps.load()` tells the server that the hub's
next round is always hosted on the Extinction map
(`Vars.maps.setMapProvider`). Before Pure the hub followed the server's own
shuffle (default mode `custom`): it picks among the maps in `config/maps` and
never repeats the map just played unless it is the only one. With one map in
the folder that was always the Extinction map. With a second map in the folder
the next round is certain to land on it, and the hex map is generated at that
map's size. The PvP maps are still in the live server's `config/maps`. So the
pin stays, in `RoundEnd`, called from the same line of `init()`. With it, maps
left behind do no harm; the owner is asked to delete them only to keep the
folder tidy.

### Files that go whole

| File | Lines | Leaves it first |
|---|---|---|
| `src/Extinction/Nerf.java` | 166 | the clean-up, to `WorkerFolder` |
| `src/Extinction/PureMaps.java` | 118 | the pin, to `RoundEnd` |
| `src/Extinction/PureMatch.java` | 190 | nothing |
| `src/Extinction/PureMenus.java` | 174 | nothing |
| `src/Extinction/PureRoster.java` | 240 | nothing |
| `src/Extinction/MapVetoes.java` | 113 | nothing |
| `tests/PureMapsTest.java` | 230 | nothing |
| `tests/test-nerf.ps1` | 30 | nothing |
| `tests/test-nerf-worker.ps1` | 122 | nothing (what it covered: see "The match-server test") |

Every field, method and nested type of the six source files is deleted,
except the pieces named in the next section.

### The two moves

These are the only lines of code that move. Text unchanged except where said.

**From `Nerf` to `WorkerFolder`.**

- The constant `FILE_NAME = "extinction-nerf.hjson"` moves and is called
  `LEFTOVER_NERF_PATCH`. It stands after `WORKER_LOG_FILE`.
- New `public static void removeLeftoverNerfPatch(File workerConfig) throws
  IOException`, placed right after `provision`. Its body is the first four
  statements of `Nerf.provision`: the two `Path` lines (`legacy`, `current`)
  and the two `Files.deleteIfExists` lines. The `if (nerf) { ... }` that
  writes the file and the text block `PATCH` are deleted.
- Comment above it, two lines: the removed Nerf rebalance left this file in
  folders whose last match was a Nerf match; the server applies whatever lies
  in these two folders, so it is deleted before every launch.
- `public`, as `Nerf.provision` is today, so the real-server check can call it
  on a prepared folder.

**From `PureMaps` to `RoundEnd`.**

- `isExtinctionMap(Map)` moves whole. Its comment becomes "The map the hub
  plays and every match server hosts."
- New `public static void pinNextMap()`, built from `load()`: the local
  `Map extinction = null;`; the `for` over `Vars.maps.customMaps()` with only
  its first `if`, which assigns `extinction` (the `continue`, `countCoreTeams`
  and `MAPS.add` are deleted); then the `if (extinction != null) { ... } else
  { ... }` block as it stands. `MAPS.clear()` and the final
  `PluginLog.info("Pure maps: @ playable (@).", ...)` are deleted.
- The warning in the `else` loses its first two words. It reads `The
  Extinction map '@' is not in config/maps; the next round follows the
  server's map shuffle.`
- Comment above it, two lines: hub start-up pins the next round to the
  Extinction map; with another map in `config/maps` the server's shuffle would
  rotate onto it and the round would be generated at that map's size.
- Both stand at the end of `RoundEnd`, `pinNextMap` first. `RoundEnd` gets
  the imports `mindustry.Vars`, `mindustry.maps.Map` and
  `Extinction.core.util.PluginLog`.

Deleted from `PureMaps` with the rest: the record `PureMap`, the list `MAPS`,
`countCoreTeams`, `summary`, `forMode`, `exists`.

### Edits, file by file

Order of work: the two moves; delete the six source files; then the files
below from top to bottom. After the deletions the compiler points at every
remaining use; what it cannot see (comments, texts, docs, tests) is in the
lists below. "Goes" means deleted.

**`MatchMode`**

- The constants `PURE_TRAINING`, `PURE_1V1`, `PURE_2TEAM`, `PURE_4TEAM` and the
  comment line above them go. `SANDBOX(...)` is the last constant again and
  ends with `;`.
- `PURE` goes from the `Rule` list.
- The methods `pure()` and `mapTeams()` go, each with its comment.
- `fromId` stays as it is: an unknown id still reads as `ONE_VS_ONE`.

**`MatchSlot`**

- The fields `nerf` and `map` (with its comment line) go.
- `modeLabel()` and its comment go. Its eight callers ask `mode.label()`
  instead, as before Pure.

**`MatchHandshake`**

- The fields `nerf` and `map` (with its comment) go, with their constructor
  parameters and assignments.
- `write`: the two lines that set `"patch"` and `"map"` go.
- `read`: the two lines that read them go; `return new MatchHandshake(...)`
  loses the two arguments.
- The file is then written and read as before Pure: `mode`, `label`,
  `team.count`, `team.N`, `name.<uuid>`, `hub.ip`, `hub.port`. The fallback for
  an older hub's file (`player1.uuid`, `player2.uuid`) stays.

**`Matches`**

- `requestMatch`: three methods become one, `requestMatch(MatchMode mode,
  List<List<Player>> rosterTeams)`, with the body of today's four-argument
  method without the lines `slot.map = map;` and `slot.nerf = nerf;`. Its
  comment keeps the first two sentences; "A Pure match names its map; null =
  Extinction." goes.
- `matchLabel`: `slot.modeLabel()` becomes `mode.label()` (the local `mode`).
  The signature stays.
- `announceMatchStart`, `redirectPlayers`, `matchStatuses`, `viewDuel`:
  `slot.modeLabel()` becomes `slot.mode.label()`.
- `spawnAndRedirect`: `WorkerFolder.launch(workerDir, slot.port, slot.map)`
  loses its third argument.
- `activeDuels`: `SpectateMenu.matchLabel(slot.label, slot.mode, slot.map,
  slot.nerf)` becomes `slot.label`.
- The record `MatchStatus` keeps its component name `modeLabel`; `DiscordStatus`
  reads it and is not touched.

**`WorkerReports`**

- `matchStarted`, `reportMatchEnd`, `reportAbandoned`: `slot.modeLabel()`
  becomes `slot.mode.label()`.
- `reportMatchEnd`: the line `case "gameover" -> "Game over.";` goes. Only a
  Pure Training wrote that reason.

**`WorkerFolder`**

- Gets the clean-up (see "The two moves").
- `provision`: the comment over the maps copy becomes `// Maps are refreshed
  every spawn.`; the copy line stays. The line `Nerf.provision(workerConfig,
  slot.nerf);` becomes `removeLeftoverNerfPatch(workerConfig);`, same place.
- `launch`: the parameter `String pureMap` and the comment line "A Pure worker
  hosts ..." go. The `if (pureMap == null) ... else ...` becomes the one line
  it held before Pure: `writeCommand(stdin, "host " + Config.duelWorkerMap +
  " pvp");`.

**`WorkerStatus`**

- `siblingLabel`: the body becomes the two lines from before `37db10f` (`git
  show 37db10f^:src/Extinction/WorkerStatus.java`): read the sibling
  handshake's `label`; answer `"Match on port " + port` when it is empty, else
  the label.

**`SpectateMenu`**

- Both `matchLabel` methods and the comment above them go. Nothing else.

**`Referee`**

- The fields `pure` and `nerf` go.
- `begin()`: the block `if (mode.pure()) { pure.begin(); }` goes. The `begun`
  guard stays: `/restart` fires a second `PlayEvent`.
- `handlePlayerJoin`: the line that sends the Nerf warning goes; the comment
  and block that call `pure.place(player)` go.
- `handleVictory`: the comment line "Pure core counts ..." goes. The block `if
  (mode.pure() && mode.solo()) { endSoloSession("gameover"); return; }` and its
  comment go. `winnerUuids` loses its first arm and reads `winnerPlayer != null
  ? rosterOf(winnerPlayer.uuid()) : new ArrayList<>()`. `outcome` loses its
  first arm and reads `winnerName + "[accent] won the " + mode.label() + "."`.
  The `winnerName` line and the `Call.sendMessage` line stay as they are.
- `winningRosterNames`: `if (member == null && !mode.pure())` becomes `if
  (member == null)`; the append below it becomes
  `names.append(PlayerNames.displayName(member));` - its other arm could only
  be reached in a Pure match.
- `update()`: the block `if (mode.pure()) { pure.update(); }` goes.
- `loadHandshake`: the line `nerf = handshake.nerf;` goes. The log line loses
  ` patch=@` and its argument `nerf ? "nerf" : "none"`; it reads `Duel worker
  loaded handshake: hub=@:@ mode=@ teams=@ players=@.` as before `ca657f1`.
- Stay, they have other users: `setStillCompeting`, `demoteToSpectator`,
  `rosterTeams()`, `outUuids()`, `endSoloSession`, `SiblingMatch`.

**`MatchHistory`**

- `recordNoContest`: `|| mode.pure()` goes from its first line.

**`MatchDraft`**

- The fields `nerf` and `map` (with its comment) go.
- Three constructors become one, `MatchDraft(MatchMode mode, String
  challengerUuid, int teamCount)`, with the body of today's five-argument one
  without `this.map = map;`, `this.nerf = nerf;` and the `for` loop over
  `mode.mapTeams()`. The comment "A Pure team draft starts ..." goes.
- `summary()`: `|| mode.pure()` goes; its comment says `(Teams)` instead of
  `(Teams and Pure)`.
- `namesOf` stays `static`.

**`MatchDrafts`**

- `begin`: two methods become one, `begin(Player challenger, MatchMode mode,
  int teamCount)`; it builds `new MatchDraft(mode, challenger.uuid(),
  teamCount)`.
- Go, each with its comment: both `beginPure`, `draftOf`, `cancel`, `done`.
- `register` stays a private method; `begin` is its only caller now.
- `openPickMenu`: the menu title is `title` (without `+
  Matchmaking.nerfTitle(draft.nerf)`).
- `sendDraftInvites`: its first four lines (the `draft.mode.pure() &&
  matchmaking.isBusy(...)` check) go. Invite title: `"[accent]" +
  draft.mode.label() + " invite"`. Invite text: `... + "[white] invited you to
  a " + draft.mode.label() + " match.\n\n" + summary`; `Matchmaking.describe`
  and `Matchmaking.nerfWarning` go from it.
- `launchDraft`: its first four lines (the veto check) go. `||
  draft.mode.pure()` goes from the `TEAMS` test.
  `matches.requestMatch(wireMode, rosters, draft.map, draft.nerf)` loses its
  last two arguments.

**`Challenges`**

- `openSelectionMenu`: two methods become one, `openSelectionMenu(Player
  player, MatchMode mode)`. It stores `new Selection(mode, targetUuids)`. Menu
  title: `"[accent]" + mode.label()`.
- `handleSelection`: the `if (mode.pure()) ... else ...` at its end becomes the
  one call `sendChallenge(player, opponent, mode);`.
- `sendChallenge(Player player, Player opponent, MatchMode mode)` stays a
  method of its own. Its first two checks go (`opponent == null`, and
  `mode.pure() && matchmaking.isBusy(player.uuid())`): the first could only
  fail after the map picker, and `handleSelection` has checked the opponent
  already. It then starts with the comment "Refuse instead of overwriting
  their pending entry." It stores `new PendingChallenge(player.uuid(), mode,
  serial)`. Menu title: `"[accent]" + mode.label() + " Challenge"`. The menu
  text ends `+ mode.label() + "."`.
- `handleChallengeResponse`: the veto block (`mode.pure() &&
  matchmaking.mapVetoes.blocks(...)`, five lines) goes.
  `matches.requestMatch(mode, rosters, pending.map(), pending.nerf())` loses
  its last two arguments.
- Records: `Selection(MatchMode mode, List<String> targetUuids)` and
  `PendingChallenge(String challengerUuid, MatchMode mode, int serial)`.

**`Matchmaking`**

- The imports `java.util.HashMap` and `java.util.Map` go.
- The fields `pure`, `mapVetoes`, `gameMenuId`, `nerfByUuid` go. `challenges`
  and `drafts` keep today's access.
- Constructor: the two lines that create `PureMenus` and register
  `handleGameSelection` go.
- `handlePlayerLeave`: the three lines for `nerfByUuid`, `pure` and
  `mapVetoes` go; `challenges`, then `drafts`, stay in that order.
- Go, each with its comment: both `describe`, `nerfTitle`, `nerfWarning`, all
  three `openGameMenu`, `handleGameSelection`, `currentNerf`.
- `openModeMenu(Player player)` becomes `public` and starts with the two
  checks that open `openGameMenu(Player, boolean)` today, text unchanged: the
  `player == null` return, and the `!matches.isConfigured()` message with its
  return. Its menu title is `"[accent]Play"`. Text and buttons stay.
- `handleModeSelection`: the line `boolean nerf = currentNerf(player);` goes.
  The four arms read `challenges.openSelectionMenu(player, mode)`,
  `drafts.begin(player, mode, 0)`, `openTeamCountMenu(player)`,
  `startSoloMatch(player, mode)`.
- `openTeamCountMenu`: menu title `"[accent]Random Teams"`.
- `handleTeamCountSelection`: `drafts.begin(player, MatchMode.RANDOM_TEAMS,
  teamCount)`.
- `startSoloMatch`: three methods become one, `private void
  startSoloMatch(Player player, MatchMode mode)`, with the body of today's
  four-argument one and `matches.requestMatch(mode, rosters)`.
- Not touched: `MODE_MENU_OPTIONS`, the constants, `excludeFromPickers`,
  `isBusy`, `otherOnlinePlayers`, `onlinePlayerByUuid`.

**`commands/Player`**

- The imports `Extinction.PureMatch` and `Extinction.Referee` go. The
  parameter `Referee referee` of `register` goes: only the Pure `/die` used
  it.
- `die`: the comment line above it goes; its handler is `ctx ->
  roundEnd.surrender(ctx.sender())`.
- `play`: no `.args(...)`; description `Start a match: Unranked, 1v1, Teams,
  Random Teams, FFA, Training or Sandbox.`; handler `ctx ->
  matchmaking.openModeMenu(ctx.sender())`. All three as in `5fc8af6`.
- `p`: no `.args(...)`; handler as `play`. Its description stays.
- The `maps` entry goes. Every other entry keeps its place in the order.

**`RoundEnd`**

- Gets the pin (see "The two moves").
- First line of the file: `// Ending an Extinction round from chat: /die
  surrenders a team, /over calls a decided round early; and the map the next
  round is hosted on.`
- The comment over `surrender` becomes `// /die on the hub or a match
  server.`

**`EvictMapPlugin`**

- `init()`, hub branch: the comment and the call `PureMaps.load();` become
  `// Hub only: the next round stays on the Extinction map.` and
  `RoundEnd.pinNextMap();`, same place (after `WorkerFolder.refreshJars()`,
  before `discordStatus.start()`).
- `PlayEvent` handler: the two comment lines above
  `duelWorkerReferee.begin();` go. The call stays the first line of the
  handler. Do not move it back inside `if (duelWorker)`: that would change its
  order against the join scan for every match.
- `bootstrap()`: the comment line goes; `if (!PureMatch.pureWorker())
  Rules.apply();` becomes `Rules.apply();`.
- `registerClientCommands`: the call to `Extinction.commands.Player.register`
  loses the argument `duelWorkerReferee`.
- The revision line is not touched.

**Shaped by Pure, but not Pure - left as it is today.** Undoing these would
be a second change: `Matches.matchLabel` and `announceMatchStart` take the
slot instead of the mode; `Challenges.sendChallenge` and
`MatchDrafts.register` are methods of their own; `MatchDraft.namesOf` is
static; `Matchmaking.challenges` and `.drafts` are not private;
`Referee.begin()` is called first in `PlayEvent` and guarded by `begun`;
`WorkerFolder.provision` copies `config/maps` at every spawn (before Pure:
once, when the folder was new).

**Not touched, although a search for "pure" finds them** (the word in its
ordinary meaning, one comment line each): `BanCascade`, `Elo`, `Help`, `IpApi`,
`VpnApi`, `round/HexGeometry`, `round/TeamManager`, `discord/ChatLogMessage`,
`discord/DiscordBotChannel`. Also not touched: `DiscordStatus`,
`ChatLogReporter` and `ChatLogMessage` take the mode's name as a text and never
knew about Pure or Nerf; `Config` has no Pure or Nerf key; `Help` lists what
is registered.

### The UI afterwards

| Where | After this step | Taken from |
|---|---|---|
| `/play`, `/p` | opens the mode menu at once: title `Play`, text `Select a game mode.`, buttons `Unranked`, `1v1` / `Teams`, `Random Teams` / `FFA`, `Training` / `Sandbox` / `Cancel` | `5fc8af6` |
| `/play` with no match server set up | `The match server is not set up yet. Ask an admin.` | unchanged text |
| `/play nerf`, `/p none`, any word after `/play` | the game's own `Too many arguments. Usage: /play` | `5fc8af6`: no arguments |
| `/maps` | the game's own "Unknown command" answer | - |
| `/help` | row `/play (/p) - Start a match: Unranked, 1v1, Teams, Random Teams, FFA, Training or Sandbox.` without `[option]`; no `/maps` row (20 rows instead of 21, still 4 pages) | `5fc8af6` |
| opponent picker (Unranked, 1v1) | title is the mode's name; text `Select a player to challenge to a <mode>.` | `5fc8af6` |
| challenge | title `<mode> Challenge`; text `<name> has challenged you to a <mode>.` | `5fc8af6` |
| pick menu (Teams, Random Teams, FFA), team-count menu | titles without ` (Nerf)` | `5fc8af6` |
| invite | title `<mode> invite`; text `<name> invited you to a <mode> match.`, an empty line, the rosters | `5fc8af6` |
| hub announcement | `Match starting: <names> (<mode>)` - never ` on <map>`, never `(Nerf)` | unchanged for these modes |
| `Connecting you to your <mode>...`, `Connecting you to the <mode> as a spectator...` | the mode's name only | `dc885e8^` |
| `/spectate` list, on the hub and on a match server | one line per match again: `A vs B` (Unranked), `A vs B (1v1)`, `A, B vs C (Teams)`, `A vs B vs C (FFA)`, `A (Training)`, `A (Sandbox)`. Today it has a second line, `Extinction • <mode>`. | `37db10f^` |
| Discord chat mirror, start and end embed | the title ends with the mode's name only; "Game over." as the way a match ended is gone | `dc885e8^` |
| Discord status | each match is named by its mode alone, never ` on <map>`, never `(Nerf)` | `dc885e8^` |
| joining a match server | no Nerf warning line | `ca657f1^` |
| end of a match | `<names> won the <mode>. Returning to the lobby in 5 seconds...` | unchanged |
| `/die` on a match server | always the Extinction surrender | `dc885e8^` |
| console, hub start | the line `Pure maps: N playable (...)` is gone | - |
| console, hub start, Extinction map missing | `The Extinction map '<name>' is not in config/maps; the next round follows the server's map shuffle.` | **new wording** |
| console, match server start | `Duel worker loaded handshake: hub=@:@ mode=@ teams=@ players=@.` | `ca657f1^` |

Texts history could not decide - the simplest that fits, for the owner to
see: the warning line above (it starts with "Pure maps: " today); the
replacement sentences in `docs/GAMEPLAY.md` below; the name and the PASS line
of the test that stays (`PlayMenuTest`, "/play checks").

### `docs/GAMEPLAY.md`

Line numbers are today's.

| Line | Today | Afterwards |
|---|---|---|
| 49, `/restart` | "(an Extinction Training match server; the hub, every other mode and Pure Training answer ...)" | "(a Training match server; the hub and every other mode answer ...)" |
| 60 | the paragraph "`/play` first asks **Extinction** \| **Pure** ..." | goes; the section starts with "Game-mode menu: ..." as before Pure |
| 62 | the paragraph "`/play nerf` (`/p nerf`, 1.15.28) ..." | goes |
| 64-76 | "The supplied patch uses ..." and the table of Nerf values | go |
| 89, No contest | "Training, Sandbox and Pure Training are unaffected; Pure competitive modes end the same way and still record nothing." | "Training and Sandbox are unaffected." |
| 91 | "non-Pure competitive rosters get history only" | "competitive rosters get history only" |
| 95, `/spectate` | "... one button with two lines: the player names above, then `Extinction • <game mode>` or `Pure • <game mode> on <map>` below." | "`/spectate` (`/s`) lists each match as one button: the player names, and behind them the mode in brackets for every mode but the casual 1v1 (`A vs B`, `A vs B (1v1)`, `A, B vs C (Teams)`, `A (Training)`)." The rest of the paragraph stays. |
| 97-110 | the whole section "### Pure matches" | goes |
| 116, handshake | "`mode`, `patch` (`none` / `nerf`, missing means `none`), `label`, ..." | "`mode`, `label`, ..." |
| 117, spawn | "... from the hub's jar + `config/mods` + `config/maps` if missing, writes the handshake ..." | "... from the hub's jar (copied if missing) + `config/mods` and `config/maps` (copied at every spawn), deletes a leftover `extinction-nerf.hjson` from the folder's `config/patches` and `config/assets/patches` (the removed Nerf rebalance left it wherever the last match was a Nerf match, and the server applies whatever lies there), writes the handshake ..." |
| 136, mutes | "... on the hub and every match server, including Pure." | "... on the hub and every match server." |
| 256, duel pool | "`duel.worker.map` is the Extinction map: the hub's every round and every Extinction worker host it; every other map in `config/maps` is a Pure map (see Pure matches)." | "`duel.worker.map` is the Extinction map: the hub's every round and every match server host it. The hub pins its next round to it at start-up (`RoundEnd.pinNextMap`): the server's own map shuffle never repeats a map while another one lies in `config/maps`, and the round would be generated at that map's size. The console `nextmap` override still wins." |

Line 172 ("pure friction") is the ordinary word and stays.

`CLAUDE.md` has one sentence about a Pure worker (lines 15-16). It is the
project's instruction file; the Coder does not touch it. See open point 6.

### Tests

| File | What happens |
|---|---|
| `tests/PureMapsTest.java`, `tests/test-nerf.ps1`, `tests/test-nerf-worker.ps1` | deleted |
| `tests/NerfTest.java` | becomes `tests/PlayMenuTest.java` (`git mv`): it loses everything about Nerf and Pure and keeps its walk through `/play` for the seven modes that stay |
| `tests/test-pure-maps.ps1` | becomes `tests/test-play-menu.ps1` (`git mv`): four names change |
| `tests/NoContestTest.java` | one case changes its mode |
| `tests/MatchHistoryTest.java` | one message text |

Why `NerfTest` is not deleted whole: it is the only test that clicks through
`/play`, and this step rewrites `/play` by hand. Its walk is what shows that
every mode that stays still reserves a match server in the right mode.

**`tests/PlayMenuTest.java`** (class `PlayMenuTest`, first line "Standalone
regression checks for the /play menus: every mode reserves a match server in
its mode.")

- `main` keeps: the fresh-folder check, the mock set-up (`Core.app` to
  `Groups.init()`), `Config.duelServerIp`, the `Matches` with the
  `DeferredExecutor`, `workers`, `testMenus(new Matchmaking(matches))`. Its
  last line prints `"PASS: " + checks + " /play checks"`.
- `main` loses: the `client` branch, the `ContentPatchLoadEvent` listener,
  `testProvision()`, the `args.length > 0` branch, the `mapCatalog()` line,
  `testHandshake()`, `testPatch(...)`.
- `testMenus` keeps the four players, the `CommandHandler` and the call to
  `Extinction.commands.Player.register` (one `null` fewer: nine). Then seven
  walks, in today's order, each started by the chat command and ended by
  `launched(...)`:

  | Start | Clicks | Ends with |
  |---|---|---|
  | `/p` | `Training` | `launched(MatchMode.TRAINING)` |
  | `/play` | `Sandbox` | `launched(MatchMode.SANDBOX)` |
  | `/p` | `Unranked`, `Bob`; Bob: `Accept` | `launched(MatchMode.ONE_VS_ONE)` |
  | `/p` | `1v1`, `Bob`; Bob: `Accept` | `launched(MatchMode.RANKED)` |
  | `/p` | `Teams`, `Next team`, `Bob`, `Done`; Bob: `Accept` | `launched(MatchMode.TEAMS)` |
  | `/p` | `Random Teams`, `2`, `Bob`, `Done`; Bob: `Accept` | `launched(MatchMode.TEAMS)` |
  | `/p` | `FFA`, `Bob`, `Done`; Bob: `Accept` | `launched(MatchMode.FFA)` |

  "Start" is `commands.handleMessage("<command>", a)`. Gone from it: every
  `nerf`/`none` word, the `Extinction` click, the kept-menu juggling
  (`selection`, `draft`, `maps` with `mm.openGameMenu(a, "none")` in between),
  every `require` about a Nerf title or warning, and the five Pure walks.
- `launched(MatchMode mode)` keeps three of its five checks: one slot
  reserved; `slot.mode == mode` (the map half of that check goes, message
  "correct game reserved"); `slot.process == null`. The two checks about
  `slot.nerf` and `modeLabel()` go.
- Helpers that stay: both `click`, `field`, `workerSlots`, `require`,
  `DeferredExecutor`, `TestPlayer`. Everything else goes: `testHandshake`,
  `testProvision`, `testPatch`, `testMapPatch`, `testClient`,
  `initializeContent`, `readPatches`, `writePatches`, `resetContent`,
  `assertPatchHealthy`, `fingerprint`, `assertNerfValues`, `requirements`,
  `number`, `begin`, `pickSlot`, `mapCatalog`, and the imports only they used.
- No new check is added.

**`tests/test-play-menu.ps1`**: the text of `test-pure-maps.ps1` with
`build/pure-map-tests` -> `build/play-menu-tests`, `PureMapsTest.java` ->
`PlayMenuTest.java`, `Extinction.PureMapsTest` -> `Extinction.PlayMenuTest`,
`'Pure map checks failed.'` -> `'Play menu checks failed.'`; first line "Run
/play menu regression checks ...".

**`tests/NoContestTest.java`**: the case that starts `setup(MatchMode.PURE_2TEAM,
"paused")` uses `MatchMode.TEAMS` in both places (`setup` and `verify`).
It is not deleted, because it is the only case where an address ban covers a
roster member who is offline (their last address, match paused); that has
nothing to do with Pure. The loop over `MatchMode.values()` shrinks by itself.

**`tests/MatchHistoryTest.java`**: the message of the `withNoContest.size() ==
8` check says "four recorded no contests, solo has no rows". The number stays
8: four modes that record, twice.

No other assertion changes.

### The match-server test

`tests/test-nerf-worker.ps1` was the only test that boots a real match server.
It goes with Nerf. What it covered that is not about Nerf, to be taken over
by `restructure/smoke.ps1` (not the Coder's work) before the lists are frozen
again:

1. **Start-up as a match server.** A real dedicated server started the way
   the hub starts one: `-Devict.duelWorker=true`, the plugin in `config/mods`,
   a `duel.properties` in the working folder (`mode=training`, `label`,
   `team.count=1`, `team.1=<uuid>`, `name.<uuid>`, `hub.ip`, `hub.port`), then
   `config port` and `host <map> pvp` typed in. The plugin loads in the
   match-server role, with no `[E]` line and no exception in the log, and
   the process ends with exit code 0 on `exit` within 50 seconds.
2. **Generation on a match server.** `host` runs the hex generator through
   the world-load path on a 1024x1024 map, then the referee reads the
   handshake and the mode's rules are applied. The hub check only covers the
   hub.
3. **A folder used again.** The same folder is started three times in a row;
   what the run before left behind does not disturb the next start.
4. **The world reaches a client.** The generated world is written as a
   joining player receives it (`NetworkIO.writeWorld`), and a second, plain
   server process without the plugin loads it (`NetworkIO.loadWorld`). On
   build 159 and later also the assets (`writeAssets`, `loadAssets`).
5. **A second game version.** All of the above on `v157.4` and on `v160.7`.
   The hub check runs `v157.4` only.
6. **No patch on a plain match.** After a Nerf match in the folder, the next
   plain start has no content patch (`patches` is 0) and no patch file in
   either folder. This is the guarantee of "Two pieces stay", point 1. The
   new form of the check: put `extinction-nerf.hjson` into `config/patches`
   and `config/assets/patches` of the folder, call
   `Extinction.WorkerFolder.removeLeftoverNerfPatch` on it the way the old
   script called `Extinction.Nerf.provision`, start the server, read
   `patches`.

Gone without replacement: the same run with generation off on a real map
(Pure), and the Nerf values.

`restructure/smoke.ps1` keeps its server jars in `.gradle/nerf-server-cache`,
the folder the deleted script shared with it. The name is the last "nerf"
outside the clean-up; renaming the folder with it avoids a new download.

### What is left on the live server

| On the server | After the update | The owner |
|---|---|---|
| `duel-workers/duel-<port>/config/patches/extinction-nerf.hjson` and `.../config/assets/patches/extinction-nerf.hjson` | deleted by the plugin before that folder's next match | nothing |
| PvP maps in the hub's `config/maps` | never played: `/play` cannot pick them and the pin keeps the hub's rounds off them. They are still copied into a match-server folder at every spawn, as today. | delete everything but the Extinction map (tidy, not needed) |
| PvP maps in `duel-workers/duel-<port>/config/maps` | never hosted: a match server hosts the Extinction map by name and never changes map | may delete |
| `config/evict-map-vetoes.properties` | read by nothing | may delete |
| `config/evict-map-generator.properties` | no key belongs to Pure or Nerf, in this version or any earlier one (checked through history). `duel.worker.map` stays and means what it meant. | nothing |
| `duel.properties` in a folder whose last match was Pure or Nerf (`mode=pure-...`, `patch=...`, `map=...`) | written anew, whole, at that folder's next spawn; read by nothing before | nothing |

**Ids and keys the new code no longer knows.** `MatchMode.fromId` reads an
unknown id as the casual 1v1, as it always did; the keys `patch` and `map` are
simply not read. `status.properties` never carried a mode or a patch. The new
hub cannot meet such a file: it reads status and result files only of match
servers it started itself in this run, deletes a folder's old status, result
and chat files when it reserves the port, and every spawn copies the hub's
plugin jar into the folder, so a hub and its match servers always run the
same version. An old match server can still be running when the new hub
starts only if the old hub was killed instead of stopped (a normal `exit` or
restart closes its match servers). The new hub does not know such a server
and reads nothing of it. The one bad pair is an old hub that is still running
after the new jar was copied in: every spawn takes the jar from `config/mods`,
so the old hub would start new-version match servers with old instructions.
The other modes run fine that way; a Pure match started in that time would
land on its map with nothing left that runs it. The deploy is "copy the jar,
restart"; for this update the restart follows at once (not a queued restart
that waits for the round to end), or the hub is stopped first and the jar
copied then.

### Expected differences

`restructure/verify.sh` cannot end with VERIFIED in this step. Expected: the
build passes, the nine tests pass, the server boots, and exactly two
comparisons fail - with exactly the lines below. Anything else is a finding.

**Commands and map (`smoke-before.txt`).** The four map lines (`seed`, `size`,
`cores`, `tiles`) are identical: generation is not touched. 89 commands become
88. Three lines differ:

```text
gone      player maps  | Choose your Pure maps; deselected maps are vetoed in your matches (hub only).
before    player p [option] | Alias for /play.
after     player p  | Alias for /play.
before    player play [option] | Start an Extinction or Pure match. Add 'nerf' for the Nerf rebalance.
after     player play  | Start a match: Unranked, 1v1, Teams, Random Teams, FFA, Training or Sandbox.
```

`console maps`, `console nextmap`, `console shuffle` and `console
reloadpatches` are the game's own commands and stay.

**Texts and numbers (`inventory-before.txt`).** 2319 lines become 2251. The
difference has two parts.

Part one: every text and number of the six deleted source files. Make that
list from the commit before the step (`HEAD` while the step is only staged),
then let it and the plan's list explain the whole difference. Run it after
`restructure/verify.sh`, which writes `inventory-now.txt`:

```bash
mkdir -p build/verify/gone
for f in Nerf PureMaps PureMatch PureMenus PureRoster MapVetoes; do
  git show HEAD:src/Extinction/$f.java > build/verify/gone/$f.java
done
"$JAVA_HOME/bin/java" restructure/Inventory.java build/verify/gone > build/verify/inventory-gone.txt
awk -F'\t' 'FNR==1{f++} {sub(/\r$/,""); k=$0; sub(/^[0-9]+\t/,"",k); if(f==1)b[k]=$1; else if(f==2)g[k]=$1; else n[k]=$1; all[k]=1}
  END{for(k in all){d=(n[k]+0)-((b[k]+0)-(g[k]+0)); if(d!=0) printf "%+d\t%s\n", d, k}}' \
  restructure/inventory-before.txt build/verify/inventory-gone.txt build/verify/inventory-now.txt | LC_ALL=C sort -t$'\t' -k2
```

The list of the six files has 70 lines; among them are the patch text, the
Pure menus' texts, `"config/evict-map-vetoes.properties"` and the two "Pure
match:" log lines.

Part two: what that command prints - the changes made inside files that
stay. It must print these 65 lines and no other (count change, then the
text). A line that is missing, extra or has another number needs a reason.

```text
-3   " (Nerf)"
-1   " T5 reconstructors, phase weavers, surge smelters, navanax, quasar and vela are changed."
-1   " [lightgray]("
-1   " [scarlet](Nerf)[]"
-1   " match ended without a surviving roster."
-2   " on "
-1   " pvp"
-1   " • "
-11  ""
-1   "' is not a /play option. Available: []none, nerf"
-1   ")[]"
-1   ".[]"
-1   "Choose your Pure maps; deselected maps are vetoed in your matches (hub only)."
-2   "Extinction"
-1   "Extinction: the generated hex map.\nPure: plain Mindustry PvP on a real map."
-1   "Game over."
-1   "Pure "
-1   "Pure 1v1 PvP"
-1   "Pure 2 Team PvP"
-1   "Pure 4 Team PvP"
-1   "Pure Training"
-2   "Pure"
+1   "Start a match: Unranked, 1v1, Teams, Random Teams, FFA, Training or Sandbox."
-1   "Start an Extinction or Pure match. Add 'nerf' for the Nerf rebalance."
-1   "The "
+1   "The Extinction map '@' is not in config/maps; the next round follows the server's map shuffle."
-1   "["
-1   "[EvictMapGenerator] Duel worker loaded handshake: hub=@:@ mode=@ patch=@ teams=@ players=@."
+1   "[EvictMapGenerator] Duel worker loaded handshake: hub=@:@ mode=@ teams=@ players=@."
-1   "[["
-1   "[]"
-1   "[accent]Play"
-1   "[lightgray]Match setup cancelled.[]"
-1   "[scarlet]'"
-1   "[scarlet]Pick at least one player for Team "
-1   "[scarlet]That player is no longer online.[]"
-2   "[scarlet]The chosen map was vetoed. Match cancelled.[]"
-1   "[scarlet]You are already in another match setup.[]"
-1   "\n[lightgray]"
-1   "\n\n[scarlet]This match runs the Nerf rebalance:[] overdrive projectors and domes,"
+1   "assets/patches"
+1   "extinction-nerf.hjson"
-2   "gameover"
-1   "host "
-2   "map"
-1   "maps"
-5   "nerf"
-4   "none"
-2   "option"
-2   "option:string?"
-1   "oregen auto off"
-2   "patch"
+1   "patches"
-1   "pure-1v1"
-1   "pure-2team"
-1   "pure-4team"
-1   "pure-training"
-1   "the challenger is already in another match setup"
-1   "the chosen map was vetoed"
+1   ' '
+1   '_'
-4   0
-3   1
-1   2
-1   4
```

Where the smaller numbers come from: the eleven `""` are the empty-text
fallbacks of the Nerf marks, the option word and the map name (`Matchmaking`
4, `SpectateMenu` 3, `MatchHandshake` 2, `commands/Player` 2); `0`, `1`, `2`,
`4` are the two option numbers of the game menu, the loop and team numbers of
the Pure draft, and the team counts in `MatchMode.mapTeams`.

The eight lines with a plus: three new texts (the `/play` description from
`5fc8af6`, the handshake log line from before `ca657f1`, the reworded map
warning) and the five kept pieces that only changed file (the patch file's
name and its two folders in `WorkerFolder`; the space and the underscore of
`isExtinctionMap` in `RoundEnd`, each +2 for the move and -1 for the Pure
`host` line).

**Searches afterwards.**

- `grep -rniE "pure|nerf" src` finds only: the nine ordinary-word comment
  lines named above, and the clean-up in `WorkerFolder` (constant, method, its
  call, its comment).
- `grep -rniE "pure|nerf|veto" tests` finds nothing.
- `grep -rnE "mapTeams|slot\.modeLabel\(\)|nerfTitle|nerfWarning|openGameMenu|gameMenuId|mapVetoes|pureWorker|SpectateMenu\.matchLabel|Matchmaking\.describe" src tests`
  finds nothing. (`status.modeLabel()` and `match.modeLabel()` in
  `DiscordStatus` are record fields and stay.)
- `grep -niE "pure|nerf|veto" docs/GAMEPLAY.md` finds two lines: "pure
  friction", and the sentence about the leftover patch file. The command
  `/maps` is named nowhere in it.

### Where an order could change without anyone noticing

- **Menu numbers.** Six menus are no longer registered: one in `MapVetoes`
  (the first of all in `Matchmaking`), two each in `PureRoster` and
  `PureMenus`, and `gameMenuId`. Every menu registered after them gets a
  lower number. The numbers are never stored, shown or written in code; the
  Reviewer checks that no number is.
- **`PlayEvent`.** `duelWorkerReferee.begin()` stays the first line. Before
  Pure it stood inside `if (duelWorker)`, after the join scan was scheduled;
  it is left where it is today.
- **Hub start-up.** `RoundEnd.pinNextMap()` stands exactly where
  `PureMaps.load()` stood. One log line less; the order of the others is the
  same.
- **Player commands.** Only the `maps` entry leaves the list; the order of
  the others is the order `/help` shows after its fixed rows.
- **`Matchmaking.handlePlayerLeave`.** `challenges`, then `drafts`.
- **`Referee.handleVictory`.** `bans.checkHub()` stays the first test; the
  order result file, chat message, return to the hub, log line stays.
- **`MatchMode`.** The four constants leave the end of the list, so no other
  mode changes its position. `Rule.PURE` leaves the middle of a private list
  that is never stored.
- **Rules.** `Rules.apply()` in `bootstrap()` now runs on every process, as it
  already did on every process that was not a Pure match server.
- **Map generation** is not touched: no file of `gen/`, no random call. The
  map fingerprint proves it.

### Sign-off

1. Coder: builds, runs `restructure/verify.sh`, compares its two failures
   with "Expected differences", stages everything, commits nothing.
2. Reviewer: the same comparison from the staged tree, the four searches,
   and a read of `Matchmaking`, `Challenges`, `MatchDrafts`, `Referee`,
   `WorkerFolder` and `RoundEnd` against this plan.
3. Chef: `ACCEPTED`, or the list of what is wrong.
4. `restructure/smoke.ps1` takes over the match-server cover. Then both
   `-before` lists are written anew from the accepted tree and committed with
   the step. From then on a difference is a finding again.

## Step 4a - ConsoleCommands

`commands/ConsoleCommands.java` (367 lines) is deleted. Its three commands
become the first three entries of `commands/Console`. What `oregen` does goes
to `map/EvictRuntimeState`, what `corecap` does to `round/Rules`; the console
texts of `chatlog` stay with its entry, as in the fifteen entries already
there. One commit. Nothing an admin can see changes, and both `-before` lists
stay as they are. 97 files become 96.

Line numbers are the old file's (`git show
HEAD:src/Extinction/commands/ConsoleCommands.java`). "Unchanged" means the
text moves character for character; only its indentation follows the new
place. No `Log.` call becomes a `PluginLog.` call, and no text is reworded.
In the code blocks below, a comment that starts with `// lines` stands for
those lines of the old file and is not typed; every other comment is typed
as it stands. Order of work: `Rules`, `EvictRuntimeState`, `Console`, the
plugin, then `git rm` the old file. Nothing under `restructure/`, `tests/`
or `docs/` is touched.

### Every piece of the old file

| Lines | Piece | Goes to |
|---|---|---|
| 1-31 | `package`, imports, class comment, class line | deleted |
| 33-35 | fields `runtime`, `settings`, `terrain` | parameters of `Console.register` |
| 36-37 | fields `teamManager`, `playerDataManager` | deleted: nothing in the file reads them |
| 39-40 | field `chatLogReporter`, its comment | parameter of `Console.register`; what the comment says goes above the entry |
| 42-43 | field `discordModCommands`, its comment | deleted: `Console.register` already receives the same value as its parameter `discord` |
| 45 | field `generate` | parameter of `Console.register` |
| 47 | constant `MAX_CORECAP_INCREMENT` | `Rules`, after the field `damageApplied` |
| 49 | field `extraCoreCapPerCore` | `Rules`, after that constant; becomes `static` |
| 51-69 | constructor | deleted |
| 71-72, 92-93 | `register`: its frame, its `new Commands()`, its `installConsole` | deleted: the entries use the ones `Console.register` has |
| 74-80 | entry `oregen` | `Console.register`, first entry |
| 82-85 | entry `corecap` | second entry |
| 87-90 | entry `chatlog` | third entry, directly before `matchstatus` |
| 95-117 | `handleOreGenCommand`, its comment | its body becomes the handler of the `oregen` entry |
| 119-130 | comment above `handleChatLogCommand` | deleted; two lines above the entry replace it (`docs/GAMEPLAY.md`, "Console commands", says the rest already) |
| 131-234 | `handleChatLogCommand` | its body becomes the handler of the `chatlog` entry |
| 236-277 | `handleChatLogPort` | `Console`, after `register`, before `lockStatusLine` |
| 279-287 | `warnIfTokenMissing` | `Console`, after `handleChatLogPort` |
| 289-306 | `generateTerrain` | `EvictRuntimeState`, after `parseSeedOrRandom` |
| 308-321 | `setSeed` | `EvictRuntimeState`, after `generateTerrain` |
| 323-329 | `showStatus` | `EvictRuntimeState`, after `setSeed` |
| 331-366 | `addCoreCap` | `Rules`, after `applyMatchMode` |

### `commands/Console`

- New imports: `Extinction.discord.chatlog.ChatLogReporter`,
  `Extinction.map.EvictRuntimeState`, `Extinction.map.EvictSettings`,
  `Extinction.map.EvictTerrainGenerator`, `Extinction.round.Rules` at the end
  of the `Extinction` block; `arc.util.Log` after `arc.util.CommandHandler`;
  `java.util.function.LongConsumer` after `java.util.List`.
- `register` gets five parameters directly after `handler`, in this order:
  `EvictRuntimeState runtime, EvictSettings settings, EvictTerrainGenerator
  terrain, LongConsumer generate, ChatLogReporter chatLogReporter`. The other
  thirteen keep their names and their order.
- The three entries stand directly after `Commands commands = new
  Commands();`, in this order, an empty line between them. `args` and
  `description` are lines 75-76, 83-84 and 88-89, unchanged.

`oregen` - the shape of the `round` entry. The handler is lines 97-116
unchanged, except: the two parameters become the two locals, and the three
calls go to `runtime`.

```java
        // No argument is the status; gen, seed and auto are the old separate commands.
        commands.command("oregen").console()
                .args("action:string?", "value:string?")
                .description("Terrain generator: status, gen [seed], seed <n/random>, auto on/off.")
                .run(ctx -> {
                    String action = ctx.str("action", "").trim().toLowerCase();
                    String value = ctx.str("value", "").trim();
                    String[] args = value.isEmpty() ? new String[0] : new String[]{value};

                    switch (action) {
                        case "" -> runtime.showStatus(settings, terrain);
                        case "gen" -> runtime.generateTerrain(args, generate);
                        case "seed" -> runtime.setSeed(args);
                        case "auto" -> {
                            // lines 104-113, unchanged
                        }
                        default -> Log.err("[EvictMapGenerator] Use: oregen [gen [seed] | seed <n/random> | auto on/off]");
                    }
                });
```

`corecap`:

```java
        commands.command("corecap").console()
                .args("additional-per-core:int")
                .description("Add unit-cap capacity to every core.")
                .run(ctx -> Rules.addCoreCap(ctx.raw()));
```

`chatlog` - the handler is lines 132-233 unchanged, behind one new first
line, except in three places: `discordModCommands` becomes `discord` (three
times, lines 187-189); `warnIfTokenMissing()` becomes
`warnIfTokenMissing(chatLogReporter)` (line 226); `handleChatLogPort(target,
value)` becomes `handleChatLogPort(chatLogReporter, target, value)` (line
232). The test `chatLogReporter == null` stays the first thing it does.

```java
        // Never takes the bot token: typed here it would sit in the server log for good. What each word does:
        // docs/GAMEPLAY.md, "Console commands". chatLogReporter is null on a duel worker.
        commands.command("chatlog").console()
                .args("target:string?", "value:string?")
                .description("Discord chat mirror: status, setup <server-id>, hub/<port> + channel id, reload, off, test.")
                .run(ctx -> {
                    String[] args = ctx.raw();

                    // lines 132-233
                });
```

The two helpers, after `register`:

```java
    // chatlog <port> <channel-id/off>: the channel of one match server.
    private static void handleChatLogPort(ChatLogReporter chatLogReporter, String target, String value) {
        // lines 237-276, unchanged except line 265: warnIfTokenMissing(chatLogReporter);
    }

    // A channel wired up without a token posts nothing; say so.
    private static void warnIfTokenMissing(ChatLogReporter chatLogReporter) {
        // lines 280-286, unchanged
    }
```

### `map/EvictRuntimeState`

- New imports: `arc.util.Log` before `java.util.Random`, with an empty line
  between; `java.util.function.LongConsumer` after `java.util.Random`.
- The class comment becomes: "The next seed, the last seed and the
  generation switch, and what console 'oregen' does with them."
- The three methods stand at the end, in the old order. Each becomes
  `public` and loses the prefix `runtime.`, because the object is now
  `this`; nothing else changes.

```java
    // Console 'oregen gen [seed]': a new map on the running server, at once.
    public void generateTerrain(String[] args, LongConsumer generate) {
        // lines 290-305; line 290 reads: Long seed = parseSeedOrRandom(args);
    }

    // Console 'oregen seed <n/random>': the seed of the next generated map.
    public void setSeed(String[] args) {
        // lines 309-320; "runtime." goes five times (lines 310 twice, 311, 316, 317)
    }

    // Console 'oregen': the generator's status.
    public void showStatus(EvictSettings settings, EvictTerrainGenerator terrain) {
        // lines 324-328; "runtime." goes five times (lines 324, 325 twice, 326 twice)
    }
```

`generateTerrain` keeps its `try`/`catch` around `generate.accept(seed)` and
keeps `mindustry.gen.Groups` written in full. The three fields, the three
methods already there and the constructor are not touched, and neither is
`TrainingRestart`, the other user of this object.

### `round/Rules`

- No new import: `Log`, `Vars`, `Blocks` and `Team` are there.
- First line of the file: `// Game rules: the state rules and banned blocks
  set at every PlayEvent, the one-time turret and core-unit damage tweaks,
  and console 'corecap'.`
- After the field `damageApplied`, an empty line between:

```java
    // Console 'corecap': the most one call may add, and what all calls have added in this process.
    private static final int MAX_CORECAP_INCREMENT = 10000;
    private static int extraCoreCapPerCore = 0;
```

- After `applyMatchMode`:

```java
    // Console 'corecap <n>': n more unit cap per core, for the cores standing now and every core still to come.
    public static void addCoreCap(String[] args) {
        // lines 332-365, unchanged, the block comment included
    }
```

### `EvictMapPlugin`

- **Loses** the field `consoleCommands` with its initialiser (lines 268-280
  of the plugin file); one empty line stays between `wordFilter` and
  `refreshingWorldIndexes`. Nothing takes its place: the constructor only
  stored its eight arguments - no menu, no event, no filter - so no other
  field moves and no menu number shifts.
- **Loses** the line `consoleCommands.register(handler);` in
  `registerServerCommands`.
- **Gains**, in the same place, five arguments in the call that was the
  second line and is now the only one. The last line is today's argument
  list from `matches` on, unchanged.

```java
    @Override
    public void registerServerCommands(CommandHandler handler) {
        Console.register(
                handler,
                runtime,
                settings,
                terrainGenerator,
                // oregen gen regenerates the live map in place with no fresh snapshot,
                // so connected clients only see the new terrain via the per-tile sync.
                seed -> generate(seed, true),
                duelWorker ? null : chatLogReporter,
                matches, roundTime, playerStats, restart, duelWorker ? null : banLog, duelWorker ? null : discordStatus, duelWorker ? null : playerLock, duelWorker ? null : bans, playerDataManager, duelWorker ? null : discordModCommands, duelWorker ? null : vpnScan, mutes, warnings
        );
    }
```

- No import changes: `Extinction.commands.*` still serves `Console`; the
  three `map` classes are still fields.

### The order of registration

The plugin's eighteen console commands, after the game's own (`help` ...
`dos-ban`). Before: two lists, registered one after the other.

```text
ConsoleCommands.register   oregen corecap chatlog
Console.register           matchstatus playerinfo elo round wordfilter discordstatus banlog discordcommands banplayer vpn free mute unmute warn restart
```

After: one list.

```text
Console.register           oregen corecap chatlog matchstatus playerinfo elo round wordfilter discordstatus banlog discordcommands banplayer vpn free mute unmute warn restart
```

The same eighteen names in the same order as line 6 of `smoke-before.txt`.
Player commands are not touched (line 7).

### Callers, tests, docs

- Callers: only the plugin - the two places above.
- Tests: none changes. No test names `ConsoleCommands`, `Console`,
  `EvictRuntimeState` or `Rules`.
- Docs: none changes. `docs/GAMEPLAY.md` and `CLAUDE.md` name the commands,
  not the class.

### Expected differences

None, in both lists. `restructure/verify.sh` ends with VERIFIED and
`./check.sh` with GREEN.

- `inventory-before.txt`: every text and number of the old file arrives
  once in its new file, the `= 0` of the counter and the `10000` included.
  The new lines hold no text and no number of their own.
- `smoke-before.txt`: the same 88 commands, the same two order lines, the
  same five map lines. The hub's map line runs through the moved `oregen
  gen`, the match server's through the moved `oregen seed`.

### Where it could go wrong without anyone noticing

1. **`Log` or `PluginLog`.** The text comparison sees the texts, not who
   prints them. A moved `Log.info("[EvictMapGenerator] ...")` typed as
   `PluginLog.info` would print the prefix twice, and the three `corecap`
   lines (no prefix today) would gain one. All 42 calls of the old file
   stay `Log.`: 29 land in `Console` (it has none today), 10 in
   `EvictRuntimeState` (none today), 3 in `Rules` (2 today, 5 afterwards).
2. **A match server.** The plugin hands over `duelWorker ? null :
   chatLogReporter`. The plain field is not null on a match server (the
   reporter is built there and never started), so without the `null`
   `chatlog` would work on a dead reporter instead of answering "The chat
   mirror only runs on the hub." The server check never types `chatlog`.
3. **`oregen gen`.** The callback is `generate(seed, true)`. With `false`
   the map on the server is the same - the fingerprint would not notice -
   but connected players would not see it. The `try`/`catch` stays in
   `generateTerrain`; without it a failed generation would be answered by
   the command framework with another log line.
4. **`oregen auto` and `oregen seed`** write into the object the plugin's
   world-load and play handlers read. The plugin hands over its field
   `runtime`, never a new object.
5. **The counter.** One `ConsoleCommands` object lived as long as the
   server process; the static field in `Rules` does the same. `Rules.apply`
   does not touch it, at round start or anywhere else.
6. **Order.** The server check records it now (line 6 of
   `smoke-before.txt`); the three entries stand above `matchstatus`.
7. **`return`** inside the two moved bodies now ends a handler instead of a
   method. The effect is the same as long as nothing is added behind the
   `switch`.

### What the Reviewer compares

The lines of the old file that did not arrive unchanged:

```bash
mkdir -p build/verify
flat() { tr -d '\r' | sed 's/^[ \t]*//' | grep -v '^$' | LC_ALL=C sort; }
git show HEAD:src/Extinction/commands/ConsoleCommands.java | flat > build/verify/4a-old.txt
cat src/Extinction/commands/Console.java src/Extinction/map/EvictRuntimeState.java \
    src/Extinction/round/Rules.java src/Extinction/EvictMapPlugin.java | flat > build/verify/4a-new.txt
LC_ALL=C comm -23 build/verify/4a-old.txt build/verify/4a-new.txt
```

Every line it prints must be one this plan names as deleted or changed:
what is left of lines 1-72 (the frame of the class, its fields, its
constructor), the three `.run(` lines with their arguments, eight method
heads, the two comments (95 and 119-130), the three calls in
`handleOreGenCommand`, the three `discordModCommands` lines, the two
`warnIfTokenMissing();`, the `handleChatLogPort(target, value)` line, and
the eight lines of `generateTerrain`, `setSeed` and `showStatus` that held
`runtime.`. Then by eye: the risks above, and the new
`registerServerCommands` against the block in this plan.

### Left as it is, on purpose

- `Console` now prints through `Log` in three entries and through
  `PluginLog` in fifteen. Making them one changes the text list; not here.
- `corecap` checks its number twice: the entry's `int` argument refuses a
  word before `addCoreCap` runs, so its own "must be a whole number" line
  cannot be reached. It moves as it is.
- `register` has nineteen parameters on one line. Step 4b takes `settings`
  out again.
- The comment in `Commands` that names `ConsoleCommands.register()` waits
  for step 5.

## Step 4b - EvictSettings

`map/EvictSettings.java` (889 lines) is deleted. Its values become fields of
`Config`, its load and its save the second half of `Config`'s. `Config`
then reads and writes `config/evict-map-generator.properties` with the
statements the two classes run today, in the same order. One commit.
Nothing an admin can see changes: same keys, same file, same log lines. 96
files become 95.

Line numbers are the old file's (`git show
HEAD:src/Extinction/map/EvictSettings.java`); for every other file they are
`HEAD`'s, the commit of step 4a. "Unchanged" means character for character
plus the word `static`: every moved field and method gets it, because
`Config` is never built as an object. No `Log.` call becomes a `PluginLog.`
call, no text is reworded, and no moved read, check or write is swapped for
a helper of `PropertiesFile` or of today's `Config`. Order of work: the
check of "Proving the file contract" first, run against the old code alone;
then `Config`, the two generators, `ChatLogReporter`, `EvictRuntimeState`,
`Console`, the plugin, the two tests; then `git rm` the old file. Nothing
under `restructure/` or `docs/` is touched.

### Two halves, and why both stay

Today the file has two owners. They read, fail and write differently:

| | First half - `Config` today, 20 keys | Strict half - `EvictSettings` today, 35 keys and one per port |
|---|---|---|
| Reads | key by key | in one go, in a fixed order |
| A bad value | that key keeps its default and the default is written back; an ERR line only for a number out of range | the load ends there with `Could not load persistent settings. Keeping defaults.` What was read before it stays, everything after it keeps its default, nothing is written back, no summary line |
| A number | `1,5` counts as `1.5`; a word is the default, without a line | `1,5` and a word are bad values |
| Writes | its 20 keys onto the file as it lies on disk (`Config.save()`) | its own keys onto the file as it lies on disk |
| Written when | at the end of its load; 13 callers while the server runs | at the end of a good load; by the three chat-mirror methods |

One load that falls back key by key and one save that writes every key
would be simpler. It would also change what lies on disk after a bad value
and after an edit made by hand while the server runs (open point 7). So
both halves stay, inside `Config`: `load()` runs the first half as today
and then calls the new `loadStrict()`; `save()` is not touched;
`saveStrict()` writes the strict keys. Both new methods are private.

### Every piece of the old file

A piece keeps its access word unless the table says it becomes `public`.

| Lines | Piece | Goes to |
|---|---|---|
| 1-23, 889 | `package`, imports, class comment, class line | deleted; `Config` gains the imports it lacks |
| 25-52 | enum `OreKind` | `Config`, nested |
| 54-68 | records `OreSettings`, `WaterSettings` | `Config`, nested; both become `public` |
| 70-71 | `SETTINGS_FILE` | deleted: `Config.FILE` is the same file |
| 72-82 | the ten `DEFAULT_`, `MIN_` and `MAX_` constants | `Config` |
| 84-87 | `fullWallPercent`, `smallWallPercent`, `openPercent`, `passagePercent` | `Config`; become `public` |
| 89-94 | `unitBuildSpeedMultiplier`, its comment | `Config`, stays `private`; new comment |
| 96-107 | `chatLogHubChannel`, `chatLogPortChannels`, their comment | `Config`; become `public`; new comment |
| 109-111 | `CHAT_LOG_HUB_KEY`, `CHAT_LOG_PORT_PREFIX`, `CHAT_LOG_PORT_SUFFIX` | `Config` |
| 113-119 | `bannedBlockNames`, its comment | `Config`, stays `private`; new comment |
| 120-126 | `waterSettings` | `Config`; becomes `public` |
| 128-129 | `oreSettings` | `Config`, stays `private` |
| 131-143 | the constructor | its loop (132-142) becomes a `static { }` block directly under `oreSettings` |
| 145-270 | `load()` | `Config.loadStrict()`, `private` |
| 272-290, 384-414 | `setWallPercentages`, `setUnitBuildSpeedMultiplier`, `setWaterSettings`, `setOreSettings` | deleted: public, and nothing in `src` or `tests` calls them |
| 292-300, 440-442 | `bannedBlockNames()`, `unitBuildSpeedMultiplier()` | deleted: no caller |
| 302-306 | `compactBannedBlockSettings()` | `Config` |
| 308-316, 420-422 | `chatLogHubChannel()`, `chatLogPortChannels()`, `water()` | deleted: their readers read the field |
| 318-346 | `setChatLogHubChannel`, `setChatLogPortChannel`, `clearChatLog` | `Config`. They stay methods: each ends in the strict write, so no caller has to know there are two |
| 348-382 | `readChatLogSettings` | `Config` |
| 416-418 | `ore(OreKind)` | `Config`; becomes `public` |
| 424-438 | `fullWallChance()`, `smallWallChance()`, `openChance()`, `passageChance()` | `map/EvictTerrainGenerator`, `private static`, directly under `chooseEdgeType` |
| 444-490 | `compactWallSettings`, `compactUnitBuildSpeedSettings`, `compactWaterSettings`, both `compactOreSettings` | `Config` |
| 492-621 | the five `set...WithoutSaving`, `splitBannedBlockNames`, `normalizeBlockName` | `Config` |
| 623-683 | `validatePositiveFinite`, `validateRange`, `validateIntRange`, `validatePercentage` | `Config` |
| 685-711, 727-735 | `readDouble`, `readInt`, `readString` | `Config` |
| 713-725 | `readBoolean` | deleted: private, no caller |
| 737-778 | `legacyWaterPatchAttemptsPerHex`, `legacyLargePatchChancePercent` | `Config` |
| 780-872 | `save()` | `Config.saveStrict()`, `private` |
| 874-888 | `oreProperty`, `formatPercent`, `formatNumber` | `Config` |

The lines of the moved text that change - the whole list:

| Old line | Was | Becomes |
|---|---|---|
| 145 | `public void load() {` | `private static void loadStrict() {` |
| 780 | `private void save() {` | `private static void saveStrict() {` |
| 146, 150, 157, 781, 792, 864 | `SETTINGS_FILE` | `FILE` |
| 147, 251, 321, 334, 345 | `save();` | `saveStrict();` |
| 865 | `"EvictMapGenerator persistent settings"` | `COMMENT` |
| 791 | `// Starts from the file so keys owned by Config (or unknown here) are never dropped.` | `// Starts from the file so the first half's keys and unknown keys are never dropped.` |
| 425, 429, 433, 437 | `return fullWallPercent / 100d;` and its three siblings | in the generator, with `Config.` in front of the field |

Everything else arrives unchanged: the comments at 250 and 379, the comment
blocks above the three chat-mirror methods and `readChatLogSettings`, and
`Extinction.round.Attrition.` and `Extinction.Config.` written out in full
in the summary line (255, 256, 259).

### `Config` afterwards

- **Imports added:** `arc.util.Log`; `java.io.FileInputStream`,
  `java.io.FileOutputStream`, `java.io.IOException`; `java.util.Collection`,
  `java.util.EnumMap`, `java.util.LinkedHashSet`, `java.util.Map`,
  `java.util.TreeMap`. Not `java.util.Set`: only a deleted getter used it.
- **The comment above `FILE`** (line 12 of `Config`) becomes `// One file,
  written in two halves: save() and saveStrict(). Each keeps every key it
  does not write.`
- **Where the pieces stand:** the types, constants and fields as one block
  after `extinctionTerrainChangesPerTick`, before the private constructor;
  the methods as one block after `percent`, at the end of the class. Both
  blocks keep the old file's order.

A comment that starts with `// lines` stands for those lines of the old
file and is not typed; every other comment is typed as it stands.

```java
    public static int extinctionTerrainChangesPerTick = 120;

    // The strict half: walls, water, ores, the chat mirror's channels, and two values nothing reads.
    // loadStrict() reads it in one go and stops at the first bad value; saveStrict() writes it, and only it.

    // The six ores and the noise each starts with: scale, threshold, octaves, falloff.
    // lines 25-68: OreKind, OreSettings, WaterSettings

    // lines 72-82: the ten constants

    // Walls between neighbouring hexes, in percent; the four add up to 100.
    // lines 84-87

    // Unit build speed: loaded, saved, printed by 'oregen' and copied into every match server; read by nothing.
    // line 94

    // Discord chat mirror: the hub's channel id and one per match-server port; blank or missing = not mirrored.
    // The bot token is in the secrets file, never here. A match server's copy of the file carries no channel id.
    // lines 106-107, 109-111

    // Banned block ids: the hub writes its live list into every match server's copy of the file.
    // Nothing reads it but the start-up line.
    // line 119

    // Water patches: tries per hex, the normal size, the chance of a large one and its size.
    // lines 120-126

    // lines 128-129
    static {
        // lines 132-142
    }

    private Config() {
    }

    // Reads the file, then writes it back so a new key appears in it at once.
    public static void load() {
        // today's body, unchanged, down to its last line: save();

        // The strict half last: its summary line prints the attrition values read above.
        loadStrict();
    }

    // Writes the keys load() reads itself, and no others; the strict half has saveStrict().
    public static void save() {
        // today's body, unchanged
    }

    // range and percent, unchanged

    // The strict half at start-up. The first bad value ends it: what was read before it stays, the rest
    // keeps its default, nothing is written back and no summary line is printed.
    private static void loadStrict() {
        // lines 146-269
    }

    // lines 302-306, 318-382, 416-418, 444-711, 727-778

    // Writes the strict keys, and no others.
    private static void saveStrict() {
        // lines 781-871
    }

    // lines 874-888
```

In `map/EvictTerrainGenerator`, under `chooseEdgeType`:

```java
    // The four wall settings as chances between 0 and 1.
    private static double fullWallChance() {
        return Config.fullWallPercent / 100d;
    }

    // lines 428-438 the same way: smallWallChance, openChance, passageChance
```

### Readers and writers, file by file

| File, line | Today | Afterwards |
|---|---|---|
| `EvictMapPlugin` 14 | `import Extinction.map.EvictSettings;` | deleted |
| 87 | the field `settings` | deleted; nothing takes its place |
| 120 | `new ...ChatLogReporter(settings)` | `new ...ChatLogReporter()` |
| 156 | `new EvictTerrainGenerator(settings)` | `new EvictTerrainGenerator()` |
| 611-613 | the comment `// Config first: ...`, `Config.load();`, `settings.load();` | `Config.load();` alone |
| 766 | the argument `settings,` of `Console.register` | deleted |
| `commands/Console` 25 | the import | deleted |
| 42 | the parameter `EvictSettings settings` | deleted; the other eighteen keep their order |
| 55 | `runtime.showStatus(settings, terrain)` | `runtime.showStatus(terrain)` |
| `map/EvictRuntimeState` 81 | `showStatus(EvictSettings settings, EvictTerrainGenerator terrain)` | `showStatus(EvictTerrainGenerator terrain)` |
| 85 | `settings.compactUnitBuildSpeedSettings()` | `Config.compactUnitBuildSpeedSettings()`; new `import Extinction.Config;` above `import arc.util.Log;`, an empty line between |
| `map/EvictTerrainGenerator` 8 | the import | `import Extinction.Config;` |
| 39-44 | the field `settings`, the constructor | deleted |
| 206 | the argument `settings` of `ResourceGenerator.generate` | deleted |
| 268 | `ResourceGenerator.presetDescription(settings)` | `ResourceGenerator.presetDescription()` |
| 273 | `settings.compactWallSettings()` | `Config.compactWallSettings()` |
| 1199, 1200, 1220, 1224, 1226, 1230, 1232 | `settings.openChance()` and its siblings, seven calls | the same call without `settings.` |
| `map/ResourceGenerator` 3 | the import | `import Extinction.Config;` |
| 82, 191 | `createOrePresets(EvictSettings settings)`, `createOrePresets(settings)` | `createOrePresets()` |
| 83-94 | six times `EvictSettings.OreSettings x = settings.ore(EvictSettings.OreKind.X);` | `Config.OreSettings x = Config.ore(Config.OreKind.X);` |
| 109 | the parameter type `EvictSettings.OreSettings` | `Config.OreSettings`; the parameter keeps its name |
| 186 | the parameter `EvictSettings settings` of `generate` | deleted |
| 203 | `settings.water()` | `Config.waterSettings` |
| 224-228 | `presetDescription(EvictSettings settings)`, `settings.compactOreSettings()`, `settings.compactWaterSettings()` | `presetDescription()`, `Config.compactOreSettings()`, `Config.compactWaterSettings()` |
| 241, 307 | the parameter type `EvictSettings.WaterSettings` | `Config.WaterSettings` |
| `discord/chatlog/ChatLogReporter` 8 | the import | `import Extinction.Config;` |
| 120, 142-144 | the field `settings`, the constructor | deleted; the class keeps the constructor without arguments Java gives it |
| 159, 160 | `settings.chatLogHubChannel()` | `Config.chatLogHubChannel` |
| 164 | `settings.chatLogPortChannels().entrySet()` | `Config.chatLogPortChannels.entrySet()` |
| 328, 353 | `settings.setChatLogHubChannel(...)` | `Config.setChatLogHubChannel(...)`, same argument |
| 341, 359 | `settings.setChatLogPortChannel(...)` | `Config.setChatLogPortChannel(...)`, same arguments |
| 365 | `settings.clearChatLog()` | `Config.clearChatLog()` |

What the generators read afterwards: the four wall fields through the four
moved one-line methods; `Config.ore(kind)` and `Config.waterSettings`, typed
`Config.OreSettings` and `Config.WaterSettings`; the three status texts.
They read at the moment a map is generated, the reporter when it starts and
when a console command arrives - as today. No value of `Config` is copied
into a field, a constant or a constructor.

### Every key

No key is renamed, added or dropped. A fresh file holds 55: 20 and 35.

**First half - not touched by this step, listed so the table is the whole
file.** yes/no: no key - the default; otherwise yes only for the word `true`
(any case, spaces around it ignored). text: no key - the default; trimmed.
whole and number: no key, or not a number - the default, without a line; a
comma counts as a point; out of range - the ERR line `<name> must be between
<least> and <most>.` and the default.

| Key | `Config` field | Kind | Default in the file | Check, and the name in its ERR line | `all-set` |
|---|---|---|---|---|---|
| `moderation.wordFilter` | `wordFilter` | yes/no | `true` | - | `false` |
| `moderation.vpnScan` | `vpnScan` | yes/no | `true` | - | `false` |
| `moderation.vpnLock` | `vpnLock` | yes/no | `true` | - | `false` |
| `moderation.banAppealUrl` | `banAppealUrl` | text | empty | - | `https://discord.gg/example` |
| `moderation.banBackfillDone` | `banBackfillDone` | yes/no | `false` | - | `true` |
| `discord.webhook.url` | `discordWebhookUrl` | text | empty | - | `https://discord.com/api/webhooks/1/a` |
| `discord.message.id` | `discordMessageId` | text | empty | - | `555` |
| `discord.banlog.webhook.url` | `discordBanLogWebhookUrl` | text | empty | - | `https://discord.com/api/webhooks/2/b` |
| `discord.commands.guild` | `discordCommandGuild` | text | empty | - | `666` |
| `discord.commands.role` | `discordCommandRole` | text | empty | - | `777` |
| `duel.server.ip` | `duelServerIp` | text | empty | - | `203.0.113.5` |
| `duel.server.port` | `duelServerPort` | whole | `6568` | 1 to 65535, `Duel base port` | `7000` |
| `duel.maxWorkers` | `duelMaxWorkers` | whole | `4` | 1 to 10, `Duel max workers` | `6` |
| `duel.worker.map` | `duelWorkerMap` | text | `evict-map` | blank is the default | `other-map` |
| `duel.worker.jar` | `duelWorkerJar` | text | `server-release.jar` | the one text that is not trimmed | `server.jar` |
| `attrition.core.tier1To3Percent` | `attritionCoreTier1To3Percent` | number | `40.0` | 0 to 100, `T1-T3 core attrition`; older key `attrition.tier1To3Percent` | `41` |
| `attrition.core.tier4Percent` | `attritionCoreTier4Percent` | number | `18.0` | 0 to 100, `T4 core attrition`; older key `attrition.tier4Percent` | `19` |
| `attrition.core.tier5Percent` | `attritionCoreTier5Percent` | number | `9.0` | 0 to 100, `T5 core attrition`; older key `attrition.tier5Percent` | `10` |
| `attrition.range.percent` | `attritionRangePercent` | number | `20.0` | 0 to 100, `Range attrition` | `21` |
| `extinction.terrainChangesPerTick` | `extinctionTerrainChangesPerTick` | whole | `120` | 1 to 4096, `Extinction terrain changes per tick` | `240` |

An older attrition key is read, the same way, when its new key is missing
or not a number.

**Strict half - moved.** number and whole: no key, or an empty value - the
value in memory, which is the default. Otherwise the trimmed text must be a
number as Java reads it (`Double.parseDouble`, `Integer.parseInt`): a comma,
a word, or `1.5` for a whole number is a bad value. Out of range is a bad
value too; the table gives the exception's message. text: no key - the
value in memory; trimmed.

| Key | Today in `EvictSettings` | In `Config` | Default in the file | Check | `all-set` |
|---|---|---|---|---|---|
| `wall.fullPercent` | `fullWallPercent`, read through `fullWallChance()` | `fullWallPercent` | `25.0` | 0 to 100: `full-wall must be between 0 and 100.` | `40` |
| `wall.smallPercent` | `smallWallPercent`, `smallWallChance()` | `smallWallPercent` | `25.0` | `small-wall must be ...` | `30` |
| `wall.openPercent` | `openPercent`, `openChance()` | `openPercent` | `25.0` | `open must be ...` | `20` |
| `wall.passagePercent` | `passagePercent`, `passageChance()` | `passagePercent` | `25.0` | `passage must be ...`; then the four together: within 0.0001 of 100, else `Wall percentages must add up to exactly 100.` | `10` |
| `rules.unitBuildSpeedMultiplier` | `unitBuildSpeedMultiplier`; its getter has no caller | `unitBuildSpeedMultiplier`, private | `1.4` | 0 to 100: `Unit build speed multiplier must be between 0.0 and 100.0.` | `2.5` |
| `water.patchAttemptsPerHex` | `waterSettings`, read through `water()` | `waterSettings.patchAttemptsPerHex()` | `1.0` | 0 to 5: `Water patch tries per hex must be between 0.0 and 5.0.`; older keys below | `2.5` |
| `water.normalPatchTiles` | the same record | `waterSettings.normalPatchTiles()` | `3` | whole, 1 to 64: `Water normal patch tiles must be between 1 and 64.` | `5` |
| `water.largePatchChancePercent` | the same record | `waterSettings.largePatchChancePercent()` | `13.33` | 0 to 100: `Water large patch chance must be between 0 and 100.`; older keys below | `40` |
| `water.largePatchTiles` | the same record | `waterSettings.largePatchTiles()` | `8` | whole, 1 to 64: `Water large patch tiles must be ...` | `12` |
| `ore.<kind>.scale` | `oreSettings`, read through `ore(kind)` | `ore(kind).scale()` | by kind, below | above 0: `<kind> scale must be greater than 0.` | below |
| `ore.<kind>.threshold` | the same | `ore(kind).threshold()` | below | 0 to 1: `<kind> threshold must be between 0.0 and 1.0.` | below |
| `ore.<kind>.octaves` | the same | `ore(kind).octaves()` | below | above 0: `<kind> octaves must be greater than 0.` | below |
| `ore.<kind>.falloff` | the same | `ore(kind).falloff()` | below | 0 to 1: `<kind> falloff must be between 0.0 and 1.0.` | below |
| `discord.chatlog.hub.channel` | `chatLogHubChannel`, `chatLogHubChannel()` | `chatLogHubChannel` | empty | none | `111111111111111111` |
| `discord.chatlog.port.<port>.channel` | `chatLogPortChannels`, `chatLogPortChannels()` | `chatLogPortChannels` | no key | found by its beginning `discord.chatlog.port.` and its end `.channel`. What stands between must be a whole number, else the key is passed over without a line. The value is trimmed; an empty one is not taken | four lines: port `6568` = `222222222222222222`, port `7000` = `333333333333333333`, port `abc` = `444444444444444444`, port `6569` = empty |
| `rules.bannedBlocks` | `bannedBlockNames`; its getter has no caller | `bannedBlockNames`, private | empty | none: cut at the commas, each name trimmed, empty and repeated names dropped, order kept | ` router, ,sorter,router` |

| Kind, in this order | scale | threshold | octaves | falloff | `all-set`, same order |
|---|---|---|---|---|---|
| `copper` | `29.94` | `0.82` | `3.1` | `0.13` | `30.94`, `0.72`, `4.10`, `0.03` |
| `lead` | `27.44` | `0.83` | `3.1` | `0.16` | `28.44`, `0.73`, `4.10`, `0.06` |
| `coal` | `24.95` | `0.83` | `1.71` | `0.2` | `25.95`, `0.73`, `2.71`, `0.10` |
| `titanium` | `27.44` | `0.86` | `1.98` | `0.12` | `28.44`, `0.76`, `2.98`, `0.02` |
| `thorium` | `29.94` | `0.88` | `2.2` | `0.14` | `30.94`, `0.78`, `3.20`, `0.04` |
| `scrap` | `24.95` | `0.83` | `2.34` | `0.17` | `25.95`, `0.73`, `3.34`, `0.07` |

**Older keys of the strict half.** Read as stand-ins only; never written,
never removed from the file. Each is read *before* its new key is looked
at, so an older key that is not a number is a bad value even when the new
key is there.

| New key missing or empty | Stand-in |
|---|---|
| `water.patchAttemptsPerHex` | `water.patchAttemptsPercentPerHex`, or if that is missing or empty `water.patchAttemptsPercent`: a percentage, divided by 100 |
| `water.largePatchChancePercent` | `water.largePatchWeight`, with `water.smallPatchWeight` and `water.mediumPatchWeight` (missing = 0): large x 100 / (small + medium + large). A sum of 0 or less: the value in memory |

### Start-up, case by case

```text
bootstrap() today                      bootstrap() afterwards
  Config.load()                          Config.load()
    read the 20 keys                       read the 20 keys              untouched
    Config.save()                          save()                        untouched
  settings.load()                          loadStrict()                  lines 146-269
    no file? write, "Created", return        the same
    read the strict keys, in order           the same
    save()                                   saveStrict()                lines 781-871
    summary line                             the same
  adminSync.load()                       adminSync.load()
```

The same statements in the same order; nothing ran between the two loads
today either. What changes is where the values are held.

| Case | First half | Strict half | In memory afterwards | File afterwards | Log lines, in order |
|---|---|---|---|---|---|
| A good file | reads its keys, writes them back | reads its keys, writes them back | the file's values | every key of both halves, numbers as Java writes them (`40` becomes `40.0`); older keys and keys nobody knows still there; comment lines an admin typed gone, as always | the summary line |
| No file | nothing to read; writes the file with its 20 keys | the file is there now: reads it, adds its 35 keys | every default | 55 keys | the summary line, with the defaults. `Created persistent settings file` is not printed |
| No file, and it cannot be written | ERR `Could not write ...` (or `Could not create directory: ...`) | still no file: tries its own write, says `Created persistent settings file: ...`, returns | every default | none | the first half's ERR; ERR `Could not save persistent settings.` (or `Could not create settings directory: ...`); `Created persistent settings file: ...`; no summary line |
| One bad value among the strict keys | as in a good file | ends at the bad value | first half: the file's values. Strict half: what was read before the bad value is the file's, the rest is default | as the first half left it: every strict key as the admin typed it, the bad one included | ERR `Could not load persistent settings. Keeping defaults.` with the exception; no summary line |
| One bad value among the first half's keys | that key keeps its default; the default is written over the bad value | as in a good file | the default for that key, the file's value for every other | as in a good file, the default in the bad value's place | the ERR line if the value was a number out of range, none if it was a word; then the summary line |

- **What "before the bad value" means.** The strict half reads in this
  order: the four walls (read, then checked together); unit build speed;
  water (four read, older keys first, then checked together); copper, lead,
  coal, titanium, thorium, scrap (four each); the chat mirror's channels;
  the banned blocks. The last two cannot fail and come last, so any bad
  value leaves the chat mirror without channels for that run.
- **After a bad strict value, while the server runs.** A `Config.save()`
  leaves the strict keys in the file as they are. A `chatlog` command
  writes every strict key from memory: defaults over whatever was not read,
  an empty hub channel included. Both as today (open point 7).
- **A file Java cannot read at all** (a broken `\u` escape) stops the first
  half with an exception; the strict half is never reached. As today.
- **The third case corrects the outline,** which called the "Created"
  branch unreachable. It is reached when the first half could not write the
  file. It moves with the rest.

**The one difference.** The two ERR lines that carry an exception print its
stack trace. Its first line - the text, the kind of exception, its message -
is the same; the `at ...` lines below name `Extinction.Config` instead of
`Extinction.map.EvictSettings`, as after every move since step 2.

### Writing the file

| Writer | Called | Keys it sets |
|---|---|---|
| `Config.save()`, not touched | at the end of the first half's load; after `wordfilter`, `vpn`, `banlog`, `discordstatus`, `discordcommands`, the status message's new id, the one-time ban import (13 callers, none touched) | the 20, in the order of the first table |
| `Config.saveStrict()`, moved | at the end of a good strict load; by `setChatLogHubChannel`, `setChatLogPortChannel`, `clearChatLog` (console `chatlog hub`, `chatlog <port>`, `chatlog off`, `chatlog setup`) | the four walls, unit build speed, the hub channel, one key per port in memory (rising), the banned blocks, the four water keys, then for each ore in its order scale, threshold, octaves, falloff |

- **Each write** reads the file fresh from disk, sets its own keys and
  writes back everything it read. The other half's keys, older keys and
  keys nobody knows stay, as text.
- **Numbers:** `Double.toString` (always with a point: `25` is written
  `25.0`), `Integer.toString`, `Boolean.toString`. Channel ids and names as
  they are; banned blocks joined by `,` without a space.
- **A port's key** is set for every port in memory and never taken out:
  `chatlog <port> off` leaves it in the file (open point 4).
- **The first two lines** are `#EvictMapGenerator persistent settings` and
  the date of the write.
- **The order of the lines below** is Java's, not the plugin's. On Java 17
  it follows a hash table and so depends on the order in which the file was
  read and new keys were set; from Java 18 on the lines are sorted by key.
  Because of Java 17 the sequence at start-up stays what it is: first half
  read and written, file read again, strict keys set in the order above,
  written.
- A file written by the new code is then byte for byte what the old code
  writes from the same file, except the date line.

### Log lines

Every line `EvictSettings` prints. All five stay `Log.` calls with the
prefix typed out.

| Line | Level | Old line | Afterwards in | Printed when |
|---|---|---|---|---|
| `[EvictMapGenerator] Loaded persistent settings: coreAttrition=@; rangeAttrition=@; walls=@; water=@; extinctionTerrain=@; unitBuildSpeed=@; bannedBlocks=@; ores=@` | info | 253 | `loadStrict` | after a good strict load and its write |
| `[EvictMapGenerator] Could not load persistent settings. Keeping defaults.` and the exception | err | 265 | `loadStrict` | at the first bad strict value |
| `[EvictMapGenerator] Created persistent settings file: @` | info | 148 | `loadStrict` | the file is still missing after the first half's write |
| `[EvictMapGenerator] Could not create settings directory: @` | err | 784 | `saveStrict` | the folder cannot be made |
| `[EvictMapGenerator] Could not save persistent settings.` and the exception | err | 867 | `saveStrict` | the write fails |

The summary line keeps its eight values in their order:
`Attrition.coreSummary()`, `Attrition.rangeSummary()`,
`compactWallSettings()`, `compactWaterSettings()`,
`extinctionTerrainChangesPerTick`, `compactUnitBuildSpeedSettings()`,
`compactBannedBlockSettings()`, `compactOreSettings()`. The three `oregen`
status lines that show a status text (`unit build speed: @`, `resources: @`,
`edge weights: @`) stay where they are and ask `Config` for it. The first
half's lines are not touched.

### Match servers

`matches/WorkerFolder` is not touched. At every spawn `provision` calls
`copySettingsFile`. It reads the hub's file from disk, not from memory;
blanks `duel.server.ip`; sets `rules.bannedBlocks` to the blocks banned on
the hub at that moment; drops every key that begins with `discord.`; and
writes the rest to `duel-workers/duel-<port>/config/` under the comment
`Evict synced hub generation settings`. No hub file: nothing is copied.

The match server then runs the same `Config.load()` on its copy. The first
half writes its five `discord.*` keys back empty, the strict half adds an
empty `discord.chatlog.hub.channel`, reads `rules.bannedBlocks`, prints it
in the summary line and writes it back. `rules.unitBuildSpeedMultiplier`
travels with the copy. Both keys stay what they are - loaded, saved,
printed, copied, read by nothing (open point 3). The copy is made from the
hub's file, so the same file on the hub is the whole proof; the case
`match-server` below runs such a copy through both jars.

### Tests and docs

| File, line | Today | Afterwards |
|---|---|---|
| `tests/PlayMenuTest.java` 49 | `new ChatLogReporter(null)` | `new ChatLogReporter()` |
| `tests/MatchHistoryTest.java` 74 | `new Extinction.discord.chatlog.ChatLogReporter(null)` | `new Extinction.discord.chatlog.ChatLogReporter()` |

No assertion changes. Neither test calls a reporter method that reads or
writes a channel - with `null` it would have failed today - so neither
starts writing a settings file. The nine `test-*.ps1` stay nine. No doc
changes: `docs/GAMEPLAY.md` names the keys and `Config`, never
`EvictSettings`.

### Expected differences

`restructure/verify.sh` ends with one failed check. The build passes, the
nine tests pass, the servers boot, `smoke-before.txt` is identical: the
same 88 commands in the same order, the same five map lines.

`inventory-before.txt`: exactly two lines change their count, 2251 lines
stay 2251. Anything else is a finding.

```text
before   2	"EvictMapGenerator persistent settings"
after    1	"EvictMapGenerator persistent settings"
before   3	"config/evict-map-generator.properties"
after    2	"config/evict-map-generator.properties"
```

Both for one reason: `Config` and `EvictSettings` each typed the file's
path and its comment line; in one class they are typed once. (The third
path is `WorkerFolder`'s.) This also corrects the outline. The four setters
nobody calls, the five getters and `readBoolean` hold no text and no
number, so deleting them changes no line; the "Created" branch stays. The
list could be kept identical by typing path and comment twice inside
`Config`; a reader would then take them for two files. Not recommended.

### Proving the file contract

New in this step: `tests/config-file/`, built by the Coder first, rerun by
the Reviewer. It feeds the same properties files to two jars and compares
everything that comes out. `verify.sh` does not run it by itself: its
script is not called `test-*.ps1`, and it needs a second jar. It goes when
`restructure/` goes.

**`tests/config-file/Probe.java`** - one file, no package, reflection only,
so the same file runs against a jar that has `Extinction.map.EvictSettings`
and one that has not. It runs in a folder that holds
`config/evict-map-generator.properties`, or none, and writes nine files:

| # | Does | Writes |
|---|---|---|
| 1 | takes over `arc.util.Log.logger`, colours off | - |
| 2 | start-up: `Config.load()`; then, only if the class `EvictSettings` exists, `new EvictSettings().load()` | `1-start.properties` |
| 3 | reads what is in memory: the 20 fields of the first table by name; `compactWallSettings`, `compactWaterSettings`, `compactUnitBuildSpeedSettings`, `compactOreSettings`; the hub channel and the port channels; `ore(kind)` for the six kinds and the water record, as Java prints a record; the four wall chances. Each from the `EvictSettings` object when there is one, else from `Config` (the chances: from `EvictTerrainGenerator`); a method of that name if there is one, else the field; `setAccessible` where it is not public | `values.txt` |
| 4 | `Config.save()` | `2-save.properties` |
| 5 | `setChatLogPortChannel(0, "")` - it changes nothing and writes every strict key as it is in memory | `3-strict.properties` |
| 6 | `setChatLogHubChannel(" 999 ")`; `setChatLogPortChannel(6570, "888")`; `setChatLogPortChannel(6570, "")`; `clearChatLog()` | `4-hub`, `5-port`, `6-port-off`, `7-off`, each `.properties` |
| 7 | - | `log.txt`: every log line as level and text; of a stack trace only the lines that do not begin with a tab |

A `.properties` output is the settings file as it lies on disk at that
moment, without its second line (the date); the word `missing` if there is
no file.

**`tests/config-file/cases/`** - eleven cases, ten files. "Must show" is
what the old jar gives; it was tried on today's jar.

| Case | Content | Must show |
|---|---|---|
| `missing` | no file | 55 keys written; the summary line with the defaults |
| `defaults` | the 56 lines the old jar writes from nothing (`1-start.properties` of `missing`) | the same 55 keys with the same values come back |
| `all-set` | every key of both tables at its `all-set` value, the four port lines, `my.own.note=keep me`, and one comment line | `walls=full-wall=40%, small-wall=30%, open=20%, passage=10%` and `bannedBlocks=router, sorter` in the summary line; `rules.bannedBlocks=router,sorter`, the note and all four port lines in the file; ports 6568 and 7000 in memory; the chances 0.4, 0.3, 0.2, 0.1 |
| `old-keys` | `attrition.tier1To3Percent=33`, `attrition.tier4Percent=12.5`, `attrition.tier5Percent=4`, `water.patchAttemptsPercentPerHex=250`, `water.largePatchWeight=1`, `water.smallPatchWeight=2`, `water.mediumPatchWeight=1` | attrition 33, 12.5, 4; 2.5 tries per hex; large patches 25%; the seven old keys still in the file beside the new ones |
| `old-and-new` | `water.patchAttemptsPerHex=2`, `water.patchAttemptsPercent=150`, `water.largePatchChancePercent=50`, `water.largePatchWeight=0`, `water.smallPatchWeight=0` | the new keys win: 2 and 50 |
| `bad-ore` | walls `40`, `30`, `20`, `10`; `ore.copper.scale=31`, `ore.lead.scale=abc`, `ore.titanium.scale=33`; `discord.chatlog.hub.channel=111111111111111111`; `discord.chatlog.port.6568.channel=222222222222222222`; `rules.bannedBlocks=router` | one log line, `Could not load persistent settings. Keeping defaults.` with `NumberFormatException: For input string: "abc"`; `1-start` still holds `ore.lead.scale=abc`; `3-strict` holds the walls and `ore.copper.scale=31.0` from the file, `ore.lead.scale=27.44`, `ore.titanium.scale=27.44`, an empty hub channel and empty banned blocks |
| `bad-wall-sum` | walls `40`, `30`, `20`, `5`; `rules.unitBuildSpeedMultiplier=2` | `Wall percentages must add up to exactly 100.`; nothing of the strict half taken, build speed stays 1.4 |
| `bad-comma` | `rules.unitBuildSpeedMultiplier=2`, `ore.copper.threshold=0,8`, `attrition.range.percent=12,5` | range attrition 12.5 - the first half takes the comma; the strict half ends at copper, build speed 2.0 taken |
| `bad-old-key` | walls `40`, `30`, `20`, `10`; `water.patchAttemptsPerHex=2`; `water.patchAttemptsPercentPerHex=abc`; `ore.copper.scale=31` | the load ends at the old key although the new one is there: walls taken, water and ores default |
| `bad-first-half` | `duel.server.port=abc`, `duel.maxWorkers=50`, `attrition.range.percent=150`, `attrition.core.tier4Percent=x`, `extinction.terrainChangesPerTick=0`, `moderation.wordFilter=yes`, `duel.worker.map=` and three spaces, `duel.worker.jar= spaced.jar ` | three ERR lines (`Duel max workers`, `Range attrition`, `Extinction terrain changes per tick`), then the summary line; every bad value replaced by its default in the file; `moderation.wordFilter=false`; the jar name keeps its last space |
| `match-server` | first line `#Evict synced hub generation settings`; `defaults` without its six `discord.` lines; `rules.bannedBlocks=router,sorter` | the six `discord.` keys come back empty; `bannedBlocks=router, sorter` in the summary line |

**`tests/config-file/compare.ps1 -Old <jar> [-New <jar>]`** - `-New` is
`build/libs/EvictMapGenerator.jar` unless given. For each jar and each case
it makes a fresh folder under `build/config-file/<guid>/`, puts the case
file into its `config/` (not for `missing`) and runs the probe there with
`java -cp "<jar>;<the Mindustry jar from the Gradle cache>" Probe.java`,
Java found the way the other test scripts find it. Then it compares the
nine files of each case, old against new, byte for byte. It prints every
file that differs, or `PASS: 11 cases, both jars read and write the
settings file alike`, and ends with 1 on a difference.

How it is run. `HEAD` is the commit before this step as long as the step
is only staged:

```bash
mkdir -p build/config-file/before
git archive HEAD | tar -x -C build/config-file/before
(cd build/config-file/before && ./gradlew jar --console=plain -q)
OLD=build/config-file/before/build/libs/EvictMapGenerator.jar
JAVA_HOME="/c/Program Files/Eclipse Adoptium/jdk-17.0.19.10-hotspot" pwsh -NoProfile -File tests/config-file/compare.ps1 -Old $OLD
pwsh -NoProfile -File tests/config-file/compare.ps1 -Old $OLD
```

Twice on purpose: once on a Java 17, where the order of the lines follows
the order of the writes, once on the newer Java the other checks use.
Before any source file is edited, the Coder runs it with the old jar on
both sides: it must pass, and the "must show" column must be true in its
output. The Reviewer checks that column too - a probe that sees nothing
passes as well.

### What the Reviewer compares

The lines of the old file that did not arrive, and the lines of the new
`Config` that came from nowhere. Access words are left out of the
comparison, because every moved piece gains `static`:

```bash
mkdir -p build/verify
flat() { tr -d '\r' | sed -E 's/^[ \t]+//; s/\b(public|private|static|final) //g' | grep -v '^$' | LC_ALL=C sort; }
git show HEAD:src/Extinction/map/EvictSettings.java | flat > build/verify/4b-old.txt
cat src/Extinction/Config.java src/Extinction/map/EvictTerrainGenerator.java | flat > build/verify/4b-new.txt
LC_ALL=C comm -23 build/verify/4b-old.txt build/verify/4b-new.txt

{ git show HEAD:src/Extinction/Config.java; git show HEAD:src/Extinction/map/EvictSettings.java; } | flat > build/verify/4b-both.txt
flat < src/Extinction/Config.java | LC_ALL=C comm -13 build/verify/4b-both.txt -
```

The first prints only what this plan names as deleted or changed: the frame
of the class (package line, `import java.util.Set;`, class comment, class
line, the constructor's head); the two lines of `SETTINGS_FILE` and the six
that use it; the `store` line; eight of the nine `save();`; the three
replaced comment blocks and the comment of line 791; what is left of the
four setters, the five getters and `readBoolean`; the four `return ... /
100d;` lines.

The second prints only: the new comments of this plan; the heads of
`loadStrict` and `saveStrict`; `loadStrict();`; five `saveStrict();`; a
lone `{`, the head of the `static` block; the six lines with `FILE`;
`properties.store(output, COMMENT);`.

Then by eye: the table "Readers and writers" against `git diff`, and the
risks below. Files in the step: `Config` and six other source files
changed (the plugin, `Console`, `EvictRuntimeState`, the two generators,
`ChatLogReporter`), `EvictSettings` deleted, two tests changed,
`tests/config-file/` new. No other file.

### Where it could go wrong without anyone noticing

1. **A helper swapped in.** The strict half's `readDouble`, `readInt`, its
   four `validate...` and its own write look like doubles of
   `PropertiesFile.getDouble`, `Config.percent` and `PropertiesFile.save`.
   They are not: comma or no comma, default or exception, other log lines.
   All move as they are.
2. **`save()` or `saveStrict()`.** Five calls become `saveStrict()` (old
   lines 147, 251, 321, 334, 345). The one in `load()` and the thirteen
   outside stay `save()`. A mix-up shows only after a bad value or an edit
   by hand.
3. **The order in `load()`:** the first half, `save()`, then
   `loadStrict()`. The strict half must find the file the first half
   wrote, and its summary line prints the first half's values.
4. **`Log` or `PluginLog`.** Five calls (old lines 148, 253, 265, 784,
   867). `PluginLog` would print the prefix twice.
5. **A value read too early.** The plugin builds the generator and the
   reporter before `Config.load()` runs. Today both keep the settings
   object and ask it later. A `Config` value put into a field, a constant
   or a constructor of `EvictTerrainGenerator`, `ResourceGenerator` or
   `ChatLogReporter` would be the default for good.
6. **The four wall chances.** All four defaults are 25, so `openChance()`
   reading `passagePercent` changes no map the server check builds. The
   probe reads them at 40, 30, 20, 10; the Reviewer reads the four lines.
7. **Map generation.** No random call is added, dropped or moved; a chance
   is still `percent / 100d`. The map lines of `smoke-before.txt` cover the
   defaults, and the ore defaults differ by ore, so a mixed-up ore shows
   there.
8. **A match server** builds a `ChatLogReporter` and never starts it; it
   must not touch `Config`'s channels on the way. The plugin still hands
   `Console.register` a `null` there.
9. **The plugin's fields.** `settings` leaves the list. It registered
   nothing - no menu, no event - so no menu number moves.
10. **`Config` as a class.** It now builds the ore table when it is first
    touched. Nothing else may happen then: no file read or written before
    `load()`, or every test that sets a `Config` field starts writing a
    settings file.

### Left as it is, on purpose

- **Two halves in `Config`,** with two writes and three methods that set a
  channel, where rule 4 says one config and no setter. Making them one
  changes the file on disk in the cases of open point 7; that is the
  owner's decision, after the restructure.
- **Names.** The moved fields keep their names (`fullWallPercent` for
  `wall.fullPercent`), where the rest of `Config` mirrors its keys; five
  checkers are still called `...WithoutSaving`; `Extinction.Config.` is
  written out in full inside `Config`. Step 5.
- **A check that can no longer fail:** `setOreSettingsWithoutSaving` refuses
  a missing ore kind; only a deleted setter could pass one.
- **`WorkerFolder` types the file's path itself** instead of asking
  `Config`.
- **`Config` has about 900 lines.** One topic; the old file's one-argument-
  per-line layout moves with it.

## Step 4c - PlayerDataManager

`players/PlayerDataManager.java` (1283 lines) is deleted. Its work goes to
five files of the same folder, three of them new. One commit. No statement
that reaches `config/evict-players.db` changes: the same SQL texts, run in
the same order, on the same one thread. Nothing a player or an admin can
see changes, and both `-before` lists stay as they are. 95 files become 97.

| Topic | Goes to |
|---|---|
| the file, the one writer thread and its queue, the tables `players` and `player_names`, the match-server switch, shutdown | new `players/PlayerDb` |
| sessions and playtime, and what a session writes into a player's row | new `players/Playtime` |
| finding a stored player by name or UUID, the record `PlayerInfo` | new `players/StoredPlayers` - a correction, see below |
| the stored ratings, the top list, setting an ELO, "a rating changed" | `players/Leaderboard` |
| recording a finished match | `players/MatchHistory` |

Line numbers are the old file's (`git show
HEAD:src/Extinction/players/PlayerDataManager.java`); for every other file
they are `HEAD`'s, the commit of step 4b. "Unchanged" means character for
character; a comment block moves with the method under it. No `Log.` call
becomes a `PluginLog.` call. No SQL text, log text or thread name is
reworded. No method is renamed - names are step 5, and the check of
"Proving the data contract" finds methods by their name. Order of work:
that check first, run against the old code alone; then the five files of
`players/`, `PlayerStats`, `History`; the callers outside the folder; the
plugin; the three tests; then `git rm` the old file. Nothing under
`restructure/` or `docs/` is touched.

### One correction of the outline

The outline put the lookup into `PlayerStats`. It cannot be built there:

| Fact | Consequence |
|---|---|
| `BanMenu`, `Mutes` and `Warnings` search stored players, and `PlayerStats` takes `Mutes` and `Warnings` in its constructor | the lookup must exist before `PlayerStats` can |
| `PlayerStats` registers its picker menu in its constructor | its field cannot move up without giving every menu between a new number |
| the top list reads a row the same way the search does, and `MatchHistory` needs `Leaderboard` before `Matches` is built | the row reader must exist near the top of the plugin's list |

So the lookup is an object of its own, built early: `players/StoredPlayers`,
beside `Players` (an online player). `PlayerStats` stays what it is:
`/info`, console `playerinfo` and `elo`. The folder gets eight files
instead of seven, the tree 101 instead of 100.

The other way, if the owner wants the seven files of the tree: the same
class as a nested type at the end of `PlayerStats.java`. Same code, same
plan; the search used by `/ban`, `/mute`, `/warn`, `banplayer` and the VPN
log would then sit in the file named after `/info`. Not recommended.

### Who holds what

| State | Held by | Who gets a reference |
|---|---|---|
| the file every read goes to, the match-server switch, the writer thread and its queue | `PlayerDb` | `Playtime`, `StoredPlayers`, `Leaderboard`, `MatchHistory`, each in its constructor. `enqueue`, `deliver`, `connect`, `connectForWrite` and `readOnly` have no access word: only a file of `players/` can queue a job |
| the open sessions, a match server's closed-off playtime, the lock | `Playtime` | `StoredPlayers` (the running session's time for a `PlayerInfo`); the plugin (join, leave, round start, the status file's playtime); `WorkerReports` (playtime from a match server) |
| the "a rating changed" callback | `Leaderboard` | `MatchHistory` runs it after a Ranked result; the plugin sets it |
| nothing of their own | `StoredPlayers`, `MatchHistory` | - |

The plugin builds them where `playerDataManager` stands, in this order:

```java
    private final EvictRuntimeState runtime = new EvictRuntimeState();

    // What the server remembers about players (config/evict-players.db). PlayerDb owns the file and its one
    // writer thread; the four below it queue their jobs there.
    private final PlayerDb playerDb = new PlayerDb();
    private final Playtime playtime = new Playtime(playerDb);
    private final StoredPlayers storedPlayers = new StoredPlayers(playerDb, playtime);
    private final Leaderboard leaderboard = new Leaderboard(playerDb, storedPlayers);
    private final MatchHistory matchHistory = new MatchHistory(playerDb, leaderboard);
    private final AdminSync adminSync = new AdminSync();
```

| Class | In its constructor | Its field in the plugin |
|---|---|---|
| `PlayerDb` | builds the executor, as `PlayerDataManager` does at the same place; no thread runs before the first job | new, in place |
| `Playtime` | stores `db`; hands `db` its last writes (see "The five files") | new |
| `StoredPlayers`, `MatchHistory` | store two references | new |
| `Leaderboard` | stores two references | **moves up** from its line after `history`. It registers nothing, so no number moves |
| `History` (two menus), `BanMenu` (a menu, a text input), `Mutes` (a menu), `Warnings` (two menus, a text input), `PlayerStats` (a menu) | as today | **stay where they are** |

None of the five registers a menu, an event, a chat filter or a packet
handler. The one shutdown hook is registered in `PlayerDb.start()`, called
from the same line of `bootstrap()` as today.

### Every piece of the old file

A piece keeps its access word unless the table says otherwise.

| Lines | Piece | SQL it holds | Goes to |
|---|---|---|---|
| 1-28, 1281-1283 | `package`, imports, class comment, class line | - | deleted; each file gets the imports it needs |
| 30-32 | `DATABASE_FILE`, `DEFAULT_ELO` | - | `PlayerDb` |
| 34-47 | `readDatabaseFile`, `readOnly`, their comments | - | `PlayerDb` |
| 49-51 | `eloChangeListener`, its comment | - | `Leaderboard`; loses `private` |
| 53-58 | `databaseExecutor` (thread `EvictPlayerDataWriter`) | - | `PlayerDb` |
| 60-62 | the field `history` with its three lambdas | - | deleted: the plugin builds `MatchHistory`. The queue is `PlayerDb.enqueue`, the reader `PlayerDb.connect()`, the writer `PlayerDb.connectForWrite()` |
| 64-72 | `activeSessionsByUuid`, `processPlaytimeByUuid`, its comment | - | `Playtime` |
| 74-82 | `start()` (hook thread `EvictPlayerDataShutdown`) | - | `PlayerDb` |
| 84-139 | `beginRound`, `handlePlayerJoin`, `handlePlayerLeave` | - | `Playtime` |
| 141-301 | both `recordRankedResult`, `recordCasualDuelResult`, `recordFfaMatch`, `recordTeamsMatch` | - | `MatchHistory` |
| 303-308, 321-330 | `searchPlayerInfo(query, callback)`, `findPlayerInfoByUuid` | - | `StoredPlayers` |
| 310-319, 332-354 | `topRankedByElo`, `setElo` | - | `Leaderboard` |
| 356-372 | `shutdown()` | - | `PlayerDb`, without 357-360 |
| 357-360 | the lock block in it: flush, clear | - | `Playtime.endAllSessions()`, new |
| 374-407 | `flushActiveSessions`, `persistSession` | - | `Playtime` |
| 409-429 | `enqueue`, `deliver` | - | `PlayerDb`; both lose `private` |
| 431-522 | `createSchema` | `CREATE TABLE IF NOT EXISTS players`; eight `players` columns for `addColumnIfMissing`; `CREATE TABLE IF NOT EXISTS player_names` | `PlayerDb` |
| 524-540 | `addColumnIfMissing` | `ALTER TABLE ... ADD COLUMN ...` | `PlayerDb` |
| 542-566 | `upsertPlayer` | `INSERT INTO players ... ON CONFLICT(uuid) DO UPDATE SET last_name, last_seen_ms` | `Playtime` |
| 568-592 | `addPlaytime` | `UPDATE players SET last_name, last_seen_ms, total_playtime_ms + ?` | `Playtime` |
| 594-618 | `addPlaytimeOnly` | `UPDATE players SET last_seen_ms, total_playtime_ms + ?` | `Playtime` |
| 620-686 | `applyRankedResult`, `applyCasualResult` | - | `MatchHistory` |
| 688-709 | `currentElo` | `SELECT elo FROM players WHERE uuid = ?` | `Leaderboard`; `private` becomes `static` |
| 711-734 | `writeElo` | `UPDATE players SET elo = ?, peak_elo = MAX(peak_elo, ?)` | `Leaderboard`; loses `private` |
| 736-776 | `insertDuelMatch` | `INSERT INTO duel_matches` with the four ELO columns | `MatchHistory` |
| 778-833 | `applyFfaResult`, `insertFfaMatch` | `INSERT INTO duel_matches ... 'ffa'` | `MatchHistory` |
| 835-904 | `applyTeamsResult`, `insertTeamsMatch` | `INSERT INTO duel_matches ... 'teams'` | `MatchHistory` |
| 906-944 | `safeName`, `updateRankedOutcome`, `updateOutcome` | `UPDATE players SET` wins or losses, and matches played, of the `ranked` or the `normal` set | `MatchHistory` |
| 946-966 | `loadTopRankedByElo` | `SELECT * FROM players WHERE ranked_matches_played > 0 ORDER BY elo DESC, ranked_wins DESC LIMIT ?` | `Leaderboard` |
| 968-1065 | `searchPlayerInfo(query)`, `loadPlayerInfoByUuid`, `searchRows` | four `SELECT * FROM players`: all; by the latest name; by UUID or an older name; by the exact UUID | `StoredPlayers` |
| 1067-1108 | `playerInfo` | - | `StoredPlayers`, without 1081-1090; loses `private` |
| 1081-1090 | the lock block in it: the running session's time | - | `Playtime.liveSessionMillis(uuid)`, new |
| 1110-1131 | `upsertPlayerName` | `INSERT INTO player_names ... ON CONFLICT(uuid, name) DO UPDATE SET last_seen_ms` | `Playtime` |
| 1133-1156 | `playerNames` | `SELECT name FROM player_names WHERE uuid = ? ORDER BY last_seen_ms DESC` | `StoredPlayers` |
| 1158-1169 | `useHubDatabase`, its comment | - | `PlayerDb` |
| 1171-1213 | `sessionPlaytimeSnapshot`, `addExternalPlaytime` | - | `Playtime` |
| 1215-1223 | `setEloChangeListener` | - | `Leaderboard` |
| 1225-1252 | `connect()`, `connect(File)`, `ensureSqliteDriver` | `PRAGMA busy_timeout = 3000`; `jdbc:sqlite:`; `org.sqlite.JDBC` | `PlayerDb`; `connect()` loses `private` |
| 1254-1262 | class `ActiveSession` | - | `Playtime` |
| 1264-1280 | record `PlayerInfo` | - | `StoredPlayers`, nested, `public` as today |

What `MatchHistory` holds today is not moved and its SQL not touched: the
table `duel_matches` with its four added columns and two indexes, `PRAGMA
user_version`, the recount, the no-contest row, the history read.

**The lines of the moved text that change - the whole list.** Everything
else arrives unchanged, `Extinction.players.Leaderboard.Elo` and
`Extinction.players.MatchHistory.splitUuids` written out in full included.

| Lands in | Old lines | Was | Becomes |
|---|---|---|---|
| `PlayerDb` | 357-360 | the lock block | `lastWrites.run();` |
| | 409 | `private void enqueue(Extinction.players.MatchHistory.Job job) {` | `void enqueue(Job job) {` |
| | 422, 1225 | `private <T> void deliver(`, `private Connection connect()` | without `private` |
| | 521 | `history.repairStatsIfNeeded();` | `MatchHistory.repairStatsIfNeeded(this);` |
| | 1162 | `{@link #sessionPlaytimeSnapshot()}` | `{@link Playtime#sessionPlaytimeSnapshot()}` |
| `Playtime` | 115, 392, 1199 | `readOnly` | `db.readOnly()` |
| | 119, 399, 1208, 1212 | `enqueue(` | `db.enqueue(` |
| | 548, 577, 605 | `connect()` | `db.connect()` |
| `StoredPlayers` | 307, 329 | `enqueue(() -> deliver(` | `db.enqueue(() -> db.deliver(` |
| | 975, 994, 1034 | `connect()` | `db.connect()` |
| | 1067 | `private PlayerInfo playerInfo(` | `PlayerInfo playerInfo(` |
| | 1081-1090 | the lock block | `long liveTotalMillis = playtime.liveSessionMillis(uuid);` The comment above it (1073-1080) stays |
| `Leaderboard` | 50 | `private volatile Runnable eloChangeListener` | `volatile Runnable eloChangeListener` |
| | 316, 946, 948 | `List<PlayerInfo>` | `List<StoredPlayers.PlayerInfo>` |
| | 318 | `enqueue(() -> deliver(` | `db.enqueue(() -> db.deliver(` |
| | 339 | `readOnly` | `db.readOnly()` |
| | 340, 349 | `deliver(` | `db.deliver(` |
| | 347, 348, 951 | `enqueue(`, `connect()` | `db.enqueue(`, `db.connect()` |
| | 689 | `{@link Extinction.Elo#STARTING_ELO}` | `{@link Elo#STARTING_ELO}` |
| | 692, 716 | `private int currentElo(`, `private static int writeElo(` | `static int currentElo(`, `static int writeElo(` |
| | 960 | `playerInfo(connection, rows)` | `storedPlayers.playerInfo(connection, rows)` |
| `MatchHistory` | 144 | `{@link Extinction.Elo}` | `{@link Leaderboard.Elo}` |
| | 183, 223, 258, 294 | `enqueue(` | `db.enqueue(` |
| | 197 | `eloChangeListener.run();` | `leaderboard.eloChangeListener.run();` |
| | 627, 669, 789, 847 | `connect()` | `db.connect()` |
| | 631, 632, 637, 638 | `currentElo(`, `writeElo(` | `Leaderboard.currentElo(`, `Leaderboard.writeElo(` |

Not in the list on purpose: line 193, `deliver(outcome, elo);`, and line
353, the second `eloChangeListener.run();`. The first lands beside
`MatchHistory`'s own `deliver`, the same eight lines; the second lands in
`Leaderboard`, where the field is.

### The five files afterwards

A comment that starts with `// lines` stands for those lines of the old
file and is not typed; every other comment is typed as it stands. Moved
pieces keep the old file's order.

**`PlayerDb`** - imports: `arc.Core`, `arc.util.Log`; `java.io.File`;
`java.sql.Connection`, `DriverManager`, `SQLException`, `Statement`;
`java.util.concurrent.ExecutorService`, `Executors`, `TimeUnit`;
`java.util.function.Consumer`.

```java
// The player database config/evict-players.db: the file, its one writer thread, and the tables players and player_names.
package Extinction.players;

// Every read and write is a job on the one thread, run in the order it was queued; each job opens its own
// connection and closes it. Only the files of this folder can queue one.
public final class PlayerDb {

    // One job of the writer thread.
    interface Job { void run() throws Exception; }

    // lines 30-47: DATABASE_FILE, DEFAULT_ELO, readDatabaseFile, readOnly

    // What still has to be written when the server stops: Playtime hands in its open sessions.
    private volatile Runnable lastWrites = () -> {
    };

    // lines 53-58: databaseExecutor

    // lines 74-82: start(), unchanged

    void beforeShutdown(Runnable lastWrites) {
        this.lastWrites = lastWrites;
    }

    // The last writes first, then everything still queued; after five seconds the rest is dropped.
    private void shutdown() {
        lastWrites.run();

        // lines 362-371
    }

    // lines 409-540: enqueue, deliver, createSchema, addColumnIfMissing
    // lines 1158-1169: useHubDatabase

    // True on a match server: the hub is the only writer.
    boolean readOnly() {
        return readOnly;
    }

    // lines 1225-1227: connect()

    // For a write a match server must never make: null there.
    Connection connectForWrite() throws SQLException {
        return readOnly ? null : connect();
    }

    // lines 1229-1252: connect(File), ensureSqliteDriver
}
```

`Job` comes from `MatchHistory` (its line 15), without `public`.
`connectForWrite()` is the third lambda of old line 61 as a method.

**`Playtime`** - imports: `mindustry.gen.Player`; `java.sql.Connection`,
`PreparedStatement`, `SQLException`; `java.util.HashMap`, `Map`.

```java
// Sessions and playtime: who is connected since when, and what a session writes into a player's row.
package Extinction.players;

public final class Playtime {

    private final PlayerDb db;

    // lines 64-72: activeSessionsByUuid, processPlaytimeByUuid

    public Playtime(PlayerDb db) {
        this.db = db;

        // At shutdown the open sessions are written before the queue is closed.
        db.beforeShutdown(this::endAllSessions);
    }

    // lines 84-139: beginRound, handlePlayerJoin, handlePlayerLeave

    // Shutdown: every open session is written and closed.
    private void endAllSessions() {
        // lines 357-360
    }

    // lines 374-407: flushActiveSessions, persistSession
    // lines 542-618: upsertPlayer, addPlaytime, addPlaytimeOnly

    // What a connected player has played since the last write; 0 for anyone else. Asked by the writer thread.
    long liveSessionMillis(String uuid) {
        // lines 1081-1090

        return liveTotalMillis;
    }

    // lines 1110-1131: upsertPlayerName
    // lines 1171-1213: sessionPlaytimeSnapshot, addExternalPlaytime
    // lines 1254-1262: ActiveSession
}
```

**`StoredPlayers`** - imports: `java.sql.Connection`, `PreparedStatement`,
`ResultSet`, `SQLException`; `java.util.ArrayList`, `List`;
`java.util.function.Consumer`.

```java
// A stored player, found by name or UUID: playtime, results and rating as one PlayerInfo.
package Extinction.players;

public final class StoredPlayers {

    private final PlayerDb db;
    private final Playtime playtime;

    public StoredPlayers(PlayerDb db, Playtime playtime) {
        this.db = db;
        this.playtime = playtime;
    }

    // lines 303-308, 321-330: searchPlayerInfo(query, callback), findPlayerInfoByUuid
    // lines 968-1108: searchPlayerInfo(query), loadPlayerInfoByUuid, searchRows, playerInfo
    // lines 1133-1156: playerNames
    // lines 1264-1280: PlayerInfo
}
```

**`Leaderboard`** - new imports: the seven of `StoredPlayers`. The import of
`PlayerDataManager` goes.

| Line of `Leaderboard` | Today | Afterwards |
|---|---|---|
| 1 | `// /top: the ranked ELO ladder, read from the player DB.` | `// The ranked ladder: the rating math, the stored ratings, and /top.` |
| 14, 16-18 | the field `playerData`, the constructor | the fields `db` and `storedPlayers`; `public Leaderboard(PlayerDb db, StoredPlayers storedPlayers)`; between them old lines 49-51 |
| 24 | `playerData.topRankedByElo(limit, rows -> {` | `topRankedByElo(limit, rows -> {` |
| 32 | `PlayerDataManager.PlayerInfo` | `StoredPlayers.PlayerInfo` |
| between `medal` and `Elo` | - | old lines 310-319, 332-354, 688-734, 946-966, 1215-1223 |
| 57 | `...; PlayerDataManager stores the results.` | `...; MatchHistory stores the results.` |

**`MatchHistory`** - no new import.

| Line of `MatchHistory` | Today | Afterwards |
|---|---|---|
| 1 | `// Match history schema, reads and ...` | `// Every finished match: recorded with its counters and ratings, read back for /history, recounted once.` |
| 15-16 | `Job`, `ConnectionSource` | deleted; `Job` stands in `PlayerDb` |
| 17-25 | the fields `queue`, `reader`, `writer`, the constructor | `private final PlayerDb db;`, `private final Leaderboard leaderboard;`, `public MatchHistory(PlayerDb db, Leaderboard leaderboard)` storing both |
| 77 | `public void repairStatsIfNeeded() throws SQLException {` | `public static void repairStatsIfNeeded(PlayerDb db) throws SQLException {` |
| 79 | `Connection connection = writer.open();` | `Connection connection = db.connectForWrite();` |
| 106 | `private void recountStatsFromHistory(` | `private static void recountStatsFromHistory(` |
| between 294 and 296 | - | old lines 141-301, 620-686, 736-944 |
| 296 | the comment over `recordNoContest` | `// No contest writes history only; on a match server connectForWrite() is null and nothing is opened.` |
| 301, 322 | `queue.accept(` | `db.enqueue(` |
| 302 | `writer.open()` | `db.connectForWrite()` |
| 330 | `reader.open()` | `db.connect()` |

Two rewrites in it, and why they change nothing:

- **`reader.open()` becomes `db.connect()`.** The reader was
  `connect(readDatabaseFile)`; `connect()` opens `readOnly ?
  readDatabaseFile : DATABASE_FILE`. `useHubDatabase` is the only place
  that sets either field and it sets both, so the two always name the same
  file.
- **The repair becomes `static`,** beside `MatchHistory.createSchema`, which
  is static already: `PlayerDb` creates the tables before any
  `MatchHistory` object has to exist. It reads no field of the object; its
  one connection still comes from the writer source.

**`PlayerStats`** and **`History`** change in their callers' lines only; see
"Every caller".

### One writer

`PlayerDb` owns the thread and the queue, nothing else does. A job is
handed over with `db.enqueue(job)`; an answer comes back through
`db.deliver(callback, value)` - `Core.app.post`, or a direct call where
there is no `Core.app` (the tests). No connection is kept open: a job
opens its own, some two, one after the other. All of that is old lines
409-429 and 1225-1252, unchanged.

| Sequence | Queued by | The job on the writer thread | Touched by the cut |
|---|---|---|---|
| Start-up, hub | `bootstrap()`: `playerDb.start()` queues `createSchema`. Nothing queues before it | connection 1: `players`, its eight columns, `player_names`, `MatchHistory.createSchema` (`duel_matches`, four columns, two indexes); closed; line `Player data storage ready: @`. Connection 2: `PRAGMA user_version`; below 1: the recount in one transaction, `PRAGMA user_version = 1`, line `One-time stats repair done: ...` | how the repair is called (old line 521) |
| Start-up, match server | nothing is queued. The hook is registered in both roles | - | - |
| Join | main thread: the session is noted under the lock; outside it the job is queued. Match server: no job | `upsertPlayer`: one connection - the player's row, then the name | `db.` |
| Leave | main thread, under the lock: session removed, job queued. Match server: the time goes into `processPlaytimeByUuid` | `addPlaytime`: `upsertPlayer` on its own connection, then the playtime on a second | `db.` |
| Round start | main thread, under the lock: one `addPlaytime` job for each connected player, in the order of the `HashMap`; every session restarts at the same instant | as a leave | `db.` |
| Ranked result | main thread, `WorkerReports.logResult`: the job is queued, **then** `eloChangeListener` runs, on the main thread | one connection: `SELECT elo` of the winner, of the loser; `Elo.apply`; counters of the winner, of the loser; ELO of the winner, of the loser; the row. No transaction. Then the answer is posted to the main thread | `Leaderboard.currentElo`, `Leaderboard.writeElo`, `leaderboard.eloChangeListener` |
| 1v1, FFA, Teams result | main thread: one job | one connection: the counters, then the row | `db.` |
| No contest | main thread: one job | `connectForWrite()`; null: nothing; else the row | `db.` |
| Lookup, top list, history | one job each | the read; the answer posted to the main thread | `db.` |
| Console `elo` | a search job; its answer, on the main thread, queues the write job, then the listener | `UPDATE ... elo`; the answer posted | `PlayerStats` asks `storedPlayers`, then `leaderboard` |
| Playtime from a match server | main thread: one job for each player with new time | `addPlaytime`; without a name `addPlaytimeOnly` | `db.` |
| Shutdown | the hook thread: under the lock one `addPlaytime` job for each open session, the sessions cleared; **then** the queue is closed | everything queued runs in its order, the session jobs last; after 5 seconds the rest is dropped | `lastWrites.run()` where the lock block stood |

Jobs are queued from the same lines in the same order, onto the same
executor: `enqueue` is not rewritten, and every call to it keeps its place
in its method.

### The lock

| | |
|---|---|
| The lock | the `Playtime` object. The text stays `synchronized (this)`; `this` was the `PlayerDataManager` |
| Guards | `activeSessionsByUuid` - the map and every session's `startedAtMillis` - and `processPlaytimeByUuid` |
| Takes it | `beginRound`, `handlePlayerJoin`, `handlePlayerLeave`, `sessionPlaytimeSnapshot` (main thread); `endAllSessions` (hook thread); `liveSessionMillis` (writer thread) |
| Runs under it, called by those | `flushActiveSessions`, `persistSession` - which queues its job while the lock is held |
| Outside `Playtime` | nothing takes it. The two blocks that stood in `shutdown` and `playerInfo` are the two new methods |

The old file has `synchronized` six times; `Playtime` has it six times and
no other file of `players/` has it.

### A match server never writes

A match server opens the hub's file with ordinary connections and only
ever runs `SELECT` on them. What keeps it from writing is these tests, not
the connection:

| | Today | Afterwards |
|---|---|---|
| The switch | `bootstrap()`: `if (duelWorker) playerDataManager.useHubDatabase(new File("../../config/evict-players.db"))`, before `start()`. It sets `readOnly` and the file every read goes to | the same lines, on `playerDb` |
| No tables, no repair | `start()`: `if (!readOnly)` | `PlayerDb.start()`, unchanged |
| No row at a join | `handlePlayerJoin`: `if (readOnly) return;` | `Playtime`, `db.readOnly()` |
| No playtime written | `persistSession`: `if (readOnly)` - the time stays in memory for the status file | `Playtime`, `db.readOnly()` |
| No playtime credited | `addExternalPlaytime` starts with the test | `Playtime`, `db.readOnly()` |
| No ELO set | `setElo` starts with the test and answers `false` | `Leaderboard`, `db.readOnly()` |
| No no-contest row | the writer lambda `() -> readOnly ? null : connect()`; `recordNoContest` returns on null | `PlayerDb.connectForWrite()`; the same test in `recordNoContest` |
| Ranked, 1v1, FFA, Teams results | **no test of their own.** Only `WorkerReports.logResult` calls them, and a match server's pool never has a slot: its copy of the settings has an empty `duel.server.ip` | the same. Not given a test in this step |

### Every caller

Nine classes take a `PlayerDataManager` in their constructor. The plugin's
line numbers are the file as step 4b staged it; if they have shifted, the
quoted text decides.

| Class | Gets instead | Uses it for |
|---|---|---|
| `matches/Matches` | `Playtime playtime, MatchHistory matchHistory` | hands both to `WorkerReports` |
| `matches/WorkerReports` | `Playtime playtime, MatchHistory matchHistory` | playtime from a match server; the five kinds of result |
| `players/History` | `MatchHistory matchHistory` | `findDuelHistory` |
| `players/Leaderboard` | `PlayerDb db, StoredPlayers storedPlayers` | its own jobs; reading a row |
| `players/PlayerStats` | `StoredPlayers storedPlayers, Leaderboard leaderboard`, then `mutes, warnings` as today | the searches; console `elo` |
| `bans/BanMenu` | `StoredPlayers storedPlayers` | `/ban <name>` |
| `discord/DiscordStatus` | `Leaderboard leaderboard` | the ladder |
| `moderation/Mutes` | `StoredPlayers data` - the field keeps its name | `/mute <name>` |
| `moderation/Warnings` | `StoredPlayers data` - the field keeps its name | `/warn <name>` |

Everywhere outside `players/` the line `import
Extinction.players.PlayerDataManager;` becomes the import of what the file
now names, in its place; inside `players/` it goes. Every
`PlayerDataManager.PlayerInfo` becomes `StoredPlayers.PlayerInfo`.

| File, line | Today | Afterwards |
|---|---|---|
| `EvictMapPlugin` 29 | the import | `MatchHistory`, `PlayerDb`, `Playtime`, `StoredPlayers`, four lines in its place |
| 86-87 | the field `playerDataManager` | the five fields of "Who holds what" |
| 136 | `new Matches(playerDataManager, this::seedBan, chatLogReporter)` | `new Matches(playtime, matchHistory, this::seedBan, chatLogReporter)` |
| 143 | `new History(playerDataManager)` | `new History(matchHistory)` |
| 144 | the field `leaderboard` | deleted here; it stands at the top |
| 151 | `new BanMenu(playerDataManager, ...` | `new BanMenu(storedPlayers, ...` |
| 160 | `new DiscordStatus(playerDataManager, ...` | `new DiscordStatus(leaderboard, ...` |
| 165, 166 | `new Mutes(!duelWorker, playerDataManager, ...`, `new Warnings(...` | `storedPlayers` in its place |
| 167 | `new PlayerStats(playerDataManager, mutes, warnings)` | `new PlayerStats(storedPlayers, leaderboard, mutes, warnings)` |
| 179 | `playerDataManager::findPlayerInfoByUuid` | `storedPlayers::findPlayerInfoByUuid` |
| 476, 497 | `playerDataManager.handlePlayerJoin(`, `.handlePlayerLeave(` | `playtime.` The stage texts `"playerData join"` and `"playerData leave"` are log text and stay |
| 618, 623 | `playerDataManager.useHubDatabase(`, `playerDataManager.start();` | `playerDb.` |
| 640 | `playerDataManager::sessionPlaytimeSnapshot` | `playtime::sessionPlaytimeSnapshot` |
| 649 | `playerDataManager.setEloChangeListener(` | `leaderboard.setEloChangeListener(` |
| 767 | the argument `playerDataManager` of `Console.register` | `storedPlayers`, same place |
| 786 | `playerDataManager.beginRound();` | `playtime.beginRound();` |
| `commands/Console` 22, 41 | the import; the parameter `PlayerDataManager playerDataManager` | `StoredPlayers storedPlayers`; the other seventeen keep their order |
| 426 | `playerDataManager.searchPlayerInfo(` | `storedPlayers.searchPlayerInfo(` |
| 435, 442 | the type | `StoredPlayers.PlayerInfo` |
| `matches/Matches` 7, 59, 64 | the import; the parameter; the argument | two imports; `Playtime playtime,` and `MatchHistory matchHistory,`; `playtime,` and `matchHistory,` |
| `matches/WorkerReports` 6, 32, 61, 67 | the import; the field; the parameter; the assignment | two of each |
| 245 | `playerDataManager.addExternalPlaytime(` | `playtime.addExternalPlaytime(` |
| 336 | `playerDataManager.history.recordNoContest(` | `matchHistory.recordNoContest(` |
| 343, 360, 375, 385 | `playerDataManager.recordRankedResult(`, `.recordCasualDuelResult(`, `.recordFfaMatch(`, `.recordTeamsMatch(` | `matchHistory.` |
| `players/History` 5, 49, 59-60 | the import; the field `playerData`; the constructor | no import; `private final MatchHistory matchHistory;`; `History(MatchHistory matchHistory)` |
| 130 | `playerData.history.findDuelHistory(` | `matchHistory.findDuelHistory(` |
| `players/PlayerStats` 8, 36, 44-45 | the import; the field `playerData`; the constructor | no import; the fields `storedPlayers` and `leaderboard`; the constructor of the table above |
| 68, 262, 302; 168 | `playerData.searchPlayerInfo(`; `playerData.findPlayerInfoByUuid(` | `storedPlayers.` |
| 319 | `playerData.setElo(` | `leaderboard.setElo(` |
| 103, 179, 202, 274, 310, 316, 330, 337 | the type | `StoredPlayers.PlayerInfo` |
| `bans/BanMenu` 4, 41, 63, 67 | the import; the field `playerDataManager`; the parameter; the assignment | `StoredPlayers storedPlayers` |
| 132; 180 | `playerDataManager.searchPlayerInfo(`; the type | `storedPlayers.`; `StoredPlayers.PlayerInfo` |
| `discord/DiscordStatus` 9, 52, 67-68 | the import; the field; the parameter and the assignment | imports of `Leaderboard` and `StoredPlayers`; `Leaderboard leaderboard` |
| 265; 269 | `playerDataManager.topRankedByElo(`; the type | `leaderboard.`; `StoredPlayers.PlayerInfo` |
| `moderation/Mutes` 7, 39, 49, 53 | the import; the type of `data`, three times | `StoredPlayers`. Line 233 is not touched |
| `moderation/Warnings` 8, 49, 63, 67, 184 | the import; the type of `data`, three times; the type in the `Consumer` | `StoredPlayers`, `StoredPlayers.PlayerInfo`. Line 200 is not touched |
| `vpn/VpnScan` 7, 56, 82, 505 | the import; the type, three times | `StoredPlayers`, `StoredPlayers.PlayerInfo` |

### Tests

Set-up lines only. No `require` line changes.

| File, line | Today | Afterwards |
|---|---|---|
| `tests/MatchHistoryTest.java` 9 | the import | deleted |
| 25-26 | `PlayerDataManager data = new PlayerDataManager();`, `data.start();` | `PlayerDb db = new PlayerDb();`, `Playtime playtime = new Playtime(db);`, `Leaderboard leaderboard = new Leaderboard(db, new StoredPlayers(db, playtime));`, `MatchHistory data = new MatchHistory(db, leaderboard);`, `db.start();` |
| 27 | `data.handlePlayerJoin(` | `playtime.handlePlayerJoin(` |
| 59 | `data.history.repairStatsIfNeeded();` | `MatchHistory.repairStatsIfNeeded(db);` |
| 62-64 | `PlayerDataManager worker = new PlayerDataManager();`, `worker.useHubDatabase(...)`, `worker.history.recordNoContest(...)` | `PlayerDb workerDb = new PlayerDb();`, `workerDb.useHubDatabase(...)`, `MatchHistory worker = new MatchHistory(workerDb, null);`, `worker.recordNoContest(...)`, same arguments |
| 69, 98 | the parameter `PlayerDataManager data` | `MatchHistory data` |
| 84 | `new WorkerReports(data, r -> {}, chat, null, port -> slot)` | `new WorkerReports(null, data, r -> {}, chat, null, port -> slot)` |
| 100 | `data.history.findDuelHistory(` | `data.findDuelHistory(` |
| `tests/PlayerModerationInfoTest.java` 4 | the import | imports of `Leaderboard`, `PlayerDb`, `Playtime`, `StoredPlayers` |
| 49-50 | `PlayerDataManager data = new PlayerDataManager();`, `data.start();` | `PlayerDb db = new PlayerDb();`, `Playtime playtime = new Playtime(db);`, `StoredPlayers data = new StoredPlayers(db, playtime);`, `db.start();` |
| 52-53 | `data.handlePlayerJoin(player);`, `data.handlePlayerLeave(player);` | `playtime.` |
| 67 | `new PlayerStats(data, mutes, warnings)` | `new PlayerStats(data, new Leaderboard(db, data), mutes, warnings)` |
| 55, 111, 130, 131, 136, 144 | the type | `StoredPlayers.PlayerInfo` |
| `tests/PlayMenuTest.java` 49 | `new Matches(null, ignored -> {}, new ChatLogReporter())` | `new Matches(null, null, ignored -> {}, new ChatLogReporter())` |

In `MatchHistoryTest` the name `data` now holds the `MatchHistory`, so its
lines 31-35, 42-49, 61 and 65 stand as they are. `BanFreezeTest`,
`MutesTest` and `WarningsTest` pass `null` where the stored players go and
are not touched. The nine `test-*.ps1` stay nine. No doc changes.

### Expected differences

None, in both lists. `restructure/verify.sh` ends with VERIFIED and
`./check.sh` with GREEN.

- `inventory-before.txt`: every SQL text, log text, thread name and number
  of the old file arrives once. The new lines hold no text and no number.
  Nothing is merged: `MatchHistory` keeps its own `deliver`,
  `addColumnIfMissing` and `DEFAULT_ELO`, so those texts stay twice.
- `smoke-before.txt`: no command is touched; the same 88 in the same order,
  the same five map lines.
- **Not in any list:** the one ERR line that carries an exception, `Player
  data write failed.`, prints a stack trace. Its first line is the same;
  the `at ...` lines below name the new classes, as after every move.

### Proving the data contract

New in this step: `tests/data-file/`, built by the Coder first, rerun by
the Reviewer. It drives two jars through the same script on the same
prepared database and compares what is in the file afterwards, what was
answered and what was logged. It builds on `tests/MatchHistoryTest.java`
(results through `WorkerReports.logResult`, no `Core.app`, so answers come
back at once) and `tests/PlayerModerationInfoTest.java` (join, leave,
lookup). `verify.sh` does not run it: its script is not called
`test-*.ps1`, and it needs a second jar. It goes when `restructure/` goes.

**`tests/data-file/Drive.java`** - one file, no package. It names only what
both jars have in the same shape (`MatchSlot`, `MatchResult`, `MatchMode`,
`WorkerFolder`, `ChatLogReporter`, the game's `Player`, `arc.util.Log`).
What this step reshapes it reaches by reflection:

| It needs | How |
|---|---|
| the data objects | the class `Extinction.players.PlayerDataManager` exists: one object and its field `history`. Else the five, built as the plugin builds them |
| a call | the one public method of that name and argument count among the data objects. This is why no method is renamed |
| `WorkerReports`, `PlayerStats`, on the old jar `Leaderboard` | its public constructor, each parameter filled by type: a data object, a `Consumer` that does nothing, an `IntFunction` that gives the slot, a new `ChatLogReporter`, else null |
| the log | `arc.util.Log.logger`, colours off: level and text; of a stack trace only the lines without a tab |

`Core.app` stays null. A step is a driven call, then a lookup the probe
waits for - the queue is first in, first out, so the call's jobs are done;
a step of several calls waits after each. Then the three tables are read
through a connection of the probe's own. Between two steps it sleeps 40
ms, and no step but the last lets two calls write a moment into a row: two
rows a search sorts by time must never come from the same step. Where the
tool needs a detail this plan does not give, the Coder decides it and says
so in his report.

| Step | Call |
|---|---|
| `start` | the case's SQL, statement by statement, through plain JDBC; then the objects; `start()` |
| `join-alice`, `-bob`, `-carol`, `-dave` | `handlePlayerJoin`; uuid `uuid-alice`, name `Alice`, and so on |
| `round` | 300 ms later `beginRound()` |
| `leave-carol`, `join-zed`, `leave-zed` | 300 ms later carol leaves; she joins again named `Zed`; 300 ms later she leaves |
| `casual`, `ranked` | a result file `1v1`, then `ranked`, alice beats bob; `WorkerReports.logResult` |
| `ranked-direct` | `recordRankedResult(bob, "Bob", alice, "Alice", answer)` - bob wins; the answer is written down |
| `teams`, `ffa` | result files: alice and carol beat bob and dave; dave wins against the other three |
| `void-ranked`, `void-teams`, `training` | no-contest files for `ranked` and `teams`, bob banned; a decided `training` file |
| `credit-alice`, `-carol`, `-ghost`, `-erin`, `-erika` | `WorkerReports.creditFinalPlaytime` on a `status.properties` that gains one entry each time: alice 60000 (in the roster), carol 5000 (no name anywhere), ghost 5000 (no name, no row), erin 7000 and erika 8000 (names in `players=`) |
| `elo-up`, `elo-down`, `elo-ghost` | `setElo(bob, 1500)`, `setElo(bob, 900)`, `setElo(ghost, 1200)`, each with its answer |
| `answers` | `searchPlayerInfo` for the empty text, `ali`, `ALICE`, `carol`, `%`, `uuid-da`; `findPlayerInfoByUuid` for alice and ghost; `topRankedByElo(10)`; `findDuelHistory(bob)`; `sessionPlaytimeSnapshot()` |
| `console` | `PlayerStats.log("Erin")`, `log("Eri")`, `log("nobody")`; `PlayerStats.setElo({"Alice", "1234"})`, `setElo({"Eri", "5"})`; `Leaderboard.show(viewer, 10)` |
| `match-server` | a second set of objects, `useHubDatabase` on the same file, `start()`: `Wanda` joins, 300 ms, leaves; `Wilma` joins; `recordNoContest(RANKED, ...)`; `setElo(alice, 5)`; `addExternalPlaytime(alice, "Alice", 1000)`; `searchPlayerInfo("ali")`; `findDuelHistory(bob)`; `sessionPlaytimeSnapshot()` |
| `burst` | ten joins, `uuid-burst-0` to `-9`, without waiting; then `main` returns with alice, bob, dave and the ten still connected |

It writes three files, and a fourth in a second run after the first has
ended (`Drive.java --dump`), when the shutdown hook has done its work:

| File | Holds |
|---|---|
| `steps.txt` | after `start`: `PRAGMA user_version` and every line of `sqlite_master`. After every step: each row of `players` (by uuid), `player_names` (by uuid, name) and `duel_matches` (by id), as `column=value`; or `unchanged` when nothing differs from the step before |
| `answers.txt` | every answer a call gave, under its step's name: records as `field=value`, the ratings of `ranked-direct`, `true` or `false` of each `setElo`, each snapshot as its uuids with `ok`, the viewer's message |
| `log.txt` | every log line |
| `final.txt` | schema and rows once more, read after the process has ended |

Times cannot be equal in two runs, so they are written as what they must
be:

- **A moment** (`first_seen_ms`, `last_seen_ms`, `played_at_ms` and the
  same fields of a record): the probe reads the clock before and after
  each driven call. A value inside a step's two readings is written as that
  step's name; one after the last step as `shutdown`; one from the prepared
  file as the number it is; anything else as `?` and the number.
- **A playtime**: the probe knows the prepared value, every credit, and for
  every stretch between a join or the round start and the next write the
  clock just before and just after both calls. A value inside the span
  these allow is written `ok`; anything else as the number. As long as a
  player has had no session in the run, the number itself is written: it
  is exact.

**`tests/data-file/cases/`** - four cases, three files of SQL. "Must show"
was read from the code, not run: where the old jar shows something else,
the old jar is right and the Coder reports the line.

| Case | Prepared file | Must show |
|---|---|---|
| `missing` | none | `log.txt` starts with `Player data storage ready: config\evict-players.db` and `One-time stats repair done: ...` and nowhere holds `Player data write failed`. `ranked-direct` answers 984 to 1001 for bob, 1016 to 999 for alice. After `training`: seven match rows - `1v1`, `ranked`, `ranked`, `teams`, `ffa`, two `no-contest` -; alice normal 2 wins, 1 loss, 3 played and ranked 1, 1, 2; bob normal 0, 3, 3 and ranked 1, 1, 2; carol and dave normal 1, 1, 2. carol's row is named `Zed` with the names `Carol` and `Zed`, also after her credit. No row for ghost; erin 7000, erika 8000. bob ends at ELO 900, peak 1500. `Set Alice's ELO to 1234 (was 999).` `match-server` is `unchanged`, its `setElo` answers `false`, its snapshot holds Wanda and Wilma. `final.txt`: 16 players, every playtime `ok` or exact, alice, bob, dave and the ten last seen at `shutdown` |
| `legacy` | `legacy.sql`: `players` with `uuid`, `last_name`, `first_seen_ms`, `last_seen_ms`, `total_playtime_ms` and the four old columns `ffa_playtime_ms`, `ffa_played`, `ffa_won`, `ranked_playtime_ms` (alice: 3600000 ms played, old columns 5, 6, 7, 8; bob); `duel_matches` with the ten columns `MatchHistoryTest` creates and three rows, alice beats bob twice, bob beats alice once; no `player_names`; `user_version` 0 | after `start`: `players` ends with the eight added columns in the order of `createSchema`, `duel_matches` with `outcome`, `mode`, `participant_uuids`, `participant_names`; `player_names` is there; the old columns still hold 5, 6, 7, 8. The three rows read as `1v1`: alice normal 2, 1, 3; bob 1, 2, 3; ELO 1000 for both. The repair line. alice's playtime reads 3600000 after `start` and `ok` at the end |
| `repair` | `repair.sql`: today's tables, as `sqlite_master` of `missing` shows them; `user_version` 0; alice, bob, carol, dave, erin with every counter 9, ELO 1777, peak 1888; rows in this order: ranked alice beats bob, ranked bob beats alice, ranked alice beats bob, `1v1` carol beats dave, `teams` alice and carol beat bob and dave, `ffa` dave wins among the four, a `no-contest` ranked row, a row with the mode `mystery` | after `start`: ranked alice 2, 1, 3 with ELO 1015, peak 1016; bob 1, 2, 3 with ELO 985, peak 1001. Normal: alice 1, 1, 2; bob 0, 2, 2; carol 2, 1, 3; dave 1, 2, 3. erin all 0, ELO and peak 1000. The three ranked rows hold 1000 to 1016 and 1000 to 984, 984 to 1001 and 1016 to 999, 999 to 1015 and 1001 to 985. The `no-contest` and the `mystery` row as prepared. `user_version` 1; the repair line |
| `current` | `current.sql`: `repair.sql` with `user_version` 1 | no repair line. After `start` every counter is still 9, every ELO 1777. `ranked` then answers from there: alice 1793, bob 1761 |

The prepared rows carry the script's uuids (`uuid-alice` and so on), the
names `Alice`, `Bob`, `Carol`, `Dave`, `Erin`, and moments below 10000,
each another number.

**`tests/data-file/compare.ps1`** - the frame of
`tests/config-file/compare.ps1` with its three parameters. `-OldCommit` is
the commit of step 4b, the hash `git rev-parse HEAD` gives before the
first edit; the old jar is built from it once and kept in
`build/data-file/before-<hash>/`. For each case and each jar: a fresh
folder under `build/data-file/<guid>/`, the probe run there with `java -cp
"<jar>;<the Mindustry jar from the Gradle cache>" Drive.java <case>`, then
`Drive.java --dump`. It compares the four files, old against new, byte for
byte, prints every file that differs with its first differing line, or
`PASS: 4 cases, both jars keep the player database alike`, and ends with 1
on a difference.

```bash
pwsh -NoProfile -File tests/data-file/compare.ps1
```

Before any source file is edited, the Coder runs it three times with the
old jar on both sides (`-Old <jar> -New <jar>`): it must pass each time,
which shows that the files do not depend on the clock, and the "must show"
column must be true in its output. The Reviewer checks that column in the
new jar's output too - a probe that sees nothing passes as well.

**What the probe cannot see** is the plugin's own wiring. Two things show
it, on the folders the last `restructure/verify.sh` left:

```bash
S=$(dirname "$(ls -td build/smoke/*/hub | head -1)")
ls "$S/hub/config/evict-players.db" && grep -c "Player data storage ready\|One-time stats repair done" "$S/hub/smoke.log"
ls "$S/match-server/config/evict-players.db" build/smoke/config/evict-players.db 2>&1; grep -c "Player data\|stats repair" "$S/match-server/smoke.log"
```

The hub: the file is there and the count is 2. The match server: `ls`
finds neither file and the count is 0 - it made no database of its own
and queued no table job. Today's jar gives exactly this; it was tried.

### What the Reviewer compares

The lines that did not arrive, and the lines that came from nowhere.
Access words are left out, because pieces lose `private` or gain `static`:

```bash
mkdir -p build/verify
flat() { tr -d '\r' | sed -E 's/^[ \t]+//; s/\b(public|private|static|final) //g' | grep -vE '^$|^import |^package ' | LC_ALL=C sort; }
for f in PlayerDataManager MatchHistory Leaderboard; do git show HEAD:src/Extinction/players/$f.java; done | flat > build/verify/4c-old.txt
cat src/Extinction/players/{PlayerDb,Playtime,StoredPlayers,Leaderboard,MatchHistory}.java | flat > build/verify/4c-new.txt
LC_ALL=C comm -23 build/verify/4c-old.txt build/verify/4c-new.txt
LC_ALL=C comm -13 build/verify/4c-old.txt build/verify/4c-new.txt
```

The first prints only what this plan names as deleted or changed: the
class comment and class line of the old file; the three lines of the field
`history`; the old form of every line in "The lines of the moved text that
change" (lines that only lost `private` or gained `static` do not show);
of `MatchHistory` its first line, lines 15-25 and the old forms of 77, 79,
296, 301, 302, 322, 330; of `Leaderboard` its first line, its field, its
constructor and the old forms of 24, 32, 57.

The second prints only: the first lines and class comments of this plan;
the fields `db`, `playtime`, `storedPlayers`, `leaderboard` and the four
constructors; in `PlayerDb` `Job`, `lastWrites`, `beforeShutdown`,
`readOnly()`, `connectForWrite()` and the comment over `shutdown`; in
`Playtime` the heads and comments of `endAllSessions` and
`liveSessionMillis` and `return liveTotalMillis;`; the new form of every
changed line.

Then the searches:

| Search | Finds |
|---|---|
| `grep -rn "PlayerDataManager\|playerDataManager" src tests` | nothing |
| `grep -rn "synchronized" src/Extinction/players` | six lines, all in `Playtime` |
| `grep -rn "addShutdownHook\|Executors\.\|DriverManager" src/Extinction/players` | lines of `PlayerDb` only |
| `grep -rn "readOnly" src/Extinction` | `PlayerDb`; `Playtime` three times; `Leaderboard` once |
| `grep -rn "connectForWrite" src` | `PlayerDb`; in `MatchHistory` two calls and the comment over `recordNoContest` |

Then by eye: `git diff` of the plugin against "Every caller", and the
risks below. Files in the step: three new and one deleted in `players/`;
thirteen source files changed (`MatchHistory`, `Leaderboard`,
`PlayerStats`, `History`, the plugin, `Console`, `Matches`,
`WorkerReports`, `BanMenu`, `DiscordStatus`, `Mutes`, `Warnings`,
`VpnScan`); three tests changed; `tests/data-file/` new. No other file.

### Where it could go wrong without anyone noticing

1. **Shutdown: one hook, the sessions first.** `lastWrites.run()` is the
   first statement of `PlayerDb.shutdown()`, on the hook's thread. A second
   hook, or the flush behind `databaseExecutor.shutdown()`, and the session
   jobs are refused: every connected player loses the playtime since the
   last round start at every restart, with one stack trace from a JVM that
   is already going down. `final.txt` shows it: last seen at `shutdown`.
2. **The lock.** A `synchronized (this)` typed into `StoredPlayers` or
   `PlayerDb` compiles and locks another object. `liveSessionMillis` reads
   the clock before it takes the lock, as line 1081 does.
3. **A lost test for the match server.** Five places ask `readOnly`. Without
   the one in `handlePlayerJoin` or `persistSession` a match server writes
   into the hub's live file from a second process, and the hub credits the
   same time again from the status file. The `match-server` step must say
   `unchanged`.
4. **`connect()` or `connectForWrite()`.** Only `recordNoContest` and the
   repair use the second. On the hub both are the same, so a mix-up shows
   nowhere but in `MatchHistoryTest`'s last check and the `match-server`
   step.
5. **The listener after the queueing.** `leaderboard.eloChangeListener.run()`
   stays the last statement of `recordRankedResult`, behind `db.enqueue`:
   the ladder's next read must be queued behind the write.
6. **A Ranked result on one connection.** Both `SELECT elo` before the first
   `UPDATE`, all seven statements on the connection `applyRankedResult`
   opens. No transaction is added.
7. **`createSchema`.** The repair stays its last statement, after the first
   connection is closed and after the line `Player data storage ready`.
8. **`Log` or `PluginLog`.** Two calls move (old lines 414 and 516) and stay
   `Log.` with the prefix typed out.
9. **The stage texts** `"playerData join"` and `"playerData leave"` in the
   plugin are parts of a log line. They are not renamed with the object.
10. **The plugin's fields.** Only `leaderboard` changes its place. `History`,
    `BanMenu`, `Mutes`, `Warnings`, `PlayerStats` keep theirs, and with them
    every menu its number.
11. **`HashMap`.** The sessions stay in one: its order is the order of the
    flush jobs at a round start and at shutdown.
12. **A match server reads the hub's file,** two folders up. `useHubDatabase`
    stays before `start()` in `bootstrap()`; the other way round the match
    server creates a database of its own.

### Left as it is, on purpose

- **The four result methods have no match-server test** (last row of "A
  match server never writes"). Safe through the wiring, as today. One line
  each would close it; that is a change of its own.
- **Doubles in `MatchHistory`:** its own `deliver`, `addColumnIfMissing` and
  `DEFAULT_ELO`, each the same as `PlayerDb`'s. Joining them is step 5.
- **Names.** Methods keep theirs (`searchPlayerInfo` and
  `findPlayerInfoByUuid` on `StoredPlayers`, `findDuelHistory`); `Mutes`
  and `Warnings` still call their field `data`; names are still written
  out in full inside `players/`. Step 5.
- **Comment blocks** move as they are, longer than rule 6 wants. Step 5.
- **`MatchHistory` has about 830 lines.** One topic: a finished match,
  written, read and recounted.
- **`docs/GAMEPLAY.md`** says nothing that becomes wrong; its sentence on
  `MatchHistory` is collected for step 6.

## Target tree

Written by the Chef in step 1, brought up to date for step 1b and for the
plan of step 4c. After step 1b: 115 files, 70 of them loose at the top. At
the end: 101 files in 14 folders, two files at the top.

### 1. The tree at the end

```text
src/Extinction/
  ExtinctionPlugin      start-up order and the list of events, each with the call it makes (today EvictMapPlugin, open point 1)
  Config                every setting; reads and writes the properties file

  commands/             every command, one entry each
    Player              player commands
    Admin               admin commands
    Console             console commands
    Help                the /help menu
    Commands            how a command is declared, checked and run

  bans/                 bans, from the admin's click to the banned player's screen
    Bans                the hub's ban system: widen, kick, announce, share with the match servers
    BanCascade          what one ban covers: the account and its own addresses
    BanList             the ban list file the match servers read
    BanMenu             /ban and the ban button: picker and reason prompt
    BanFreeze           holds the target still and silent while the reason is typed
    BanScreen           what a banned player reads, with the appeal link
    Evasion             a banned account or address that tries to join again
    RemoteBan           bans and unbans asked for from Discord
    WorkerBans          bans on a match server: follows the hub's list, forwards its own

  moderation/           mutes, warnings and the word filter
    Mutes               muting an account: command, picker, chat gate, name mark
    MuteFiles           the mute files hub and match servers share
    Warnings            warnings a player must read and acknowledge
    WarningList         the warning files hub and match servers share
    WordFilter          bans for a banned word in chat or in a name
    BannedWords         the word list, edited by hand

  vpn/                  the VPN scan, and the lock on accounts that first join through a VPN
    VpnScan             looks an address up and remembers the verdict for a day
    VpnVerdict          what the sources said about one address
    VpnSources          what the two lookup sources share
    VpnApi              the source vpnapi.io
    IpApi               the source ip-api.com
    LockGate            the decision at the door: onboard, hold or lock
    PlayerLock          who is locked, and what a locked account can do
    LockList            the lock list file the match servers read
    FreeMenu            /free: picker and confirmation

  matches/              /play: a match on a server of its own
    Matches             the hub's pool of match servers
    MatchSlot           one server of the pool: port, process, mode, roster
    MatchFolder         a match server's folder: files copied in, admins, launch (today WorkerFolder)
    MatchReports        what a match server reports back: status, chat, result (today WorkerReports)
    MatchMode           the game modes and what differs between them
    MatchHandshake      the file the hub hands a match server (duel.properties)
    MatchResult         the file a match server hands back (result.properties)
    menus/              the /play and /spectate menus
      PlayMenu          /play: the mode menu
      Challenges        1v1 and Ranked: challenge one opponent
      MatchDrafts       Teams, Random Teams and FFA: build rosters, invite everyone
      MatchDraft        one draft being built
      SpectateMenu      /spectate: pick a match to watch
    worker/             what runs on the match server
      Referee           roster, joins and leaves, victory, surrender, no contest, result
      StartGate         freeze, countdown, GO
      DisconnectPause   the pause when a player drops, and their time to rejoin
      Sandbox           the Sandbox room and its guests
      TrainingRestart   /restart in Training
      MatchChat         chat in a match: Ranked routing and /t
      WorkerStatus      the status file a match server publishes
      WorkerExit        back to the hub; the server closes when empty

  discord/              everything that goes to or comes from Discord
    DiscordStatus       the live status message
    BanLog              the staff ban log
    DiscordCommands     /ban, /unban, /free, /mute and /unmute typed in Discord
    DiscordGateway      the bot's connection, so commands can arrive
    DiscordApi          registering and answering the commands
    DiscordWebhook      sending and editing a webhook message
    DiscordFormat       player names and text made safe for Discord
    DiscordJson         the JSON writer for Discord payloads
    chatlog/            the chat mirror
      ChatLogCapture    picks up chat, commands, joins and leaves
      ChatLogReporter   queues the lines and posts them, one channel per server
      ChatLogFile       a match server's chat.log: written there, read on the hub
      ChatLogMessage    how a line and a match start or end look in Discord
      ChatLogSetup      has the bot create the channels
      DiscordBotChannel posts into one channel as the bot

  round/                a round on the hex map
    Teams               who is on which team: join, start hex, reconnect, leader
    Hexes               the hexes and who owns them
    StartLoadout        the start package a new team gets
    CoreCapture         taking a core: the 5 seconds, the wipe, the new core
    Elimination         a team is out: lost its last core, surrendered, or Extinction took it
    Invites             /invite: Fallen players join a team
    RoundEnd            how a round ends: last team standing, /die, /over; the map the next one is hosted on
    RoundTime           the round clock and /time
    Attrition           units die far from an owned core and on a capture
    ExtinctionWave      the late-game wave that eats the map
    FullAssault         /fullassault
    Rules               the game rules set every round, and console corecap

  map/                  generating the hex map
    MapGenerator        one generation, pass by pass, and the sync to clients
    Layout              which hexes are filled, and wall, passage or open between neighbours
    Walls               the layout turned into wall tiles
    Resources           the order of the resource passes, the noise they share, the count
    Ores                ores, and the few tiles every hex is guaranteed
    Liquids             water and tar patches
    Seeds               next seed, last seed, generation on/off (console oregen)

  players/              what the server remembers about players, and the commands that show it
    PlayerDb            the database file, its one writer, its tables
    Playtime            sessions and playtime
    StoredPlayers       a stored player: found by name or UUID
    PlayerStats         a stored player's numbers shown: /info, console playerinfo and elo
    Leaderboard         ranked ELO: the rating math, the stored ratings, /top
    MatchHistory        every finished match: written, read, recounted
    HistoryMenu         /history
    Players             an online player: found by name or UUID, how the name is shown

  server/               the server process itself
    Restart             the graceful restart for updates
    Metrics             player counts: the log line, and the count the server list shows
    Js                  /js

  shared/               tools every feature uses
    Text                coloured chat text and the standard messages
    Dialogs             menus and text inputs, queued so nothing overlaps a warning
    PluginLog           log lines with the plugin's prefix
    MessageIdFilter     cuts client message ids out of the console log
    PropertiesFile      reading and writing .properties files
    Secrets             the secrets file config/evict.env
```

File count: 121 before step 1b, 115 after it, 115 after step 2, 97 after
step 3, 101 after step 4 (the outline said 100; step 4c adds
`StoredPlayers`).

### 2. Step 2 - the move

Each file gets a new `package` line; every file that names it gets a new
import. Moved with `git mv`. Nothing else changes, except:

- **Access.** A member becomes `public` when its caller lands in another
  folder, and nothing is moved or rewritten to avoid that. A text scan found:
  `Dialogs.warnings`, `menuResult`, `textResult`, `canWarn`, `showWarning`,
  `finishWarning`, `flush` (used by `Warnings`). Step 1b removed the three
  others the scan had found (`Matchmaking.describe`, `Matchmaking.nerfWarning`,
  `SpectateMenu.matchLabel`), and what it adds is public from the start
  (`RoundEnd.pinNextMap`, `WorkerFolder.removeLeftoverNerfPatch`,
  `Matchmaking.openModeMenu`). The compiler has the last word.
- **Wildcard imports** of `Extinction`, `Extinction.gen`, `.data` and
  `.round` (in `ConsoleCommands` and `EvictMapPlugin`) become the single
  imports now needed.
- **Names written out in full inside code** (`Extinction.core.util.Players.byUuid`,
  `Extinction.Elo.STARTING_ELO`, `Extinction.Attrition.coreSummary()`,
  `Extinction.discord.DiscordFormat.playerName`, ...) are updated in place.
- **`commands/` then holds our `Player` and `Command`** next to files that mean
  Mindustry's `Player` and Arc's `Command`. Their explicit imports
  (`mindustry.gen.Player`, `arc.util.CommandHandler.Command`) must stay.
- The folders `core/`, `data/` and `gen/` are gone. `plugin.json` is untouched.

Why three files are not where their name suggests: `EvictSettings` goes to
`map/` (the two generators read its non-public members; it is dissolved in
4b). `AdminSync`, `MatchBans`, `Ticks` go straight into the folder of the file
they are folded into in step 3. `HexGrid`, `CoreMarkerFloor`, `StartLoadout`
go to `round/`: every user but the generator is there.

Sorted by target folder. Left: today. Right: after step 2.

`src/Extinction/Config.java` -> `src/Extinction/Config.java`
`src/Extinction/EvictMapPlugin.java` -> `src/Extinction/EvictMapPlugin.java`

`src/Extinction/commands/Admin.java` -> `src/Extinction/commands/Admin.java`
`src/Extinction/core/cmd/Arg.java` -> `src/Extinction/commands/Arg.java`
`src/Extinction/core/cmd/ArgType.java` -> `src/Extinction/commands/ArgType.java`
`src/Extinction/core/cmd/Command.java` -> `src/Extinction/commands/Command.java`
`src/Extinction/core/cmd/CommandContext.java` -> `src/Extinction/commands/CommandContext.java`
`src/Extinction/core/cmd/CommandError.java` -> `src/Extinction/commands/CommandError.java`
`src/Extinction/core/cmd/Commands.java` -> `src/Extinction/commands/Commands.java`
`src/Extinction/commands/Console.java` -> `src/Extinction/commands/Console.java`
`src/Extinction/commands/ConsoleCommands.java` -> `src/Extinction/commands/ConsoleCommands.java`
`src/Extinction/Help.java` -> `src/Extinction/commands/Help.java`
`src/Extinction/core/cmd/Perm.java` -> `src/Extinction/commands/Perm.java`
`src/Extinction/commands/Player.java` -> `src/Extinction/commands/Player.java`

`src/Extinction/BanCascade.java` -> `src/Extinction/bans/BanCascade.java`
`src/Extinction/BanFreeze.java` -> `src/Extinction/bans/BanFreeze.java`
`src/Extinction/BanList.java` -> `src/Extinction/bans/BanList.java`
`src/Extinction/BanMenu.java` -> `src/Extinction/bans/BanMenu.java`
`src/Extinction/BanScreen.java` -> `src/Extinction/bans/BanScreen.java`
`src/Extinction/Bans.java` -> `src/Extinction/bans/Bans.java`
`src/Extinction/Evasion.java` -> `src/Extinction/bans/Evasion.java`
`src/Extinction/RemoteBan.java` -> `src/Extinction/bans/RemoteBan.java`
`src/Extinction/WorkerBans.java` -> `src/Extinction/bans/WorkerBans.java`

`src/Extinction/BannedWords.java` -> `src/Extinction/moderation/BannedWords.java`
`src/Extinction/MuteFiles.java` -> `src/Extinction/moderation/MuteFiles.java`
`src/Extinction/Mutes.java` -> `src/Extinction/moderation/Mutes.java`
`src/Extinction/WarningList.java` -> `src/Extinction/moderation/WarningList.java`
`src/Extinction/Warnings.java` -> `src/Extinction/moderation/Warnings.java`
`src/Extinction/WordFilter.java` -> `src/Extinction/moderation/WordFilter.java`

`src/Extinction/FreeMenu.java` -> `src/Extinction/vpn/FreeMenu.java`
`src/Extinction/IpApi.java` -> `src/Extinction/vpn/IpApi.java`
`src/Extinction/LockGate.java` -> `src/Extinction/vpn/LockGate.java`
`src/Extinction/LockList.java` -> `src/Extinction/vpn/LockList.java`
`src/Extinction/PlayerLock.java` -> `src/Extinction/vpn/PlayerLock.java`
`src/Extinction/VpnApi.java` -> `src/Extinction/vpn/VpnApi.java`
`src/Extinction/VpnScan.java` -> `src/Extinction/vpn/VpnScan.java`
`src/Extinction/VpnSources.java` -> `src/Extinction/vpn/VpnSources.java`
`src/Extinction/VpnVerdict.java` -> `src/Extinction/vpn/VpnVerdict.java`

`src/Extinction/data/AdminSync.java` -> `src/Extinction/matches/AdminSync.java`
`src/Extinction/MatchHandshake.java` -> `src/Extinction/matches/MatchHandshake.java`
`src/Extinction/MatchMode.java` -> `src/Extinction/matches/MatchMode.java`
`src/Extinction/MatchResult.java` -> `src/Extinction/matches/MatchResult.java`
`src/Extinction/MatchSlot.java` -> `src/Extinction/matches/MatchSlot.java`
`src/Extinction/Matches.java` -> `src/Extinction/matches/Matches.java`
`src/Extinction/WorkerFolder.java` -> `src/Extinction/matches/WorkerFolder.java`
`src/Extinction/WorkerReports.java` -> `src/Extinction/matches/WorkerReports.java`

`src/Extinction/Challenges.java` -> `src/Extinction/matches/menus/Challenges.java`
`src/Extinction/MatchDraft.java` -> `src/Extinction/matches/menus/MatchDraft.java`
`src/Extinction/MatchDrafts.java` -> `src/Extinction/matches/menus/MatchDrafts.java`
`src/Extinction/Matchmaking.java` -> `src/Extinction/matches/menus/Matchmaking.java`
`src/Extinction/SpectateMenu.java` -> `src/Extinction/matches/menus/SpectateMenu.java`

`src/Extinction/DisconnectPause.java` -> `src/Extinction/matches/worker/DisconnectPause.java`
`src/Extinction/MatchBans.java` -> `src/Extinction/matches/worker/MatchBans.java`
`src/Extinction/MatchChat.java` -> `src/Extinction/matches/worker/MatchChat.java`
`src/Extinction/Referee.java` -> `src/Extinction/matches/worker/Referee.java`
`src/Extinction/Sandbox.java` -> `src/Extinction/matches/worker/Sandbox.java`
`src/Extinction/StartGate.java` -> `src/Extinction/matches/worker/StartGate.java`
`src/Extinction/TrainingRestart.java` -> `src/Extinction/matches/worker/TrainingRestart.java`
`src/Extinction/WorkerExit.java` -> `src/Extinction/matches/worker/WorkerExit.java`
`src/Extinction/WorkerStatus.java` -> `src/Extinction/matches/worker/WorkerStatus.java`

`src/Extinction/BanLog.java` -> `src/Extinction/discord/BanLog.java`
`src/Extinction/DiscordApi.java` -> `src/Extinction/discord/DiscordApi.java`
`src/Extinction/discord/DiscordFormat.java` -> `src/Extinction/discord/DiscordFormat.java`
`src/Extinction/DiscordGateway.java` -> `src/Extinction/discord/DiscordGateway.java`
`src/Extinction/discord/DiscordJson.java` -> `src/Extinction/discord/DiscordJson.java`
`src/Extinction/DiscordModeration.java` -> `src/Extinction/discord/DiscordModeration.java`
`src/Extinction/DiscordStatus.java` -> `src/Extinction/discord/DiscordStatus.java`
`src/Extinction/discord/DiscordWebhook.java` -> `src/Extinction/discord/DiscordWebhook.java`

`src/Extinction/ChatLogCapture.java` -> `src/Extinction/discord/chatlog/ChatLogCapture.java`
`src/Extinction/discord/ChatLogFile.java` -> `src/Extinction/discord/chatlog/ChatLogFile.java`
`src/Extinction/discord/ChatLogMessage.java` -> `src/Extinction/discord/chatlog/ChatLogMessage.java`
`src/Extinction/discord/ChatLogReporter.java` -> `src/Extinction/discord/chatlog/ChatLogReporter.java`
`src/Extinction/discord/ChatLogTail.java` -> `src/Extinction/discord/chatlog/ChatLogTail.java`
`src/Extinction/discord/DiscordBotChannel.java` -> `src/Extinction/discord/chatlog/DiscordBotChannel.java`
`src/Extinction/discord/DiscordGuildSetup.java` -> `src/Extinction/discord/chatlog/DiscordGuildSetup.java`

`src/Extinction/Attrition.java` -> `src/Extinction/round/Attrition.java`
`src/Extinction/round/CoreCapture.java` -> `src/Extinction/round/CoreCapture.java`
`src/Extinction/gen/CoreMarkerFloor.java` -> `src/Extinction/round/CoreMarkerFloor.java`
`src/Extinction/ExtinctionWave.java` -> `src/Extinction/round/ExtinctionWave.java`
`src/Extinction/FullAssault.java` -> `src/Extinction/round/FullAssault.java`
`src/Extinction/round/HexGeometry.java` -> `src/Extinction/round/HexGeometry.java`
`src/Extinction/gen/HexGrid.java` -> `src/Extinction/round/HexGrid.java`
`src/Extinction/round/HexSlot.java` -> `src/Extinction/round/HexSlot.java`
`src/Extinction/round/InviteManager.java` -> `src/Extinction/round/InviteManager.java`
`src/Extinction/RoundEnd.java` -> `src/Extinction/round/RoundEnd.java`
`src/Extinction/RoundTime.java` -> `src/Extinction/round/RoundTime.java`
`src/Extinction/Rules.java` -> `src/Extinction/round/Rules.java`
`src/Extinction/gen/StartLoadout.java` -> `src/Extinction/round/StartLoadout.java`
`src/Extinction/round/TeamColors.java` -> `src/Extinction/round/TeamColors.java`
`src/Extinction/round/TeamManager.java` -> `src/Extinction/round/TeamManager.java`

`src/Extinction/gen/EvictRuntimeState.java` -> `src/Extinction/map/EvictRuntimeState.java`
`src/Extinction/gen/EvictSettings.java` -> `src/Extinction/map/EvictSettings.java`
`src/Extinction/gen/EvictTerrainGenerator.java` -> `src/Extinction/map/EvictTerrainGenerator.java`
`src/Extinction/gen/ResourceGenerator.java` -> `src/Extinction/map/ResourceGenerator.java`

`src/Extinction/Elo.java` -> `src/Extinction/players/Elo.java`
`src/Extinction/History.java` -> `src/Extinction/players/History.java`
`src/Extinction/Leaderboard.java` -> `src/Extinction/players/Leaderboard.java`
`src/Extinction/MatchHistory.java` -> `src/Extinction/players/MatchHistory.java`
`src/Extinction/data/PlayerDataManager.java` -> `src/Extinction/players/PlayerDataManager.java`
`src/Extinction/PlayerNames.java` -> `src/Extinction/players/PlayerNames.java`
`src/Extinction/PlayerStats.java` -> `src/Extinction/players/PlayerStats.java`
`src/Extinction/core/util/Players.java` -> `src/Extinction/players/Players.java`

`src/Extinction/Js.java` -> `src/Extinction/server/Js.java`
`src/Extinction/Metrics.java` -> `src/Extinction/server/Metrics.java`
`src/Extinction/Restart.java` -> `src/Extinction/server/Restart.java`
`src/Extinction/core/util/Ticks.java` -> `src/Extinction/server/Ticks.java`

`src/Extinction/core/text/Colors.java` -> `src/Extinction/shared/Colors.java`
`src/Extinction/Dialogs.java` -> `src/Extinction/shared/Dialogs.java`
`src/Extinction/core/io/EnvFile.java` -> `src/Extinction/shared/EnvFile.java`
`src/Extinction/core/util/MessageIdFilter.java` -> `src/Extinction/shared/MessageIdFilter.java`
`src/Extinction/core/text/Msg.java` -> `src/Extinction/shared/Msg.java`
`src/Extinction/core/util/PluginLog.java` -> `src/Extinction/shared/PluginLog.java`
`src/Extinction/core/io/PropertiesFile.java` -> `src/Extinction/shared/PropertiesFile.java`
`src/Extinction/core/io/Secrets.java` -> `src/Extinction/shared/Secrets.java`
`src/Extinction/core/text/Text.java` -> `src/Extinction/shared/Text.java`

**The tests.** Every test reaches into its subject through non-public
constructors or by reflection, so it must sit in its subject's package. The
test files stay in `tests/`; a test changes only its `package` line, its
imports, and the name its `.ps1` runs (`Extinction.<Test>` becomes
`<package>.<Test>`). No assertion changes, in any step from 2 on.

| Test | `package` after step 2 | Because of | Touched again in |
|---|---|---|---|
| `BanFreezeTest` | `Extinction.bans` | `BanFreeze`'s test constructor | 3 (`PlayerNames`) |
| `MutesTest` | `Extinction.moderation` | `Mutes`' test constructor, `MuteFiles` | - |
| `WarningsTest` | `Extinction.moderation` | `WarningList`, `Warnings`' test constructor | 3 (`PlayerNames`) |
| `PlayerModerationInfoTest` | `Extinction.moderation` | the same three | 3 (`PlayerNames`), 4c (set-up) |
| `MatchHistoryTest` | `Extinction.players` | its subject | 3 (`Elo`), 4b (`new ChatLogReporter(null)`), 4c (set-up), 5 (`History`, `DuelMatch`) |
| `ModerationDiscordTest` | `Extinction.discord` | `DiscordApi` is not public | 5 (`DiscordModeration`) |
| `NoContestTest` | `Extinction.matches.worker` | `Referee` | - |
| `WorkerSurrenderTest` | `Extinction.matches.worker` | `Referee`, `StartGate` | - |
| `PlayMenuTest` | `Extinction.matches.menus` | its subject `Matchmaking`; it reaches into `Matches` by reflection | 4b (`new ChatLogReporter(null)`), 4c (`new Matches(...)`), 5 (`Matchmaking`) |

`PlayMenuTest` is what step 1b left of `NerfTest`; `PureMapsTest` went in
step 1b.

Class names written as text change in step 2 as well:
`"Extinction.DiscordModeration$Interaction"` in `ModerationDiscordTest` gets
`.discord`; `"Extinction.discord.ChatLogReporter$Channel"` in
`MatchHistoryTest` gets `.chatlog` (the step 1 plan had missed this one; it
named `Extinction.Nerf.provision` in the deleted `tests/test-nerf-worker.ps1`
instead). If `restructure/smoke.ps1` calls
`Extinction.WorkerFolder.removeLeftoverNerfPatch` after step 1b, that text
gets `.matches`.

### 3. Step 3 - joins

A join moves the small type's text whole into its neighbour's file. It
becomes a **second type** in that file (top level, without `public`) when
only its own folder uses it, and a **nested type** (`public static`, callers
import `Host.Name`) when another folder uses it. Members are never merged
into another class, so every type keeps its own static initialiser.

| Folder | Folded in | Into (stays the public type) | Form | Why it is one topic | Used by name elsewhere |
|---|---|---|---|---|---|
| `commands` | `Arg`, `ArgType`, `Command`, `CommandContext`, `CommandError`, `Perm` | `Commands` | second types | one thing: how a command is declared, checked and run | nobody outside the folder. `Help` means Arc's `Command`; its import stays |
| `shared` | `Colors`, `Msg` | `Text` | nested | the colour tags and stock messages are what `Text` is built from | `commands/Commands` |
| `shared` | `EnvFile` | `Secrets` | second type | only `Secrets` reads it: together they are the secrets file | - |
| `server` | `Ticks` | `Restart` | second type | only `Restart` uses it | - |
| `players` | `Elo` | `Leaderboard` | nested | the ranked ladder: how a rating moves, who is on top | `PlayerDataManager` (written out in full), `MatchHistory` (once by its short name through an import, twice in full); **`MatchHistoryTest`**. Corrected after step 3: `matches/WorkerReports` never names `Elo` |
| `players` | `PlayerNames` | `Players` | nested | an online player: found, and how the name is shown | 15 source files (corrected after step 3); **`BanFreezeTest`, `WarningsTest`, `PlayerModerationInfoTest`** |
| `discord/chatlog` | `ChatLogTail` | `ChatLogFile` | nested | one file on disk (`chat.log`): the match server writes it, the hub reads it | `matches/WorkerReports` |
| `matches` | `AdminSync` | `WorkerFolder` | nested | one file (`evict-admins.properties`): `WorkerFolder` writes it, `AdminSync` reads it back | `EvictMapPlugin` |
| `matches/worker` | `MatchBans` | `Referee` | nested | the referee's ruling on a banned participant; it is the Referee's field `bans` | nobody by name; `bans/WorkerBans` and **`NoContestTest`** call it through `referee.bans` |
| `round` | `HexSlot`, `HexGeometry` | `HexGrid` | `HexSlot` nested, `HexGeometry` second type | the hex: its measures, one hex, distances between hexes | `HexSlot`: the map generator, `TrainingRestart`, `ExtinctionWave` |
| `round` | `CoreMarkerFloor` | `CoreCapture` | nested | the floor under a core belongs to placing a core | the map generator, `StartLoadout` |

Small files that stay, and why: `Admin` (68 lines, rule 3 names the file),
`BannedWords` (52, the list edited by hand; a console line names the file),
`FullAssault` (85), `MatchChat` (82), `Js` (56) - each a thing of its own
with no neighbour on its topic; `MatchSlot` (about 86 after step 1b), `PropertiesFile` (97),
`DiscordJson` (98) - at the mark and used by many; `PluginLog` (33) - one
job, called from 39 files; `Metrics` (36), `EvictRuntimeState` (40) - they
grow in step 4; `TeamColors` (96) - folded in 4e into what is left of
`TeamManager`, not into the 2071-line file first.

### 4. Step 4 - the big old files

Topics and target files. The piece-by-piece plan is written at the start of
each sub-step.

**4a `commands/ConsoleCommands` (367 lines, deleted).** Three commands.
Planned piece by piece in "Step 4a - ConsoleCommands"; that section wins
where the outline below is shorter.

- Its three entries go to the top of `commands/Console`, in today's order
  `oregen`, `corecap`, `chatlog`, ahead of every other entry.
- `oregen`'s work (status, gen, seed) goes to `map/EvictRuntimeState`,
  which already holds the seed and the switch; `auto` only flips that
  switch and stays in the entry.
- `corecap`'s arithmetic and its counter go to `round/Rules`.
- `chatlog`: the reporter already does the work; its console texts stay with
  the entry, like the fifteen entries already there.
- Risky: the order of registration is the order console `help` prints (the
  server check records it now). Texts move untouched: raw
  `Log.info("[EvictMapGenerator] ...")`, three `corecap` lines without the
  prefix, no switch to `PluginLog`. The counter turns from a field of one
  object into static state. On a match server the reporter and the Discord
  commands are null. `oregen gen` calls back into the plugin's
  `generate(seed, true)`.

**4b `map/EvictSettings` (889 lines, deleted).** Planned piece by piece in
"Step 4b - EvictSettings"; that section wins where the outline below is
shorter, and it corrects the outline in the three places marked. Topics:
wall percentages; water (with keys from older versions); ores (6 kinds x 4
numbers); the chat mirror's channels (hub, plus one key per port); two
values nothing reads (unit build speed, banned blocks); load, validation,
save; the start-up summary line.

- Every value becomes a field of `Config`. The value types (`OreKind`,
  `OreSettings`, `WaterSettings`) and the status texts (`compact...`) move
  with their fields.
- *Corrected:* not "one load and one save". `Config` keeps today's two
  halves - its own 20 keys, read key by key, and the old `EvictSettings`
  keys, read in one go - each with its own write. One write for all would
  change the file on disk after a bad value (open point 7).
- `ChatLogReporter`'s constructor loses the parameter (`PlayMenuTest` and
  `MatchHistoryTest` follow: both build one with `null`). *Corrected:* it
  reads the channel fields, and writes through three methods that stay.
- `Console.register` and `EvictRuntimeState.showStatus` lose the `settings`
  parameter step 4a gave them.
- Risky: **the properties file** - every key and default; the old keys still
  read as a fallback (`water.patchAttemptsPercentPerHex`,
  `water.patchAttemptsPercent`, `water.largePatchWeight` with
  `smallPatchWeight` and `mediumPatchWeight`); the per-port keys, found by
  prefix. `EvictSettings.load` stops at the first bad value: it logs
  "Keeping defaults", keeps what it read before, leaves the rest at the
  defaults and writes nothing back; `Config.load` falls back field by
  field. Both survive side by side, in the same order.
- *Corrected:* the "Created persistent settings file" branch can be
  reached - no file, and the folder cannot be written - and stays. The four
  public setters nobody calls go, but hold no text. `inventory-before.txt`
  changes in two other lines: the file's path and its comment line, each
  typed once instead of twice.

**4c `players/PlayerDataManager` (1283 lines, deleted).** Planned piece by
piece in "Step 4c - PlayerDataManager"; that section wins where the outline
below is shorter, and it corrects the outline in the place marked.

| Topic | Goes to |
|---|---|
| the database file, the one writer thread, the tables, reading the hub's file on a match server, shutdown | new `players/PlayerDb` |
| sessions and playtime | new `players/Playtime` |
| recording a finished match (Ranked with ELO, 1v1, FFA, Teams) and its SQL | `players/MatchHistory` |
| finding a stored player by name or UUID, the `PlayerInfo` record | *Corrected:* new `players/StoredPlayers`, not `players/PlayerStats`. `BanMenu`, `Mutes`, `Warnings` and the top list need the lookup before `PlayerStats` can be built, and `PlayerStats` cannot be built earlier without moving menu numbers |
| the top list by ELO, setting an ELO, "a rating changed" | `players/Leaderboard` |

- Found while planning: no connection is kept open. Every job opens its
  own and closes it; the one thread only puts the jobs in a row.
- Risky: **database writes** - one writer thread, jobs in the order they
  were queued, the tables created by the first job; table and column text
  moves untouched. A match server never opens the database for writing. The
  session bookkeeping is guarded by one lock, so it moves as one piece.
  Shutdown flushes the sessions, then drains the queue. Answers come back
  on the main thread. Nine classes take `PlayerDataManager` in their
  constructor and two tests build one: constructors change, test set-up
  follows, assertions do not.

**4d the two generators.**

| Old file | Topic | Goes to |
|---|---|---|
| `map/EvictTerrainGenerator` (1498) | which hexes are filled, what stands between two neighbours, the repair that keeps every hex reachable | new `map/Layout` |
| | the layout turned into tiles: zones, wall templates, doorways | new `map/Walls` |
| | the run itself: size check, tiles written, cores placed, sync to clients, the hex list handed to the round | stays (`MapGenerator` in step 5) |
| `map/ResourceGenerator` (990) | water and tar patches | new `map/Liquids` |
| | ore fields and the per-hex guarantee | new `map/Ores` |
| | the order of the passes, the shared noise and patch growth, the count | stays (`Resources` in step 5) |

- Risky: **the random-number sequence.** One generator made from the seed
  is handed from the filled hexes to the edge types to the repair; the
  resource passes run water, tar, the six ores in a fixed order, then the
  guarantee. Edge types are drawn while walking a hash set of `Edge`
  records, so `Cell` and `Edge` must stay records with the same fields in
  the same order - their hash decides which wall gets which draw. The
  server check fingerprints one seed, on the hub, through `oregen gen`; a
  match server's generation and the tile sync to clients are covered by
  nothing.

**4e `round/TeamManager` (2071) with `CoreCapture` (530) and `InviteManager` (478).**

| Topic in `TeamManager` | Goes to |
|---|---|
| who is on which team: join, reconnect, teammates, spectators and locked accounts, leader, team names, status lines; the start hex and the team number (with `TeamColors`) | stays (`Teams` in step 5) |
| the hex list, who owns a hex, which hex a core or a unit is in, nearest enemy core | `round/HexGrid` (`Hexes` in step 5) |
| a team is out: by its last core, by surrender, by Extinction; who claims its players | new `round/Elimination` |
| victory, the early end, and from the plugin the hub's round-end report | `round/RoundEnd` |
| the round clock and its pauses | `round/RoundTime` |
| a Fallen player or a spectator joins a team | `round/InviteManager` (`Invites` in step 5) |
| the "this core change is ours, not a capture" switch | `round/CoreCapture` |

- Risky: one object's state (about thirty maps, lists and flags) gets
  several owners that must all look at the same data. The team random
  generator: start hex first, then team number, from one generator. The
  order inside `beginRound`. The capture switch around claiming, surrender
  and Extinction. The order elimination, claimant, invites, chat message.
  The victory sentence written before the victory handler runs. The six
  match-server switches the plugin sets, some at start-up and some at
  `PlayEvent`. `CoreCapture`'s delayed steps, guarded by the round number.

**4f `EvictMapPlugin` (970), last.**

| Leaves the plugin | Goes to |
|---|---|
| the match-server rules for teams, freeing a knocked-out team, the spectator's welcome | `matches/worker/Referee` |
| the scan that gives connected players a team, with its two "leave this one out" tests | `round/TeamManager` (`Teams` in step 5) |
| round victory on the hub and the round-end report | `round/RoundEnd` |
| the core-change detector (two tile events and their map) | `round/CoreCapture` |
| the player count the server list shows | `server/Metrics` |
| rebuilding the world indexes after generation | `map/EvictTerrainGenerator` (`MapGenerator` in step 5) |

- Stays: the fields, `init` as the start-up order and the list of events,
  the two command registrations, the new-round list of `beginRound` calls,
  the hub-or-match-server switch for a ban, `guarded`.
- Risky: **the order of the fields** is the order the objects are built,
  and with it the order menus get their numbers. The order of the
  `install()` calls is the order of chat filters, action filters and packet
  handlers. The order of the `Events.on` lines, with the six after "After
  plugin joins" last. The order inside the update trigger. Every
  hub-or-match-server branch. The stage names in `guarded` are log lines.

### 5. Step 5 - names

| Old | New | Why |
|---|---|---|
| `EvictMapPlugin` | `ExtinctionPlugin` | the plugin is Extinction; open point 1 |
| `round/TeamManager` | `Teams` | named after the thing (rule 2) |
| `round/InviteManager` | `Invites` | the same |
| `round/HexGrid` | `Hexes` | after 3 and 4e it holds the round's hexes and their owners, not only the grid's measures |
| `map/EvictTerrainGenerator` | `MapGenerator` | "Evict"; after 4d it runs the whole generation, not the terrain |
| `map/ResourceGenerator` | `Resources` | after 4d `Ores` and `Liquids` generate; this is their order and shared noise |
| `map/EvictRuntimeState` | `Seeds` | "Evict", and "runtime state" says nothing: it is the next seed, the last seed and the generation switch |
| `matches/menus/Matchmaking` | `PlayMenu` | nothing is matched automatically; it is the /play menu |
| `players/History` | `HistoryMenu` | it is the /history menu; `MatchHistory` is the stored matches |
| `discord/DiscordModeration` | `DiscordCommands` | console, config and GAMEPLAY.md call it "Discord commands"; the ban log is moderation in Discord too |
| `discord/chatlog/DiscordGuildSetup` | `ChatLogSetup` | "guild" is Discord's internal word; it creates the chat mirror's channels |
| `matches/WorkerFolder`, `matches/WorkerReports` | `MatchFolder`, `MatchReports` | both run on the hub, next to a folder `worker/` that holds what runs on the match server. Afterwards one rule holds: "Worker" in a name means the code runs on the match server (`worker/`, `WorkerStatus`, `WorkerExit`, `bans/WorkerBans`); the hub's side of a match is named "Match", like `MatchSlot` beside them |
| `MatchHistory.DuelMatch`, `findDuelHistory` | `PlayedMatch`, `findHistory` | it holds Ranked, 1v1, Teams and FFA rows |
| fields and methods saying `duel` where any /play match or the match-server role is meant | `match...`, `worker...` | plugin: `duelWorker`, `duelWorkerReferee`, `duelChat`; teams: `setDuelMode` and its four siblings; pool: `activeDuels`, `connectedDuelPlayers`, `tryReturnToActiveDuel` |
| folders `gen`, `data`, `core` | `map`, `players`, `shared` | done by step 2. "core" is the building in this game |

Not renamed: `BannedWords` (a console line names the file); `Config`'s
`duel...` fields (each mirrors its key); `recordCasualDuelResult` and
`insertDuelMatch` (they are about a 1v1); everything under "What never
changes" - keys, file names, the launch switch, the HUD id, thread names,
log lines, tables. Tests follow a rename in the same commit, including
names they hold as text.

Comments: one sentence at the top of each file; a "why" longer than two
lines moves to `docs/GAMEPLAY.md` with a pointer. `Restart` points at
`docs/RESTART_LOOP.md`, which does not exist: the pointer goes to
GAMEPLAY.md, "Console commands".

**Collected for step 5.** Noted by the Coder and the Reviewers on the way.
None of it changes what the plugin does; none of it is touched before
step 5.

- **Comments that name what is gone or has moved:**
  `discord/DiscordFormat.java:18` (`{@code Extinction.DiscordStatus}`);
  `players/PlayerDataManager.java` near lines 144 and 689 (`{@link
  Extinction.Elo...}` - 4c moves that code, the comment is put right where
  it lands); `map/EvictSettings.java:101` (`{@code core.io.Secrets}` - the
  same in 4b); the `HexSlot` comment in `round/HexGrid` ("lives as its own
  top-level type instead of nested in TeamManager"); the class comment of
  `commands/Commands` (the "~319-line hand-rolled
  `ConsoleCommands.register()`", a class step 4a deletes); the first line
  of `server/Restart` (`docs/RESTART_LOOP.md`, see above); the first line
  of `commands/Console` ("Registered by EvictMapPlugin") once the plugin is
  renamed - and its "one entry each, nothing else", which five helper
  methods under `register` make a little less true (Reviewer of step 4a).
- **Imports and written-out names:** about 40 imports that name a class of
  the file's own folder; a file importing its own nested type (`CoreCapture`,
  `HexGrid`); `Restart` importing `Ticks`, which now stands in the same
  file; names written out in full that no longer need to be
  (`Extinction.players.Leaderboard.Elo` inside `players/`,
  `mindustry.gen.Groups` in `EvictRuntimeState.generateTerrain` after 4a);
  import blocks that are no longer in order.
- **The rename of `WorkerFolder` and `WorkerReports`** (table above) drags
  three things outside `src/`: `restructure/smoke.ps1` calls
  `Extinction.matches.WorkerFolder` by name; `CLAUDE.md` names
  `WorkerFolder.refreshJars()`; `docs/GAMEPLAY.md` names both. The first
  two are not the Coder's files: the session the owner talks to changes
  them in the same commit, or the server check fails.
- **Odd shapes step 1b left:** `tests/PlayMenuTest.java` creates two
  players nobody clicks (Carol, Dave) and fills a list nothing reads;
  `SpectateMenu.matchLabel` calls its local `oldSuffix`; a stray empty line
  in `WorkerFolder.launch` and one after `if (duelWorker) {` in the
  plugin's `PlayEvent` handler.
- **Sizes:** `players/Leaderboard.java` is 98 lines after the join; 4c
  gives it the top list, so it is looked at again after 4c, not before.
- **`Log` and `PluginLog` side by side in `commands/Console`** after 4a
  (three entries print through `Log` with the prefix typed out, fifteen
  through `PluginLog`). Making them one changes no output but many lines of
  `inventory-before.txt`; if it is done, it is a step of its own with the
  lines named, not part of "names and comments".
- **First sentences that are no longer true or complete after the joins**
  (Reviewer of step 3): `discord/chatlog/ChatLogFile.java` says "A worker's
  side of the chat mirror" and now also holds the hub's side - this one is
  untrue; `players/Leaderboard.java` (the rating math is in there now);
  `players/Players.java` ("Player-lookup helpers" - now also how a name is
  shown); `commands/Commands.java` (describes the class; the file is the
  whole command framework); `matches/WorkerFolder.java` (describes the hub
  side; `AdminSync` runs on the match server); `shared/Text.java`;
  `matches/worker/Referee.java` (does not mention bans).
- **Access left over from the joins** (Reviewer of step 3):
  `Commands.command()` and `Commands.all()` are public methods over the now
  package-private `Command`; `Secrets.file()` returns the package-private
  `EnvFile` and nobody calls it; `CoreCapture` imports its own nested
  `CoreMarkerFloor` (also in the imports line above).
- **From step 4b, in `Config`:** the moved fields keep `EvictSettings`'
  names instead of mirroring their keys like the others (`fullWallPercent`,
  `smallWallPercent`, `openPercent`, `passagePercent` for `wall.*`;
  `waterSettings`; `bannedBlockNames`); five checkers are still called
  `...WithoutSaving` although their saving twins are gone;
  `setOreSettingsWithoutSaving` still refuses a missing ore kind nobody can
  pass; `Extinction.Config.` and `Extinction.round.Attrition.` are written
  out in full; the comment blocks above the three chat-mirror methods and
  `readChatLogSettings` are longer than rule 6 wants. `tests/config-file/`
  compares two jars, so it is a tool of the restructure: it goes when
  `restructure/` goes.
- **From step 4a** (its Reviewer; the Chef agrees with all four):
  `EvictRuntimeState.generateTerrain` reads like the generator itself; it
  is console `oregen gen`, picks the seed and calls back into the plugin.
  It stays in the file and gets a name that says so when the file becomes
  `Seeds`. `chatlog` is the largest entry of `commands/Console` (110
  lines) and the only one that goes on outside `register`
  (`handleChatLogPort`, about 420 lines further down). Two parts of it are
  work, not console text, and by rule 3 belong in `discord/chatlog`: its
  `setup` arm also wires the Discord slash commands, and
  `handleChatLogPort` works out the pool's port range. That is a move, not
  a name: if it is done, a small step of its own after 4f, with no text
  changed; the entry then shrinks to its texts and the helper goes.
- **From step 4c:** `MatchHistory` carries its own `deliver`,
  `addColumnIfMissing` and `DEFAULT_ELO`, each a double of `PlayerDb`'s;
  joining them changes counts in `inventory-before.txt`, so the lines are
  named when it is done. Names that no longer fit: `searchPlayerInfo`,
  `findPlayerInfoByUuid` and `PlayerInfo` on `StoredPlayers` (the class
  says "stored player" already); the field `data` in `Mutes` and
  `Warnings`; `Extinction.players.` written out in full inside `players/`.
  The four result methods of `MatchHistory` have no match-server test of
  their own - not a name: one line each, a change for the owner to order.
  `tests/data-file/` goes when `restructure/` goes.

**Collected for step 6 (docs).**

- `docs/GAMEPLAY.md`, "Player data": its first sentence says what
  `MatchHistory` owns "(move-only, 1.15.25)". After step 4c it also records
  every result; the section names no other class and stays true.

- `docs/GAMEPLAY.md` still names paths from before step 2:
  `src/Extinction/BannedWords.java` (line 143), `core/util/MessageIdFilter`
  (173 and 197), `core/io/EnvFile` and `core/io/Secrets` (180). It also
  names classes step 5 renames (`WorkerFolder`, `WorkerReports`,
  `DiscordGuildSetup`, ...): step 6 follows the names step 5 ends with.
- `docs/GAMEPLAY.md`, "Properties-only settings": after step 4b every key
  is a field of `Config`, the text says so for some of them only. It does
  not say what a bad value does - the default for that key in one half of
  the file, the end of the load in the other (step 4b, "Two halves"). Its
  line on `rules.unitBuildSpeedMultiplier` says the value applies; nothing
  reads it (open point 3).
- `CLAUDE.md`, the owner's session, not the Coder: it says there is no
  system Java and names a bundled JDK 21; in fact a system JDK 17 is
  installed and the bundled one is 25. It names `WorkerFolder.refreshJars()`
  and `EvictMapPlugin`. The Pure sentence is open point 6.

### 6. Open points

1. **Renaming `EvictMapPlugin` to `ExtinctionPlugin`** needs the `"main"` line in
   `plugin.json` changed with it. Only the mod loader reads that line; the
   plugin's name, the jar and every file on the server stay.
   **Decided by the owner: yes, rename it.**
2. **Rule 5 and features that wire themselves.** `Bans`, `BanScreen` and
   `WorkerBans` register eight events inside their `install()`; eight
   features add their own chat filters, action filters and packet handlers
   there. Lifting the events into the plugin is possible line for line, but
   five tests arm a feature by calling `install()`, and `NoContestTest`
   relies on the events `WorkerBans.install()` registers. Recommended:
   leave them, and let the plugin's `init` read as the ordered list of
   `install()` calls. **Decided by the owner: features keep their
   `install()`; rule 5 in `docs/CODE_RULES.md` was reworded to say so.**
3. **Two settings nothing reads.** `rules.unitBuildSpeedMultiplier` is
   loaded, saved, printed by `oregen` and copied into every match server;
   `Rules` sets unit build speed to a fixed 1.0 (GAMEPLAY.md says the
   setting applies). `rules.bannedBlocks` is written into every match
   server's file and read by nothing. The restructure keeps both keys and
   changes nothing. Whether they get wired up or dropped is a gameplay
   decision for afterwards; step 6 writes down what the code does.
4. **Switching a port's chat mirror off does not survive a restart**
   (`chatlog <port> off`, and the ports under `chatlog off`; read from the
   code, not tried on a server): the port's key stays in the properties
   file and is read back at the next start. The restructure keeps this. A
   fix is a separate change.
5. **The Nerf patch clean-up in `WorkerFolder`** (kept by step 1b) is the
   last code that names Nerf. It is needed as long as one match-server
   folder on the live server can still hold `extinction-nerf.hjson`. It may
   go once the owner has looked into `duel-workers/duel-*/config/patches`
   and `.../config/assets/patches` on the server and found no such file, or
   deleted them. Until the owner says so, it stays.
6. **One sentence in `CLAUDE.md`** still describes a Pure worker ("A Pure
   worker hosts a real map from `config/maps` with generation off instead of
   the generated hex map."). After step 1b it is wrong. `CLAUDE.md` is the
   project's instruction file: the Chef plans no change to it and the Coder
   makes none. The session the owner talks to removes the sentence with the
   owner's word - in the step 1b commit, or in step 6 with the other docs.
7. **`Config` reads and writes its file in two halves** (kept by step 4b,
   see "Two halves, and why both stay"). The strict half - walls, water,
   ores, unit build speed, the chat mirror's channels, banned blocks - does
   not do what its log line says. After "Keeping defaults" it holds what it
   read before the bad value and defaults for the rest. The chat mirror's
   channels are read last, so one mistyped ore number leaves the mirror
   without channels for that run. Nothing is written at that start, but the
   next `chatlog` command writes the defaults over everything that was not
   read, and an empty hub channel with them. One load that falls back key
   by key and one save for all keys would be simpler and kinder. It changes
   what lies on disk in three cases: after a bad value; after an edit by
   hand while the server runs (today an edited ore value survives every
   save but a `chatlog` command); and, on Java 17, possibly the order of
   the lines when a key is new. The restructure keeps the two halves. A
   change of its own afterwards, if the owner wants it.

## Cleanup the owner raised

Not part of the steps above. Nothing here starts until the owner says so.

1. **`tests/` in the repo.** The owner asks why the tests are public and would
   rather keep them out of the repo. Facts: 21 files, 2,373 lines (18 files,
   about 1,570 lines after step 1b), nothing secret in them, not in the jar; every one reaches into non-public parts of
   its subject, so each restructure step has to drag them along. They are one
   of the four checks of this restructure and stay until it is merged.
   **Decided by the owner: keep them in the repo and thin them out** - keep
   the tests that check what a player or an admin would notice, drop the ones
   that only mirror how a class is built.
2. **GitHub builds with its own Gradle.** `.github/workflows/build.yml`
   installs Gradle 8.7; the wrapper says 9.4.1. One jar, two tools. Clean: the
   workflow runs `./gradlew jar`.
3. **Stale branches.** `ban-reasons` (local and on GitHub) has the same content
   as its squash commit on `main`. `pr/4` (local only) holds one commit that
   `main` later solved differently.
4. **`.claude/settings.json`** allows a command that points at the Gradle in
   `.tools/`.
5. **Clutter on the owner's machine, not in the repo:** `bin/` (165 MB, an IDE
   output folder that copied the project into itself), `.tools/` (145 MB, a
   second Gradle), `.github/modernize/`.
