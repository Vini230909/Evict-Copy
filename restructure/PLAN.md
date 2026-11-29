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

`restructure/verify.sh` — build, then these comparisons against the frozen
`-before` lists (written when the restructure began, written anew once after
step 1b):

| Check | What it shows |
|---|---|
| Texts and numbers | Every string and number in the code is still there, exactly as often (`inventory-before.txt`). Moved code passes; lost or doubled code does not. |
| Tests | The scripts in `tests/`: eleven before step 1b, nine after it. |
| Real servers | A real dedicated server boots with the plugin as the hub, and a second one as a match server from a handshake file. |
| Commands and map | The hub lists the same commands (89 before step 1b, 88 after it) and builds the same map from a fixed seed; the match server builds that map on world load; a server without the plugin receives it intact (`smoke-before.txt`: five lines for the maps, two for the order in which the commands are registered - the order `help` prints - then the commands sorted). It also puts a leftover Nerf patch file into the match-server folder and checks that the clean-up deletes it and no patch is loaded. Game version v157.4 only. From step 4f-0 on: what start-up leaves behind on the hub and on the match server - the plugin's parts in the order they are built, the menu numbers, the chat filters, action filters and command gates in order, who answers which packet, the listeners of each event (step 4f, "What proves it": 78 more lines, each beginning `hub: ` or `match server: `). |
| Settings file | From step 4b on: the jar from before step 4b and the jar of now read and write `config/evict-map-generator.properties` alike, eleven cases (`tests/config-file/compare.ps1`). |
| Maps | From step 4d on: the hub builds the map from many seeds, with default and with changed walls, water and ores, on two world sizes (`restructure/maps.ps1`, frozen in `restructure/maps-before.txt` from the state before step 4d). What it must cover is listed in step 4d, "The map check". |
| Round | From step 4e on: the jar from before step 4e and the jar of now start up and play the same scripted rounds alike - what the plugin logs at start-up, joins, captures, a team out, surrender, invites, pauses, the early end, victory, Extinction, the next round - on the hub and on a match server, six scenes (`tests/round/compare.ps1`). What it covers and what it cannot see is listed in step 4e, "Proving a round". |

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
| 4c | `players/PlayerDataManager` cut: database, playtime, stored players, ladder, match history | done |
| 4d | The two generators cut: layout, walls, liquids, ores | done |
| 4e-1 | `round/TeamManager` cut, first half: the hexes to `HexGrid`, the round's clock to `RoundTime`; the round proof | done |
| 4e-2 | `round/TeamManager` cut, second half: `Elimination`, `RoundEnd`, `InviteManager`, the capture switch to `CoreCapture` | done |
| 4f-0 | A check, no code of the plugin: what start-up leaves behind joins the server check (`order.txt`), and `smoke-before.txt` is frozen again from the jar of 4e-2 | done |
| 4f | `EvictMapPlugin`, last: eight pieces to the six files they belong to; the start-up order stays | done |
| 5a | Names and comments, first: the checks learn the second names; the rename list and the code comparison are built. No code of the plugin | done |
| 5b | The renames: 13 files and 61 names, applied from the list; `plugin.json` names the new main class | done |
| 5c | Dead weight in the code: imports that do nothing, names written out in full, two methods nobody calls | done |
| 5d | Comments: a first sentence for every file, what is no longer true, what is longer than rule 6 allows | done |
| 6 | Docs, two commits: 6a the spec `GAMEPLAY.md` true to the tree; 6b what the owner reads first - a short `README.md`, `CLAUDE.md`, a new `CONTRIBUTING.md`, the code rules | done |
| 7 | The end: 7a version 1.16.0 and the last word of every check (a commit); 7b the owner plays the jar on the server; 7c the restructure's tools leave (a commit); 7d push and pull request | planned, see "Step 7" |

One commit per row: each of 4a to 4f is planned, built, reviewed and
committed on its own; 4e is two rows. 4f-0 touches nothing under `src/`
and is committed before the Coder of 4f starts: a `-before` list is frozen
from a jar anyone can build again from a commit.

Step 5 is four rows, 5a to 5d, each planned in "Step 5" and committed on
its own; 5a touches nothing under `src/`.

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

## Step 4d - the generators

`map/EvictTerrainGenerator.java` (1510 lines) and `map/ResourceGenerator.java`
(990 lines) are cut along their topics: six files, four of them new. One
commit. The same seed gives the same map, tile for tile, on the hub and on a
match server: no line that draws a random number, reads the noise or writes
a tile is rewritten, and none changes its place in the order. No caller
changes - the plugin, `commands/Console` and `map/EvictRuntimeState` are not
touched, so nothing of step 4c is. Both `-before` lists and the map list
stay as they are. 97 files become 101.

| Old file | Topic | Goes to |
|---|---|---|
| `EvictTerrainGenerator` | the hex grid; which hexes are filled; wall, thin wall, open or passage between two neighbours; the repair that keeps every hex reachable; where the hexes sit on a world; what the round is told about each hex | new `map/Layout`, about 750 lines |
| | the layout turned into wall tiles: every tile's zone, one template per pair of neighbours, doorways | new `map/Walls`, about 500 |
| | the run: size check, tiles written, resources, cores, sync to clients, the result; the status lines of console `oregen` | stays, about 330 |
| `ResourceGenerator` | water and tar patches | new `map/Liquids`, about 290 |
| | the six ore fields, and the few tiles every hex is guaranteed | new `map/Ores`, about 370 |
| | the order of the passes, the noise, what both kinds of patch growth share, the count | stays, about 330 |

Line numbers are `HEAD`'s: the two files are the same in the commit of step
4b and after step 4c, which touches neither (looked at again with step 4c
built: `map/` and `tests/config-file/` unchanged, the plugin calls the
generator as before). "Unchanged" means character for character. A comment block, a banner
(`// ----`) or an annotation moves with the piece under it. **In every file
the moved pieces stand in the old file's order** - the Reviewer's second
comparison depends on it. No method, constant or type is renamed; no `Log.`
call is touched; no collection changes its kind; nothing is tidied. Order
of work: `Layout`, `Walls`, the run, build; `Liquids`, `Ores`,
`ResourceGenerator`, build; `tests/config-file/Probe.java`; then
`restructure/verify.sh`. Nothing under `restructure/` or `docs/` is touched.

### One correction of the outline

The outline left "the hex list handed to the round" in the run.
`startHexSlots`, `filledHexSlots` and `protectedStartSides` go to `Layout`:
they read `Cell` and `Point` component by component and ask the grid for
neighbours. In `Layout` they move unchanged; in the run every one of their
lines would be rewritten, and no tile shows a slip in them. The run still
builds the `GeneratedRound`.

### The only rewrites, and why

Everything else is moved text.

| Rewrite | Why it cannot be avoided | Can it change the map |
|---|---|---|
| A record's component read from another file gets brackets: `center.x` becomes `center.x()` | A record's fields are private; only the file the record stands in may read them without the brackets. The records stay records (see "Hash order") | No: the bracket form returns the field. The compiler refuses every place that is missed |
| A helper or constant of another file is named with its file: `sample(` becomes `ResourceGenerator.sample(` | It stands in another file now | No |
| `private` goes where another file calls or reads; `static` comes where a method is called without an object | `Walls` has no object. `Layout` is asked for the map size before a layout exists | No: neither class has a field a method could read, but the four of `Layout` that are set once, last, in its constructor |

### Every piece of `EvictTerrainGenerator`

| Lines | Piece | Goes to | Changed |
|---|---|---|---|
| 1-31 | `package`, imports | each file gets the imports it needs, listed under "The files afterwards" | - |
| 32-37, 1510 | class comment, class line, last brace | stays | - |
| 39-47 | banner "Geometry measured ...", `SHORT_ROW_COLS`, `LONG_ROW_COLS`, `ROWS`, `OUTER_RADIUS` | `Layout`; line 47 a second time in `Walls` | the four lose `private` in `Layout` |
| 49-57 | `HORIZONTAL_DX`, `DIAGONAL_DX`, `DIAGONAL_DY`, their comments | `Layout` | `HORIZONTAL_DX` loses `private` |
| 59-62 | `PASSAGE_WIDTH`, its comment | `Walls` | loses `private` |
| 64 | `OUTER_BUFFER` | `Layout` | - |
| 66-90 | `INNER_POLYGON`, its comment | `Walls` | - |
| 92-114 | banner "Adjustable probabilities", `FILLED_HEX_*_CHANCE`, `CENTER_FILLED_HEX_BONUS`, `CENTER_BONUS_RADIUS`, `CENTER_BONUS_RADIUS_SQUARED`, `MIN_FILLED_HEXES`, `MAX_FILLED_HEXES`, `CHAIN_*` | `Layout` | lines 103, 104, 109, 110 lose `private` |
| 117-160 | `generate`: comment, the two checks, `worldWidth`, `worldHeight` | stays | 145, 146, 150, 152 |
| 161-182 | `generate`: the generator, `cells`, `filledCells`, `normalCells`, `edgeTypes` with one draw per edge, the repair | `Layout`, the body of its constructor | unchanged |
| 184-185 | `generate`: `centers` | stays | 185 |
| 187-193 | `generate`: `zones`, `walls`, `applyConnectionTemplates` | `Walls.build`, its body | unchanged |
| 194-221 | `generate`: tiles written, resources, cores, darkness, sync, the result | stays | 199, 202, 214-218 |
| 223-268 | `logStatus` | stays | fifteen lines, see below |
| 270-278 | record `GeneratedRound` | stays | - |
| 280-343 | `createZoneMap`, `createWallMap` | `Walls` | `static`; brackets |
| 345-474 | `applyConnectionTemplates`, `buildOwnedEdgeMasks` | `Walls` | `static`; brackets |
| 476-628 | `applyOneTileThinWallTemplate`, `applyPassageTemplate`, `rasterizeOneTileLine`, `deterministicRound`, `edgeComparator` | `Walls` | `static`; brackets |
| 631-724 | `applyTerrainToWorld`, `recomputeStaticDarkness`, `syncGeneratedWorld`, `positions`, `shouldSyncBlockPosition` | stays | unchanged |
| 726-763 | `resourceCenters`, `placeNucleusCores` | stays | 734, 751, 756, 760 |
| 765-822 | `startHexSlots`, `filledHexSlots` with its comment, `protectedStartSides` | `Layout` | 765 and 798 lose `private` |
| 824-852 | `rawGridCenter`, `centreFilledHexBonus` | `Layout` | - |
| 854-1071 | `chooseFilledCells`, `tryAddFilledCell`, `isExtinctionFinalCell`, `gridDistance`, `graphIsConnected` | `Layout` | - |
| 1073-1174 | `ensureTraversableConnectivity`, `traversableComponents`, `isTraversable` | `Layout` | - |
| 1176-1247 | `uniqueEdges`, `chooseTraversableEdgeType`, `chooseEdgeType`, `fullWallChance`, `smallWallChance`, `openChance`, `passageChance` | `Layout` | - |
| 1249-1303 | `translatedCenters`, `minimumWorldWidth`, `minimumWorldHeight` | `Layout` | 1249 loses `private`; 1279 and 1292 gain `static` |
| 1305-1384 | `colsForRow`, `allCells`, `neighbourSlots`, `neighbors`, `validCell`, `borderDistance`, `rawCenter` | `Layout` | 1305, 1309, 1379 gain `static` |
| 1386-1451 | `pointInsideTranslatedInnerPolygon`, `pointOnSegment`, `supportDistance`, `squaredDistance` | `Walls` | `static`; brackets |
| 1453-1466 | `horizontalGreyBandWidth` | `Walls` | `static`; 1463, 1465 |
| 1468-1470 | `percent` | stays | - |
| 1472-1477 | enum `EdgeType` | `Layout` | loses `private` |
| 1479-1480 | record `BlockSyncKey` | stays | - |
| 1482-1489 | records `Cell`, `CellStep`, `Point` | `Layout` | `Cell` and `Point` lose `private` |
| 1491-1495 | records `TilePoint`, `EdgeOwnership` | `Walls` | - |
| 1497-1508 | record `Edge` with `of` | `Layout` | the record loses `private`; `of` keeps it |

"`static`" in the last column: every method of the row gains the word -
all fourteen that land in `Walls`. "Brackets": the lines are in the list
further down. In `Layout` five methods gain `static` and no line gets
brackets.

### Every piece of `ResourceGenerator`

| Lines | Piece | Goes to | Changed |
|---|---|---|---|
| 1-18 | `package`, imports | each file gets the imports it needs | - |
| 19-31, 990 | class comment, class line, last brace | stays | - |
| 33-37 | banner "Independent seed stream", `RESOURCE_SEED_XOR` | stays | - |
| 39-54 | banner "Placement masks", `ORE_MAX_RADIUS`, `GUARANTEE_ORE_RADIUS`, `ORE_CORE_SAFE_RADIUS`, each with its `_SQUARED` | `Ores` | - |
| 56-62 | `LIQUID_MAX_RADIUS`, `LIQUID_CORE_SAFE_RADIUS`, each with its `_SQUARED` | `Liquids` | - |
| 64-124 | banner "Global warped-noise presets", the two comment blocks, `createOrePresets`, `orePreset` | `Ores` | 82 loses `private` |
| 126-130 | `WATER_PRESET`, `TAR_PRESET` | `Liquids` | - |
| 132-159 | banner "Liquid patch tuning", `RARE_LIQUID_PATCH_CHANCE`, `WATER_PATCH_LOCAL_RADIUS_PADDING`, `TAR_PATCH_CHANCE_PER_HEX`, the four `TAR_*_PATCH_*_SIZE`, `TAR_PATCH_LOCAL_RADIUS` | `Liquids` | - |
| 161-172 | banner "Tiny fairness corrections", `MIN_ORE_TILES_PER_HEX`, `ORE_FALLBACK_MIN_SIZE`, `ORE_FALLBACK_MAX_SIZE`, `ORE_FALLBACK_MAX_LOCAL_RADIUS` | `Ores` | - |
| 174-181 | `DIRECTIONS_8`, the private constructor | stays | - |
| 183-230 | `generate`, `presetDescription` | stays | 190, 198, 205, 209, 212 |
| 232-407 | banner "Global noise generation", `generateWaterPatches`, `waterPatchAttemptsForHex`, `chooseWaterPatchSize`, `waterPatchLocalRadius`, `generateTarPatches`, `chooseTarPatchSize`, `bestLiquidPatchStart` | `Liquids` | 236 and 321 lose `private`; seven lines |
| 409-435 | `generateOreNoise` | `Ores` | 409 loses `private`; 430, 431 |
| 437-574 | banner "Ore guarantees ...", `ensureEveryHexHasEveryOre`, `countOreTiles`, `bestOreFallbackStart` | `Ores` | 441 loses `private`; eleven lines |
| 576-578 | banner "Noise-guided fallback patch growth" | stays, above `candidateQueue` | - |
| 580-624 | `growFloorPatch` | `Liquids` | seven lines |
| 626-669 | `growOrePatch` | `Ores` | eight lines |
| 671-706 | `candidateQueue`, `candidate`, `enqueueNeighbours` | stays | 671, 678, 689 lose `private` |
| 708-740 | banner "Placement masks", `insideOreMask`, `canCarryOreOverlay`, `insideGuaranteeOreMaskForCenter` | `Ores` | 736 |
| 742-752 | `insideLiquidMaskForCenter` | `Liquids` | 748 |
| 754-762 | `insideLocalRadius` | stays | 755 loses `private` |
| 764-780 | `closestCenterDistanceSquared` | `Ores` | 772 |
| 782-844 | banner "Warped global noise", `passesThreshold`, `sample` | stays | 786 and 808 lose `private` |
| 846-848 | `foldSeed` | stays | - |
| 850-868 | `inclusiveRandom`, `squaredDistance` | stays | 850 and 858 lose `private` |
| 870-932 | banner "Reporting", `summarizeWorld` | stays | - |
| 934-963 | records `HexCenter`, `Summary` | stays | - |
| 965-983 | records `NoisePreset`, `TilePoint`, `Candidate` | stays | 965, 979, 982 lose `private` |
| 985-989 | class `CorrectionCounter` | stays | the class (985) and its three fields (986-988) lose `private` |

`passesThreshold` stays beside `sample` although only `Ores` calls it: its
richness lines are multiplied by 0 for every ore, so no map would show a
slip in them. They are not touched.

### The files afterwards

A comment that starts with `// lines` stands for those lines of the old
file and is not typed; every other comment is typed as it stands. The four
new classes have no access word: only `map/` uses them.

**`Layout`** - imports: `Extinction.Config`; `Extinction.round.HexGrid`,
`Extinction.round.HexGrid.HexSlot`; `java.util.ArrayDeque`, `ArrayList`,
`Collections`, `Deque`, `HashMap`, `HashSet`, `LinkedHashMap`, `List`, `Map`,
`Random`, `Set`.

```java
// One rolled layout: the hex grid, which hexes are filled, and what stands between two neighbours - wall, thin wall, open or passage.
package Extinction.map;

final class Layout {

    // lines 39-57, 64, 92-114: the grid's measures and the chances

    // What one roll decided. normalCells keeps the grid's order, row by row: it is the order of the round's
    // hex list, of the cores and of the resource passes.
    final Set<Cell> filledCells;
    final List<Cell> normalCells;
    final Map<Edge, EdgeType> edgeTypes;
    final Set<Edge> repairedConnectivityEdges;

    // Every draw of the layout comes from the one generator made here, in this order: the filled hexes, one
    // draw per pair of neighbours, the repair.
    Layout(long seed) {
        // lines 161-182, unchanged

        this.filledCells = filledCells;
        this.normalCells = normalCells;
        this.edgeTypes = edgeTypes;
        this.repairedConnectivityEdges = repairedConnectivityEdges;
    }

    // lines 765-822: startHexSlots, filledHexSlots, protectedStartSides
    // lines 824-1384: rawGridCenter to rawCenter
    // lines 1472-1477: EdgeType

    // Cell and Edge stay records with exactly these components in this order: two hash sets are walked in the
    // order of their hash, and that order decides which hex starts a chain and which wall gets which draw.
    // lines 1482-1489: Cell, CellStep, Point
    // lines 1497-1508: Edge
}
```

The locals of lines 161-182 carry the names of the four fields; that is
legal, and the four `this.` lines hand them over. `cells` and `random` stay
locals.

**`Walls`** - imports: `Extinction.map.Layout.Cell`, `.Edge`, `.EdgeType`,
`.Point`; `Extinction.round.HexGrid`; `java.util.ArrayList`, `Collections`,
`Comparator`, `HashMap`, `LinkedHashMap`, `LinkedHashSet`, `List`, `Map`, `Set`.

```java
// The layout turned into wall tiles: every tile's zone, then one template per pair of neighbouring hexes.
package Extinction.map;

final class Walls {

    private static final int OUTER_RADIUS = HexGrid.HEX_RADIUS;

    // lines 59-62: PASSAGE_WIDTH
    // lines 66-90: INNER_POLYGON

    private Walls() {
    }

    // The wall map of one layout: true where a tile is wall.
    static boolean[][] build(
            int worldWidth,
            int worldHeight,
            Map<Cell, Point> centers,
            List<Cell> normalCells,
            Map<Edge, EdgeType> edgeTypes
    ) {
        // lines 187-193, unchanged

        return walls;
    }

    // lines 280-628: createZoneMap to edgeComparator
    // lines 1386-1466: pointInsideTranslatedInnerPolygon to horizontalGreyBandWidth
    // lines 1491-1495: TilePoint, EdgeOwnership
}
```

**The run, `EvictTerrainGenerator`** - new imports:
`Extinction.map.Layout.Cell`, `Extinction.map.Layout.Point`. Imports that
go: `Extinction.round.HexGrid`, `java.util.ArrayDeque`, `Collections`,
`Comparator`, `Deque`, `HashMap`, `HashSet`, `LinkedHashSet`, `Random`,
`Set`. Lines 161-194 become:

```java
        Layout layout = new Layout(seed);

        Map<Cell, Point> centers =
                layout.translatedCenters(worldWidth, worldHeight);

        boolean[][] walls =
                Walls.build(worldWidth, worldHeight, centers, layout.normalCells, layout.edgeTypes);

        applyTerrainToWorld(walls);
```

**`ResourceGenerator`** - imports that go: `Extinction.round.HexGrid`,
`java.util.HashSet`. Nothing new but the five names in `generate`.

**`Liquids`** - imports: `Extinction.Config`;
`Extinction.map.ResourceGenerator.Candidate`, `.CorrectionCounter`,
`.HexCenter`, `.NoisePreset`, `.TilePoint`; `mindustry.Vars`,
`mindustry.content.Blocks`, `mindustry.world.Block`, `mindustry.world.Tile`;
`java.util.HashSet`, `List`, `PriorityQueue`, `Random`, `Set`.

```java
// Water and tar: bounded patches, each grown from the best noise spot of a hex.
package Extinction.map;

final class Liquids {

    // lines 56-62: the liquid radii
    // lines 126-159: WATER_PRESET, TAR_PRESET, the patch tuning

    private Liquids() {
    }

    // lines 232-407: generateWaterPatches to bestLiquidPatchStart
    // lines 580-624: growFloorPatch
    // lines 742-752: insideLiquidMaskForCenter
}
```

**`Ores`** - imports: those of `Liquids`, and `Extinction.round.HexGrid`.

```java
// The six ores: one noise field each over the whole map, then the few tiles every hex is guaranteed.
package Extinction.map;

final class Ores {

    // lines 39-54: the ore radii
    // lines 64-124: createOrePresets, orePreset
    // lines 161-172: the guarantee's numbers

    private Ores() {
    }

    // lines 409-574: generateOreNoise to bestOreFallbackStart
    // lines 626-669: growOrePatch
    // lines 708-740: insideOreMask, canCarryOreOverlay, insideGuaranteeOreMaskForCenter
    // lines 764-780: closestCenterDistanceSquared
}
```

### The lines of the moved text that change - the whole list

Lines that only lose `private` or gain `static` are in the two tables
above and not repeated. Everything else arrives unchanged.

| Lands in | Old lines | Was | Becomes |
|---|---|---|---|
| the run | 145, 146, 150, 152 | `minimumWorldWidth()`, `minimumWorldHeight()` | `Layout.minimumWorldWidth()`, `Layout.minimumWorldHeight()` |
| | 161-182 | the block | `Layout layout = new Layout(seed);` |
| | 185 | `translatedCenters(worldWidth, worldHeight);` | `layout.translatedCenters(worldWidth, worldHeight);` |
| | 187-193 | three statements | `boolean[][] walls =` and `Walls.build(worldWidth, worldHeight, centers, layout.normalCells, layout.edgeTypes);` |
| | 199, 202 | `normalCells` | `layout.normalCells` |
| | 214, 215 | `startHexSlots(centers, normalCells, filledCells),`, `filledHexSlots(centers, filledCells),` | `layout.startHexSlots(centers, layout.normalCells, layout.filledCells),`, `layout.filledHexSlots(centers, layout.filledCells),` |
| | 216-218 | `normalCells.size(),`, `filledCells.size(),`, `repairedConnectivityEdges.size(),` | `layout.` before each |
| | 226-228 | `ROWS,`, `SHORT_ROW_COLS,`, `LONG_ROW_COLS` | `Layout.` before each |
| | 233, 234 | `minimumWorldWidth(),`, `minimumWorldHeight()` | `Layout.` before each |
| | 239-242 | `OUTER_RADIUS,`, `OUTER_RADIUS * 2 + 1,`, `HORIZONTAL_DX,`, `HORIZONTAL_DX + 1` | `Layout.` before each |
| | 247, 248 | `horizontalGreyBandWidth(),`, `PASSAGE_WIDTH` | `Walls.` before each |
| | 253-256 | `MIN_FILLED_HEXES,`, `MAX_FILLED_HEXES,`, `percent(CENTER_FILLED_HEX_BONUS),`, `CENTER_BONUS_RADIUS` | `Layout.` before each name |
| | 734, 751, 756, 760 | `center.x`, `center.y` | `center.x()`, `center.y()` |
| `Walls` | 294-297, 301, 302, 1387, 1388 | `center.x`, `center.y` | with brackets |
| | 405, 406, 496, 497, 552, 553 | `edge.a`, `edge.b` | `edge.a()`, `edge.b()` |
| | 408, 409, 417, 418, 441, 444, 499, 500, 506, 507, 555, 556, 562, 563 | `a.x`, `a.y`, `b.x`, `b.y` | with brackets |
| | 624-627 | `edge.a.row`, `edge.a.col`, `edge.b.row`, `edge.b.col` | `edge.a().row()`, `edge.a().col()`, `edge.b().row()`, `edge.b().col()` |
| | 1396, 1400, 1404-1406 | `previous.x`, `previous.y`, `current.x`, `current.y` | with brackets |
| | 1441 | `point.x * directionX + point.y * directionY` | `point.x() * directionX + point.y() * directionY` |
| | 1463, 1465 | `HORIZONTAL_DX` | `Layout.HORIZONTAL_DX` |
| `ResourceGenerator` | 190 | `createOrePresets()` | `Ores.createOrePresets()` |
| | 198, 205 | `generateWaterPatches(`, `generateTarPatches(` | `Liquids.` before each |
| | 209, 212 | `generateOreNoise(`, `ensureEveryHexHasEveryOre(` | `Ores.` before each |
| `Liquids` | 364, 365 | `inclusiveRandom(random, ResourceGenerator.TAR_..., ResourceGenerator.TAR_...)` | `ResourceGenerator.inclusiveRandom(random, TAR_..., TAR_...)` - the four constant names keep their place |
| | 377, 378, 382, 383 | `center.y`, `center.x` | with brackets |
| | 397 | `sample(` | `ResourceGenerator.sample(` |
| | 589, 593, 601, 620 | `candidateQueue()`, `candidate(`, `insideLocalRadius(`, `enqueueNeighbours(` | `ResourceGenerator.` before each |
| | 597 | `queue.remove().point;` | `queue.remove().point();` |
| | 606, 612 | `point.x, point.y` | `point.x(), point.y()` |
| | 748 | `squaredDistance(x, y, center.x, center.y)` | `ResourceGenerator.squaredDistance(x, y, center.x(), center.y())` |
| `Ores` | 430 | `passesThreshold(` | `ResourceGenerator.passesThreshold(` |
| | 431, 450, 662 | `preset.block` | `preset.block()` |
| | 478 | `inclusiveRandom(` | `ResourceGenerator.inclusiveRandom(` |
| | 508, 509, 513, 514, 542, 543, 547, 548 | `center.y`, `center.x` | with brackets |
| | 564 | `sample(` | `ResourceGenerator.sample(` |
| | 634, 638, 646, 665 | `candidateQueue()`, `candidate(`, `insideLocalRadius(`, `enqueueNeighbours(` | `ResourceGenerator.` before each |
| | 642 | `queue.remove().point;` | `queue.remove().point();` |
| | 651, 657 | `point.x, point.y` | `point.x(), point.y()` |
| | 736, 772 | `squaredDistance(x, y, center.x, center.y)` | `ResourceGenerator.squaredDistance(x, y, center.x(), center.y())` |

Not in the list on purpose, in `Walls`: lines 371, 377, 489, 515, 541, 566,
568 read `Walls`' own `TilePoint`, lines 457-460 and 470 its own
`EdgeOwnership`; they keep the form without brackets. The compiler has the
last word on which line needs them.

### The random numbers

Three sources, each made once per generation from the seed. `Mathf.random`
and `Math.random` are used nowhere in `map/`.

| Source | Made at | Handed to |
|---|---|---|
| A, the layout's generator: `new Random(seed)` | old line 161: today the first statement after the size check, afterwards the first statement of `new Layout(seed)`, which is the first statement after the size check | `chooseFilledCells`, `chooseEdgeType`, `ensureTraversableConnectivity`. It never leaves `Layout` |
| B, the resources' generator: `new Random(mapSeed ^ 0x464149522d455649L)` | line 188 of `ResourceGenerator.generate`, unchanged | `Liquids.generateWaterPatches`, `Liquids.generateTarPatches`, `Ores.ensureEveryHexHasEveryOre` - the same object to all three, in this order |
| C, the noise seed: the number `foldSeed(mapSeed ^ RESOURCE_SEED_XOR)` | line 187, unchanged | every pass, as a number. `Simplex.noise2d` is a pure function of it; there is no noise object |

Every place that draws, in the order it is reached:

| # | From | Old line | Draw | When | Lands in |
|---|---|---|---|---|---|
| 1 | A | 862 | `Collections.shuffle` of the 67 hexes | always | `Layout` |
| 2 | A | 875 | `nextDouble`, once per hex in the shuffled order - also for the seven centre hexes that are never filled | always | `Layout` |
| 3 | A | 887 | `Collections.shuffle` of the filled border hexes, collected in the hash order of `filled` | always | `Layout` |
| 4 | A | 890 | `nextDouble`, once per filled border hex: does a chain start | always | `Layout` |
| 5 | A | 908, 910 | per chain step: `Collections.shuffle` of the inward neighbours, then `nextDouble` unless there is none | a chain started | `Layout` |
| 6 | A | 937 | `Collections.shuffle` of the 67 hexes | fewer than six are filled | `Layout` |
| 7 | A | 1211 | `nextDouble`, once per pair of neighbours, in the hash order of the edge set (lines 177-179) | always | `Layout` |
| 8 | A | 1117, 1205 | per repair: `nextInt` picks the edge, then `nextDouble` picks open or passage - not drawn when both are set to 0 | the rolled edges leave groups apart | `Layout` |
| 9 | B | 296 | `nextDouble`, once per hex | `water.patchAttemptsPerHex` is not whole | `Liquids` |
| 10 | B | 308 | `nextDouble`, once per try that found a start | always | `Liquids` |
| 11 | B | 328 | `nextDouble`, once per hex: tar or not | always | `Liquids` |
| 12 | B | 361, 855 | `nextDouble`: rare size or not; then `nextInt` in `inclusiveRandom` | the hex got tar | `Liquids`; line 855 stays in `ResourceGenerator` |
| 13 | B | 855 | `nextInt` in `inclusiveRandom`, per hex and ore | the hex has fewer than 3 tiles of that ore | called from `Ores` (old line 478) |

Hexes are walked in the order of `normalCells` everywhere: the grid's
order, row by row, without the filled ones. Ores: copper, lead, coal,
titanium, thorium, scrap (lines 96-103).

### Hash order

| Collection | Old line | Walked at | Its order decides |
|---|---|---|---|
| `HashSet<Cell> filled` | 859 | 881 | the order of the border hexes before draw 3: which hex starts a chain |
| the same set, as `filledCells` | - | 804 | the order of the filled hexes at the end of the round's hex list |
| `HashSet<Edge>` of `uniqueEdges` | 1178 | 177 | which pair of neighbours gets which draw 7; the order of `edgeTypes`, and with it which edge draw 8 picks |
| `HashMap<TilePoint, EdgeOwnership> ownerByTile` | 400 | 469 | the order of the tiles inside one edge's mask. Reaches no tile: three templates set each tile on its own, the thin wall takes only the smallest and the largest value |
| `componentByCell.values()` | 1143 | 1092 | nothing: only the largest value is taken |

Never walked, only asked: `proposed`, both `visited`, both `cellSet`,
`traversableNeighbours`, `centers`, `repairedEdges`, and in the resources
`queued` and `placed`. In the order things were put in: `edgeTypes`,
`tilesByEdge`, the masks, `line`, the three maps of the sync. The
`PriorityQueue` of patch growth is ordered by noise; equal noise is settled
by the order of `DIRECTIONS_8`. No `ObjectMap` or `ObjectSet` in `map/`.

| Record | Components | Hash | Used as a key |
|---|---|---|---|
| `Cell` | `int col, int row` | `31 * col + row` | yes |
| `Edge` | `Cell a, Cell b` | `31 * hash(a) + hash(b)` | yes |
| `TilePoint` (both files) | `int x, int y` | `31 * x + y` | yes |
| `Point`, `HexCenter` | `int x, int y` | `31 * x + y` | no |
| `BlockSyncKey` | `Block block, Team team` | from two objects' own hash, another number in every run | only in a map kept in the order things were put in; stays in the run, untouched |
| `CellStep`, `EdgeOwnership`, `Candidate`, `NoisePreset` | - | - | no |

A record's hash is worked out from the values of its components and from
nothing else: not its name, not the class it stands in, not the package.
Asked on a running server (the jar of step 4b, Java 17): `Cell(3, 4)`,
`Point(3, 4)`, both `TilePoint(3, 4)` and `HexCenter(3, 4)` all give 97,
`Edge(Cell(3, 4), Cell(4, 4))` gives 3135. So moving `Cell` and `Edge` to
`Layout` changes no order. What would: another order of the components, a
further component, a `hashCode` of its own, or a class in place of the
record. `EdgeType` is an enum, and an enum's hash differs from run to run -
it is only ever a value, never a key and never a component. A hash set's
order also depends on how it was made and filled; `new HashSet<>()` and the
loops that fill the two sets are inside moved text.

### Who holds what

Neither old class has a field that changes; nothing is kept from one
generation to the next, before or after.

| Thing | Made | Held by | Who gets it |
|---|---|---|---|
| generator A | first line of `new Layout(seed)` | a local of the constructor | the three methods above |
| `cells`, the 67 | the constructor | a local | `chooseFilledCells`, `rawGridCenter` |
| `filledCells`, `normalCells`, `edgeTypes`, `repairedConnectivityEdges` | the constructor, in this order | four fields of the `Layout`, set once; the `Layout` is a local of `generate` | the run reads them. `edgeTypes` is handed to `Walls.build` after the repair has rewritten entries in it - the same map object |
| `centers` | `generate`, once, after the layout | a local of `generate` | `Walls.build`, `resourceCenters`, `placeNucleusCores`, `startHexSlots`, `filledHexSlots` - one map for all |
| `zones`, `walls` | `Walls.build` | locals; `walls` is returned | `applyTerrainToWorld` |
| C, B, `corrections`, `orePresets` | `ResourceGenerator.generate`, lines 187-190, in this order | locals | water: C, B, counter. Tar: the same three. Ore noise: C and one preset, six times. Guarantee: C, B, counter, presets |
| `queue`, `queued`, `placed` | once per patch, in `growFloorPatch` or `growOrePatch` | locals | `ResourceGenerator.enqueueNeighbours` |
| the world | the game | `Vars.world` | the passes see each other's work only here. Order: walls, water, tar, six ores, guarantee, cores, darkness, sync |
| the hex list | the last statement of `generate` | `GeneratedRound` | the plugin, then `teamManager.beginRound` |

`CorrectionCounter` is one object per generation; `Liquids` and `Ores` add
to its fields, `summarizeWorld` reads them. Its numbers reach only the
`Done.` log line.

### Static state

Nothing static is ever written after it was made.

| Class | Holds | Made today | Made afterwards |
|---|---|---|---|
| the run | nothing left | - | - |
| `Layout` | whole numbers and chances the compiler copies in | - | - |
| `Walls` | `INNER_POLYGON`, twelve points | when the plugin object is built | at the first status of console `oregen` or the first generation. Numbers only |
| `ResourceGenerator` | `DIRECTIONS_8` | at the first `oregen` status or the first generation | the same |
| `Liquids` | `WATER_PRESET`, `TAR_PRESET`: each reads one field of `Blocks` | with `ResourceGenerator` | at the first generation. Both moments lie after the game has loaded its blocks, and nothing ever reads the block of these two presets: the floor is passed beside them (lines 275, 347) |
| `Ores` | whole numbers | - | - |

The ore presets are no static state: `createOrePresets` reads `Config` anew
at the start of every generation, before the water.

### Sync to clients, world indexes

| | Today | Afterwards |
|---|---|---|
| The sync | `syncGeneratedWorld` in the run: floors, ores, blocks, each kind grouped in the order of the tiles; one log line | the same lines in the same file, not touched |
| When | after cores and darkness, before the result is built; only when `syncToClients` is true - console `oregen gen` | the same |
| World load | `syncToClients` false: the line "Skipped per-tile client sync ..." | the same |
| World indexes | `refreshWorldIndexes()` in the plugin, right after `generate` returns | not part of this step; it moves in 4f |

### Callers

| Who | Calls | Changes |
|---|---|---|
| `EvictMapPlugin` | `new EvictTerrainGenerator()`; `terrainGenerator.generate(seed, syncToClients)`; reads the `GeneratedRound` | nothing |
| `commands/Console`, `map/EvictRuntimeState.showStatus` | hand on the generator; `terrain.logStatus()` | nothing |
| the run | `ResourceGenerator.generate(seed, resourceCenters(...))`, `ResourceGenerator.presetDescription()` | the argument reads `layout.normalCells` |
| the run | new: `new Layout(seed)`, `Walls.build(...)`, the only place for each | - |
| `ResourceGenerator.generate` | new: the five calls into `Liquids` and `Ores`, the only place for each | - |
| `tests/config-file/Probe.java` | reads the four wall chances by name | line 66, see below |

### Tests and docs

| File, line | Today | Afterwards |
|---|---|---|
| `tests/config-file/Probe.java` 66 | `Class.forName("Extinction.map.EvictTerrainGenerator")` | `Class.forName("Extinction.map.Layout")` |

The four chances move to `Layout` with `chooseEdgeType`; without this line
the settings check of `verify.sh` fails with a `NoSuchFieldException`. The
jar from before step 4b never reaches the line. No test in `tests/` names
a generator. No doc names one.

### Expected differences

None, in all three lists. `restructure/verify.sh` ends with VERIFIED and
`./check.sh` with GREEN, without a new hint.

- `inventory-before.txt`: every text and number of the two old files
  arrives once. The new lines hold no text and no number; the second
  `OUTER_RADIUS` line names `HexGrid.HEX_RADIUS`, no number.
- `smoke-before.txt`: no command is touched; the five map lines stand.
- The map list (`restructure/maps-before.txt`): every line stands.
- **Not in any list:** a failed generation prints `Generation failed.` with
  a stack trace; its `at ...` lines name the new classes.

### The map check

Built by the session the owner talks to, frozen from the state before this
step. Every set of settings and both world sizes were tried on the jar of
step 4b before this plan was written, and the seeds 1 to 250 with default
settings; the numbers below are from those runs. One server start per
list; about 36 maps, a little over a second each. The Coder starts only
when the frozen list holds these lists.

| List | World | Settings | Seeds |
|---|---|---|---|
| default | 1024x1024 | none | 1, 2, 3, 7, 15, 21, 42, 55, 79, 116, 174, 183, 206, 232, 123456789, 9876543210, -20261128 |
| unequal | 1024x1024 | walls 40 / 30 / 20 / 10; water 2.5 tries, 5 tiles, 40 % large, 12 tiles; all 24 ore numbers changed, no two ores alike | 1, 3, 42, 55, 20261128, 9876543210 |
| closed | 1024x1024 | walls 50 / 50 / 0 / 0; water 0.5 tries, 1 tile, 100 % large, 64 tiles; `ore.copper.threshold=0`, `ore.thorium.threshold=1` | 1, 3, 55 |
| open | 1024x1024 | walls 0 / 0 / 100 / 0; water 0 tries, 0 % large | 1, 3 |
| least | 617x611 | as unequal | 1, 3, 55 |
| too small | 616x611 | none | 1: the line `Base map is too small. Required: at least 617x611 tiles. Loaded: 616x611.` and no map |

Kept per map: the tile line as today; the hex list handed to the round
(`TeamManager.locationHexes` in its order: column, row, centre, protected
sides); the `Done.` line from `normalHexes=` to `oreFallbackRepairs=`; the
"Synced generated terrain ..." line. Kept per list: the seven status lines
of console `oregen`. In every list the first seed is built twice, by the
world load (`oregen seed` before `host`) and again last through `oregen
gen`: both give the same tile line, hex list and `Done.` numbers - nothing
is carried from one generation to the next, and both paths build the same
map.

| Branch | Runs when | Reached by |
|---|---|---|
| a hex is filled by its own chance; the seven centre hexes refused | every seed | every list |
| a chain from a filled border hex (draws 4, 5) | the seed: 22 % for every filled border hex, about every second map. Cannot be seen from outside | the default list: seventeen maps without one are not to be expected |
| fewer than six filled, topped up to six (draw 6) | the seed: 195 of the seeds 1 to 250 end at exactly six, most of them topped up. Which, cannot be seen from outside | 1, 2, 7, 42, 79, 174, all at exactly six |
| more than six filled | the seed | 15 (7), 3 (8), 21 (9), 183 (10), 116 (11) |
| twelve filled, the cap | 3 of 250 | 55, 206, 232 |
| the four kinds of edge, at chances that differ | walls | unequal: at 25 / 25 / 25 / 25 a mix-up of the four chances shows nowhere |
| a repair that draws its kind (draw 8) | groups apart: 247 of 250 default seeds | default (174: twenty repairs); unequal, 16 to 27 per map, open to passage 2 to 1 |
| nothing to repair | all connected | default 79; open |
| a repair that draws no kind | open and passage both 0 | closed only: 60 repairs for 61 hexes |
| each wall template | an edge of its kind | default, unequal |
| width and height in the right places | they differ | least |
| the size check, and its text | below 617x611 | too small; least stands exactly on the limit |
| water without the draw for a part of a try | a whole number | default |
| water with it (draw 9) | not whole | unequal, closed |
| no water | 0 | open |
| water patch normal or large (draw 10) | chance | default, unequal: both; closed: large only, 64 tiles |
| tar or none, normal or rare (draws 11, 12) | the seed | every list: 6 to 23 patches per default map |
| six ore fields, the later over the earlier | always | every list |
| guarantee on free tiles (draw 13) | an ore with fewer than 3 tiles in a hex | default: 6 to 32 per map. Unequal: none |
| guarantee written over another ore | no free tile in reach | closed only: copper covers everything, thorium has none; 61 to 65 repairs |

Not reached by any list, and no setting forces it: a second round of the
top-up, a patch that finds no start (lines 265, 334, 472), the two "could
not" errors (lines 962, 1112). All of it is moved text inside `Layout`,
`Liquids` and `Ores`; the Reviewer's second comparison covers it.
*Corrected after the review:* this plan also named here a thirteenth hex
refused by the cap (line 987) and a hex refused because filling it would
cut the map in two (line 1001). Both are reached - the first by default
seed 206, the second by default seed 123456789 (found by the Reviewer of
this step, who ran old against new on 10,500 further maps).

Not seen by any check: what `Call.setTileFloors`, `setTileOverlays` and
`setTileBlocks` send - no client is connected. Those lines are not
touched.

### What the Reviewer compares

Three comparisons. The words `private` and `static`, the brackets of a
component and the name of a file in front of a call are left out; with
that, every moved line is the old line.

```bash
mkdir -p build/verify
norm() { tr -d '\r' | sed -E 's/\b(public|private|static|final) //g; s/\.(x|y|a|b|col|row|point|block)\(\)/.\1/g; s/\b(ResourceGenerator|Layout|Walls|Liquids|Ores|layout)\.//g'; }
flat() { norm | sed -E 's/^[ \t]+//' | grep -vE '^$|^import |^package ' | LC_ALL=C sort; }
old() { git show HEAD:src/Extinction/map/$1.java; }

# 1 - nothing lost, nothing from nowhere
{ old EvictTerrainGenerator; old ResourceGenerator; } | flat > build/verify/4d-old.txt
cat src/Extinction/map/{EvictTerrainGenerator,Layout,Walls,ResourceGenerator,Liquids,Ores}.java | flat > build/verify/4d-new.txt
LC_ALL=C comm -23 build/verify/4d-old.txt build/verify/4d-new.txt
LC_ALL=C comm -13 build/verify/4d-old.txt build/verify/4d-new.txt

# 2 - every file is the old file's lines in the old file's order
for pair in EvictTerrainGenerator:EvictTerrainGenerator EvictTerrainGenerator:Layout EvictTerrainGenerator:Walls ResourceGenerator:ResourceGenerator ResourceGenerator:Liquids ResourceGenerator:Ores; do
    echo "== ${pair#*:}"
    diff <(old ${pair%:*} | norm) <(norm < src/Extinction/map/${pair#*:}.java) | grep '^>' | grep -vE '^> *$|^> *\}$|^> import '
done

# 3 - the body of the layout's constructor is lines 161-182
diff <(old EvictTerrainGenerator | sed -n '161,182p' | tr -d '\r') <(sed -n '/^    Layout(long seed) {/,/^        this\.filledCells/p' src/Extinction/map/Layout.java | sed '1d;$d' | tr -d '\r')
```

The first `comm` prints nothing. The second `comm` and comparison 2 print
only lines of this table, and closing braces:

| File | New lines |
|---|---|
| each of the four new files | its first line, its class line |
| `Layout` | the three comments of the plan, the four fields, the head of the constructor, the four `this.` lines |
| `Walls` | the `OUTER_RADIUS` line a second time, the private constructor, the comment and head of `build` (eight lines), `return walls;` a second time |
| `Liquids`, `Ores` | the private constructor |
| the run | `Layout layout = new Layout(seed);`, the line of `Walls.build(`, `boolean[][] walls =` a second time |
| `ResourceGenerator` | none |

Comparison 3 prints nothing but one empty line.

| Search | Finds |
|---|---|
| `grep -n "random\.\|Collections.shuffle\|new Random" src/Extinction/map/*.java` | `EvictRuntimeState` 1, `Layout` 11, `Liquids` 4, `ResourceGenerator` 2; none in the run, `Walls`, `Ores`. Today: 1, 11 and 6 |
| `grep -n "new HashSet\|new HashMap\|new LinkedHash" src/Extinction/map/*.java` | `Layout` 12, `Walls` 4, the run 3, `Liquids` 2, `Ores` 2. Today: 19 and 4 |
| `grep -n "^ *\(public \|private \|static \|final \)*\(record\|enum\|class\) " src/Extinction/map/*.java` | 22 lines, 18 today: the thirteen records and the one enum of today, each with the components of today; `CorrectionCounter`; seven class lines |
| `grep -n "hashCode\|compareTo\|TreeSet\|TreeMap" src/Extinction/map/*.java` | nothing, as today |
| `grep -n "Simplex\." src/Extinction/map/*.java` | four lines, all in `ResourceGenerator` |
| `grep -n "Call\.\|addDarkness" src/Extinction/map/*.java` | five lines, one of them a comment, all in the run |
| `grep -n "setFloor\|setBlock\|setOverlay" src/Extinction/map/*.java` | the run 3, `Liquids` 1, `Ores` 2 |
| `git status --short src tests` | two files of `map/` changed, four new, `tests/config-file/Probe.java` changed; nothing else from this step |

Then by eye: the changed lines against "The lines of the moved text that
change", `generate` and `logStatus` of the run first.

### Where it could go wrong without anyone noticing

1. **A draw in another place.** Lines 161-182 are one block: the generator
   first, then the filled hexes, one draw per edge, the repair. Comparison
   3 shows it.
2. **A set made tidy.** `filled` and the edge set are `HashSet`s and stay
   so; `LinkedHashSet`, a sorted set or a list in their place gives another
   map for every seed. The same goes for a record turned into a class.
3. **Width and height swapped** in `Walls.build`, `translatedCenters` or
   the size check: on a square world nothing shows. The `least` list has
   617x611.
4. **x for y, a for b, row for col** in one of the lines that get
   brackets. The compiler does not see it; `norm` leaves the name, so
   comparison 1 does.
5. **The four wall chances.** All four defaults are 25: a mix-up shows only
   in the `unequal` list and in `tests/config-file`.
6. **The richness lines of `passesThreshold`** count for nothing as long as
   every ore's richness strength is 0. No map shows a slip there; they
   stay where they are, untouched.
7. **The order of the passes** in `ResourceGenerator.generate`: presets,
   water, tar, the six ores, the guarantee, the count - and the one
   generator B in three calls. A second `new Random` anywhere is the end
   of every map.
8. **Liquids or ores.** `LIQUID_*` beside `GUARANTEE_ORE_*`,
   `insideLiquidMaskForCenter` beside `insideGuaranteeOreMaskForCenter`,
   `growFloorPatch` beside `growOrePatch`: near twins. Each is moved whole,
   never retyped.
9. **The counter.** `corrections` reaches no tile, only the `Done.` line.
10. **The hex list.** Column, row, centre and protected sides of every hex
    reach no tile; a new team's start hex is chosen by them. The three
    methods move unchanged; the map check keeps the list.
11. **`logStatus`.** Fifteen arguments get a file name in front. A wrong
    one prints a wrong number in console `oregen` and nothing else; the map
    check keeps those lines.
12. **`Log` stays `Log`,** with the prefix typed out: nine calls, all of
    them in the run, none in the new files.
13. **`Probe.java` line 66.** Forgotten, the settings check fails; pointed
    at a class without the four methods, the same.
14. **An editor's help.** "Optimise imports", "make static", "use accessor"
    and "move method" rewrite more than they say. `git diff` of the two old
    files must show only removed blocks and the lines of the list.

### Left as it is, on purpose

- **Names.** `Layout.startHexSlots(centers, layout.normalCells,
  layout.filledCells)` is handed the layout's own fields back; `Edge`'s
  `of`, `neighbors` beside `neighbourSlots`, `EvictTerrainGenerator` and
  `ResourceGenerator` themselves. Step 5.
- **Twins.** `Point` beside two `TilePoint`s, two `squaredDistance`, two
  `OUTER_RADIUS` lines, `growFloorPatch` beside `growOrePatch`. Joining any
  of them is a change of its own.
- **Dead weight.** `first` and `last` in the thin-wall template are only
  tested for null; the richness of an ore is multiplied by 0;
  `repairedConnectivityEdges` is kept as a set and only counted.
- **Comments.** The class comments of the two old files still describe
  what they held before the cut; banners and long blocks move as they are.
  Step 5.
- **`percent`** prints with the server's own number format: "12,00%" on a
  German machine. Kept.

## Step 4e - TeamManager

`round/TeamManager.java` (2072 lines) keeps who is on which team and gives
the rest to six files of its folder, one of them new; `round/TeamColors.java`
is folded into what stays. **Two commits**, each green on its own. Nothing a
player, an admin or the console can see changes in either: the same chat
lines in the same order, the same log lines, the same start hex and team
number for the same seed. All three `-before` lists stay as they are. 101
files stay 101.

| Commit | Cuts out | Why it stands alone |
|---|---|---|
| 4e-1 | the hexes to `HexGrid`; the round's clock, number and "is it running" to `RoundTime` | done |
| 4e-2 | a team is out to new `Elimination`; how a round ends to `RoundEnd`; joining a team to `InviteManager`; the capture switch to `CoreCapture`; `TeamColors` folded in | these four call each other in a circle. Cut one by one, each cut would need a helper that lives for one commit, inside the dangerous part |

| Topic | Its one home afterwards |
|---|---|
| who is on which team, team names and leaders, the start hex and the team number, the status lines | stays (`Teams` in step 5), with `TeamColors` as a second type |
| the hex list, who owns a hex, the most hexes a team has held, which hex a core or a unit is in, nearest enemy core | `round/HexGrid` (`Hexes` in step 5) |
| which round it is, whether it is running, its clock and its pauses | `round/RoundTime` |
| a team is out - by its last core, by surrender, by Extinction -, who claims its players, the match-server switch | new `round/Elimination` |
| victory, the early end, the victory sentence, the "Playing:" line | `round/RoundEnd` |
| a Fallen player or a spectator joins a team; the teams one can ask | `round/InviteManager` |
| the "this core change is ours, not a capture" switch | `round/CoreCapture` |

Line numbers are those of the commit of step 4d, in both commits and for
every file: steps 4c and 4d touch no file of `round/`, and the plugin is
the one step 4c committed, which 4d does not touch. Where a number has
shifted - in 4e-2 every one has - the quoted text decides. "Unchanged"
means character for character; a comment block or an annotation moves
with the piece under it; **in every file the moved pieces stand in the
old file's order.**

**The one rule of this step: a moved line is the old line with the owner's
name in front of what now lives elsewhere** - `slots` becomes `hexGrid.slots`,
`displayTeam(` becomes `teamManager.displayTeam(`, `FALLEN_TEAM` becomes
`TeamManager.FALLEN_TEAM`. No statement moves from one method into another,
no accessor is added, no method is renamed, no `Log.` becomes `PluginLog.`,
no collection changes its kind, no null check is added or dropped. A field
or method another file of `round/` now reaches loses `private`. The
compiler has the last word on which line needs a name in front.

### Corrections of the outline

| The outline said | Now | Why |
|---|---|---|
| one commit | two | see the table above |
| `RoundTime` gets "the round clock and its pauses" | also the round number and the two flags `roundActive`, `resetting` | every owner asks "is a round running, and which". Only an object that needs nobody can be handed to all of them; `RoundEnd`, which sets the flags at a victory, needs everybody |
| - | the most hexes a team has held (`maximumOwnedHexesByTeamId`, `hasCapturedAnyCore`) goes to `HexGrid` | it is counted from the hexes, and both `Teams` (a new start) and `CoreCapture` (a capture) raise it |
| - | `activeTeamsWithOnlineLeader` goes to `InviteManager`, `activeMatchPlayerNamesSummary` to `RoundEnd` | each has one caller, there |
| - | `CoreCapture` is built by the plugin, no longer inside `TeamManager` | `Teams` and `Elimination` both need it |
| `RoundTime.logStatus()` prints the team lines, then the time | console `round` calls the two itself, in that order; the method goes | `RoundTime` is built before `TeamManager` now and cannot hold it |
| "and from the plugin the hub's round-end report" to `RoundEnd` | stays in the plugin until 4f | it is a piece of `EvictMapPlugin` |

### The state

Every field of the old object. "In" is the commit that moves it. A field
has one home; where another file writes it, the writer is named.

| Field (old line) | Holds | Home | Written by | Read by | In |
|---|---|---|---|---|---|
| `slots` (93) | the hexes with a core, in the generator's order | `HexGrid` | `HexGrid.beginRound` | `HexGrid`; `Teams` (start hex, status lines); `Elimination` (surrender); `RoundEnd` (victory, early end); through `slots()`: `ExtinctionWave`, `TrainingRestart` | 1 |
| `locationHexes` (104) | every hex, the filled ones last | `HexGrid` | `HexGrid.beginRound` | `HexGrid.isWithinOneHexOfOwnedCore`; `restructure/maps.ps1` | 1 |
| `maximumOwnedHexesByTeamId` (119) | the most hexes each team has held this round | `HexGrid` | `HexGrid.updateMaximumOwnedHexes`, called by `Teams.claimCore` and `CoreCapture.startCapture` | `HexGrid.hasCapturedAnyCore`; `RoundEnd.earlyEndStatus` | 1 |
| a hex's `ownerTeamId`, `capturing`, `pendingCaptureTeamId`, `extinct` | - | the `HexSlot`, public fields as today | `HexGrid.beginRound`; `Teams.claimCore`; `CoreCapture`; `Elimination` (surrender); `ExtinctionWave` | everyone | - |
| `roundActive` (133), `resetting` (135) | a round is running; a victory was decided and the reset is on its way | `RoundTime` | `RoundTime.startRound`; `RoundEnd`: two lines in each of its three victory paths | everyone through `isRoundActiveForSystems()`; directly `Teams`, `Elimination`, `RoundEnd` | 1 |
| `roundSerial` (183) | the round's number in this process | `RoundTime` | `startRound` | `CoreCapture`, `RoundEnd`, `TrainingRestart` | 1 |
| `roundStartedAtMillis` (184), `roundPausedMillis` (191), `pauseStartedAtMillis` (196) | the clock | `RoundTime` | `startRound`, `updatePauseTracking`, `setElapsedTimeMillis` | `RoundTime` | 1 |
| `teamIdByPlayerUuid` (105) | every remembered player's team; 14 is Fallen, 0 a spectator | `Teams` | `Teams`; from 4e-2 also `Elimination.moveTeamPlayersToFallen` (through the map's entries) and `InviteManager`'s two joins (`put`) | `Teams` | - |
| `playerNameByTeamId` (106), `leaderUuidByTeamId` (107), `usedPersonalTeamIds` (121) | a team's name, its leader, the numbers given out | `Teams` | `Teams` | `Teams` | - |
| `personalTeamCreationOrder` (115) | the personal teams in the order they were made | `Teams` | `Teams` | `Elimination` (Extinction); `RoundEnd` (victory gate, early end, "Playing:"); `InviteManager` | - |
| `random` (132) | the team generator | `Teams` | `Teams.beginRound` | `chooseSafeStartHex`, `TeamColors` | - |
| `roundActivated` (134) | a personal team exists this round | `Teams` | `Teams.beginRound`, `activateRound` | `Teams.compactStatus`; `RoundEnd.checkVictory` | - |
| `minimumStartDistance` (168), `teammateUuidsResolver` (175) | two match-server switches | `Teams` | their setters | `Teams` | - |
| `eliminatedTeamIds` (122) | the teams that are out | `Elimination` | `Elimination` | `Elimination`; `Teams` (teammate's team, colours in play) | 2 |
| `claimTeamIdByPlayerUuid` (116) | which team claimed a Fallen player | `Elimination` | `Elimination`; `InviteManager.joinFallenPlayerToTeam` (`remove`) | `Elimination.claimTeamId`; `Teams` (the reconnect line); `InviteManager` | 2 |
| `capturesByDefenderTeamId` (117) | how often each team destroyed a core of each team | `Elimination` | `recordCoreDestruction` | the two claimant methods | 2 |
| `duelMode` (145) | match server: Fallen neither blocks nor wins, a loser is not moved to Fallen | `Elimination` | `setDuelMode` | `Elimination` (two places); `RoundEnd` (two places) | 2 |
| `duelSurrenderRestoresFallenCores` (160), `duelEliminationHandler` (182), `inviteManager` (125) | two switches, one reference | `Elimination` | their setters | `Elimination` | 2 |
| `lastVictoryDescription` (114) | how the last round was won. Never cleared | `RoundEnd` | its three victory paths | the plugin's round-end report | 2 |
| `victoryHandler` (124), `duelMinimumTeams` (152) | what a victory calls; the victory gate of a match | `RoundEnd` | the constructor; `setDuelMinimumTeams` | `RoundEnd` | 2 |
| `suppressCoreChangeEvents` (136) | the capture switch | `CoreCapture` | `CoreCapture.placeCore`; `Teams.claimCore`; `Elimination.surrenderTeam` and `clearSurrenderedTeamAssets`; `ExtinctionWave.convert` through `setCaptureSuppressed` | `CoreCapture.handleCoreChange` | 2 |
| `coreCapture` (130) | the object | the plugin | - | `Teams`, `Elimination`, `ExtinctionWave`, the plugin | 2 |

Not touched: `InviteManager`'s `joinRequests`, `claimedOrderByPlayerUuid`,
`sequence` and its two sandbox fields; `RoundTime.firstJoinByPlayerUuid`;
`RoundEnd.duelWorker`, which stays beside `Elimination.duelMode` as it
stands beside `TeamManager.duelMode` today - they are not joined.

### Who is built when

None of the classes of this step registers a menu, an event, a chat filter
or a packet handler when built - nor do `Attrition`, `FullAssault`,
`ExtinctionWave`, `TrainingRestart`, `Referee`, `MatchChat`. Only fields
between `adminSync` and `trainingRestart` move, so every menu keeps its
number. The block of the plugin, lines 99-119:

```java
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
```

That is the block after 4e-2. After 4e-1 only `roundTime` has moved - from
its line 118 to the top, with the new `hexGrid` under it - and every other
field stands where it stands today: `teamManager`, `duelWorkerReferee`,
`duelChat`, `attrition`, `inviteManager`, `extinctionWave`, `fullAssault`,
`roundEnd`, `trainingRestart`. Their arguments after 4e-1: `new
TeamManager(roundTime, hexGrid, this::handleVictory)`, `new
InviteManager(roundTime, teamManager)`, `new ExtinctionWave(roundTime,
hexGrid, teamManager)`, `new RoundEnd(roundTime, teamManager,
duelWorkerReferee)`; `attrition`, `fullAssault` and `trainingRestart` as
in the block. The comment is typed in 4e-1 up to "above it."; 4e-2 adds
the rest and moves `roundEnd` above `extinctionWave`, which now needs it.

The circle - a capture can put a team out, that can end the round, a
surrender places cores, a team that is out goes to the invites - is closed
by five references set once, in `bootstrap()`, where `setInviteManager` and
`setDuelMode` stand today (lines 663-664). Nothing can call a round object
before `bootstrap()`: it is the first statement of `init()`, no event is
registered before it, and the two command registrations only store calls.
From 4e-2:

```java
        Rules.apply();

        // The round's parts that are built first meet the later ones here.
        coreCapture.setElimination(elimination);
        coreCapture.setRoundEnd(roundEnd);
        teamManager.setElimination(elimination);
        elimination.setInviteManager(inviteManager);
        elimination.setRoundEnd(roundEnd);
        elimination.setDuelMode(duelWorker);
```

| Object | In its constructor | Set in `bootstrap()` | A circle because |
|---|---|---|---|
| `RoundTime`, `HexGrid` | nothing | - | - |
| `CoreCapture` | `roundTime`, `hexGrid` | `elimination`, `roundEnd` | a capture records the core, asks whether the team is out, then whether the round is won; `Teams` and `Elimination` need its tools |
| `TeamManager` | `roundTime`, `hexGrid`, `coreCapture` | `elimination` | it reads who is out and who is claimed; `Elimination` moves its players |
| `Elimination` | `roundTime`, `hexGrid`, `coreCapture`, `teamManager` | `inviteManager`, `roundEnd` | a surrender ends with the victory check; `/die` and the early end ask it |
| `InviteManager`, `RoundEnd`, `ExtinctionWave` | everything they need | - | - |

The four new setters are one line each, shaped like `setInviteManager`. The
old test `if (inviteManager != null)` moves as it is; the four new
references get none - a forgotten line must fail at the first capture, not
pass in silence.

**Static state.** Nothing changes: `TeamManager.FALLEN_TEAM` (`Team.get(14)`,
a lookup) stays where it is, with every name that reads it. The other
classes hold numbers. `HexGrid` gets fields and a public constructor; its
four measures stay `static`.

### Every piece of `TeamManager`

| Lines | Piece | Goes to | In |
|---|---|---|---|
| 1-34 | `package`, imports | each file gets the imports it needs | - |
| 35-61, 2072 | class comment, class line, last brace | stay | - |
| 63-84 | `FALLEN_TEAM_ID`, `FALLEN_TEAM`, `FIRST_PERSONAL_TEAM_ID`, `LAST_PERSONAL_TEAM_ID`, the two start distances, `TEAM_RANDOM_XOR` | stay | - |
| 86-91 | `EXTINCTION_HEX_RADIUS_SQUARED` | `HexGrid` | 1 |
| 93-104 | `slots`, `locationHexes` with its comment | `HexGrid`; `slots` loses `private` | 1 |
| 105-107 | `teamIdByPlayerUuid`, `playerNameByTeamId`, `leaderUuidByTeamId` | stay; 105 loses `private` in 4e-2 | - |
| 109-114 | `lastVictoryDescription` | `RoundEnd` | 2 |
| 115 | `personalTeamCreationOrder` | stays; loses `private` in 4e-2 | - |
| 116-118 | `claimTeamIdByPlayerUuid`, `capturesByDefenderTeamId` | `Elimination`; 116 loses `private` | 2 |
| 119-120 | `maximumOwnedHexesByTeamId` | `HexGrid`; loses `private` | 1 |
| 121 | `usedPersonalTeamIds` | stays | - |
| 122 | `eliminatedTeamIds` | `Elimination`; loses `private` | 2 |
| 124 | `victoryHandler` | `RoundEnd` | 2 |
| 125 | `inviteManager` | `Elimination` | 2 |
| 127-130 | `coreCapture` with its comment | 4e-1: line 130 becomes `private final CoreCapture coreCapture;`. 4e-2: the comment goes, the field is set from the constructor's parameter | 1, 2 |
| 132 | `random` | stays | - |
| 133, 135 | `roundActive`, `resetting` | `RoundTime`; lose `private` | 1 |
| 134 | `roundActivated` | stays; loses `private` in 4e-2 | - |
| 136 | `suppressCoreChangeEvents` | `CoreCapture`; loses `private` | 2 |
| 138-145 | `duelMode` | `Elimination`; loses `private` | 2 |
| 147-152 | `duelMinimumTeams` | `RoundEnd` | 2 |
| 154-160 | `duelSurrenderRestoresFallenCores` | `Elimination` | 2 |
| 162-175 | `minimumStartDistance`, `teammateUuidsResolver` | stay | - |
| 177-182 | `duelEliminationHandler` | `Elimination` | 2 |
| 183-196 | `roundSerial`, `roundStartedAtMillis`, `roundPausedMillis`, `pauseStartedAtMillis` | `RoundTime` | 1 |
| 198-200 | the constructor | rewritten, see "The files afterwards" | 1, 2 |
| 202-208 | `setInviteManager`, `setDuelMode` | `Elimination` | 2 |
| 210-212 | `setDuelMinimumTeams` | `RoundEnd` | 2 |
| 214-219 | `setDuelSurrenderRestoresFallenCores` | `Elimination` | 2 |
| 221-236 | `setDuelFfaReducedStartDistance`, `setTeammateResolver` | stay | - |
| 238-240 | `setDuelEliminationHandler` | `Elimination` | 2 |
| 242-288 | `beginRound` | split, see "The orders", 1 | 1, 2 |
| 290-381 | both `assignConnectedPlayers`, `assignSpectator`, `assignLocked`, `releaseLocked` | stay | - |
| 383-536 | `handlePlayerJoin`, `registeredTeammateTeam` | stay | - |
| 538-576 | `logStatus`, `compactStatus` | stay | - |
| 578-708 | `chooseSafeStartHex`, `farEnoughFromClaimedTeamHexes`, `chooseUnusedPersonalTeamId`, `claimCore` | stay | - |
| 710-862 | `announceEliminationIfNeeded`, `recordCoreDestruction`, `determineClaimantTeam`, `determineSurrenderClaimantTeam` | `Elimination` | 2 |
| 864-872 | `hasCapturedAnyCore` | `HexGrid`; loses `private` | 1 |
| 874-963 | `validClaimant`, `moveEliminatedTeamPlayersToFallen`, `moveTeamPlayersToFallen`, `transferExistingClaims` | `Elimination` | 2 |
| 965-1018 | `ownsAnyHex`, `countOwnedHexes`, `updateMaximumOwnedHexes` | `HexGrid`; the first two lose `private` | 1 |
| 1020-1224 | `surrenderTeam`, `placeFallenCoresAfterSurrender`, `clearSurrenderedTeamAssets` | `Elimination` | 2 |
| 1226-1439 | `earlyEndStatus`, `eligibleEarlyEndTeam`, `endRoundEarly`, `checkVictory`, `singleSurvivingOwnerTeamId`, `finishRound` | `RoundEnd` | 2 |
| 1441-1486 | `isFallenPlayer`, `isPersonalRoundPlayer`, `playerUuidsForTeam`, `isLeader` | stay | - |
| 1488-1492 | `isActivePersonalTeam` | `Elimination` | 2 |
| 1494-1507 | `onlineLeader`, `leaderUuidOf` | stay | - |
| 1509-1516 | `lastVictoryDescription()` | `RoundEnd` | 2 |
| 1518-1533 | `activeTeamsWithOnlineLeader` | `InviteManager` | 2 |
| 1535-1550 | `activeMatchPlayerNamesSummary` | `RoundEnd` | 2 |
| 1552-1554 | `claimTeamId` | `Elimination` | 2 |
| 1556-1586 | `joinFallenPlayerToTeam` | `InviteManager` | 2 |
| 1588-1599 | `isSpectatorPlayer` | stays | - |
| 1601-1625 | `joinSpectatorToTeam` | `InviteManager` | 2 |
| 1627-1647 | `onlinePlayer`, `displayTeam` | stay; 1627 loses `private` in 4e-2 | - |
| 1649-1698 | `effectiveOwnerTeamId`, `effectiveCoreOwnerTeamId`, `registeredCoreAtSlot` | `HexGrid`; the first two lose `private` | 1 |
| 1700-1704 | `activateRound` | stays | - |
| 1706-1708 | `gridDistanceFromCenter` | `HexGrid` | 1 |
| 1710-1749 | `finishExtinction` | `RoundEnd` | 2 |
| 1751-1826 | `eliminateCorelessTeamsThroughExtinction`, `eliminateTeamThroughExtinction`, `hasActivePersonalTeam` | `Elimination` | 2 |
| 1828-1877 | `belongsToCollapsedHex`, `slots()`, `slotForCore` | `HexGrid` | 1 |
| 1879-1885 | `roundSerial()`, `isRoundActiveForSystems()` | `RoundTime` | 1 |
| 1887-1891 | the comment line `// --- accessed by CoreCapture ...`, `coreCapture()` | deleted: the plugin holds the object | 2 |
| 1893-1899 | `isCaptureSuppressed`, `setCaptureSuppressed` | `CoreCapture` | 2 |
| 1901-1961 | `roundRuntimeMillis`, `updatePauseTracking`, `roundPausedMillis()`, `roundStartedAtMillis()`, `setElapsedTimeMillis` | `RoundTime` | 1 |
| 1963-2045 | `isWithinOneHexOfOwnedCore`, `snapshotSlotCores`, `closestEnemyCore` | `HexGrid` | 1 |
| 2047-2057 | `assignPlayerToTeam` | stays; loses `private` in 4e-2 | - |
| 2059-2071 | records `EarlyEndStatus`, `EarlyEndBlocker` | `RoundEnd`, nested, `public` as today | 2 |

`round/TeamColors.java` (96 lines): in 4e-2 its lines 11-96 - comment and
class, unchanged - are appended to `TeamManager.java` behind the last
brace, as a second type like `HexGeometry` in `HexGrid.java`; the file is
removed with `git rm`. Every piece of `CoreCapture`, `InviteManager`,
`RoundEnd`, `RoundTime` and `HexGrid` stays in its file and in its place,
except `RoundTime.logStatus()`; they change in the lines listed below.

### The lines of the moved text that change - the whole list

**In 4e-1,** wherever the line then stands - most are still in
`TeamManager`:

| Old lines of `TeamManager` | Was | Becomes |
|---|---|---|
| 306, 384, 575, 1022, 1023, 1317, 1321, 1322, 1347, 1348, 1422, 1423, 1712, 1713, 1720, 1721 | `roundActive`, `resetting` | `roundTime.roundActive`, `roundTime.resetting` |
| 283, 541, 559, 581, 618, 1054, 1232, 1238, 1338, 1349, 1390 | `slots` | `hexGrid.slots` |
| 620, 1055; 1399 | `effectiveOwnerTeamId(`; `effectiveCoreOwnerTeamId(` | `hexGrid.` before each |
| 718, 1491, 1757, 1819; 1237, 1256 | `ownsAnyHex(`; `countOwnedHexes(` | `hexGrid.` before each |
| 707; 1541; 1186 | `updateMaximumOwnedHexes(`; `hasCapturedAnyCore(`; `slotForCore(` | `hexGrid.` before each |
| 1258 | `maximumOwnedHexesByTeamId.getOrDefault(` | `hexGrid.maximumOwnedHexesByTeamId.getOrDefault(` |
| 265, 267, 1005, now in `HexGrid` | `FALLEN_TEAM_ID` | `TeamManager.FALLEN_TEAM_ID` |

No line of the text that lands in `RoundTime` changes.

**In 4e-2,** on top of that:

| Lands in | Old lines of `TeamManager` | Was | Becomes |
|---|---|---|---|
| stays | 405 | `claimTeamIdByPlayerUuid.get(` | `elimination.claimTeamIdByPlayerUuid.get(` |
| | 529, 655 | `eliminatedTeamIds.contains(` | `elimination.eliminatedTeamIds.contains(` |
| | 685, 686, 703 | `suppressCoreChangeEvents` | `coreCapture.suppressCoreChangeEvents` |
| `Elimination` | 715, 763, 764, 876, 1025, 1142, 1773 | `FALLEN_TEAM` | `TeamManager.FALLEN_TEAM` |
| | 917, 1052, 1489 | `FALLEN_TEAM_ID` | `TeamManager.FALLEN_TEAM_ID` |
| | 741, 743, 750, 751, 752, 934, 1032, 1107, 1116, 1805, 1811 | `displayTeam(` | `teamManager.displayTeam(` |
| | 910 | `teamIdByPlayerUuid.entrySet()` | `teamManager.teamIdByPlayerUuid.entrySet()` |
| | 925 | `onlinePlayer(uuid)` | `teamManager.onlinePlayer(uuid)` |
| | 928 | `assignPlayerToTeam(player, FALLEN_TEAM);` | `teamManager.assignPlayerToTeam(player, TeamManager.FALLEN_TEAM);` |
| | 1063, 1072, 1192, 1222 | `suppressCoreChangeEvents` | `coreCapture.suppressCoreChangeEvents` |
| | 1119 | `checkVictory();` | `roundEnd.checkVictory();` |
| | 1752, 1816 | `personalTeamCreationOrder` | `teamManager.personalTeamCreationOrder` |
| | 1766 | `finishExtinction(FALLEN_TEAM);` | `roundEnd.finishExtinction(TeamManager.FALLEN_TEAM);` |
| `RoundEnd` | 1229, 1722, 1726 | `FALLEN_TEAM` | `TeamManager.FALLEN_TEAM` |
| | 1231, 1251, 1294, 1540 | `isActivePersonalTeam(` | `elimination.isActivePersonalTeam(` |
| | 1248, 1293, 1538 | `personalTeamCreationOrder` | `teamManager.personalTeamCreationOrder` |
| | 1328, 1336, 1429, 1434, 1546, 1737, 1744 | `displayTeam(` | `teamManager.displayTeam(` |
| | 1360 | `duelMode`, `personalTeamCreationOrder.size()` | `elimination.duelMode`, `teamManager.personalTeamCreationOrder.size()` |
| | 1380 | `FALLEN_TEAM_ID`, `roundActivated` | `TeamManager.FALLEN_TEAM_ID`, `teamManager.roundActivated` |
| | 1407 | `duelMode`, `FALLEN_TEAM_ID` | `elimination.duelMode`, `TeamManager.FALLEN_TEAM_ID` |
| `InviteManager` | 1521 | `personalTeamCreationOrder` | `teamManager.personalTeamCreationOrder` |
| | 1525, 1560, 1610 | `isActivePersonalTeam(` | `elimination.isActivePersonalTeam(` |
| | 1526; 1559; 1609 | `onlineLeader(`; `isFallenPlayer(`; `isSpectatorPlayer(` | `teamManager.` before each |
| | 1566, 1576 | `claimTeamIdByPlayerUuid.get(`, `.remove(` | `elimination.claimTeamIdByPlayerUuid.` |
| | 1575, 1615 | `teamIdByPlayerUuid.put(` | `teamManager.teamIdByPlayerUuid.put(` |
| | 1577, 1616; 1581, 1620 | `assignPlayerToTeam(`; `displayTeam(` | `teamManager.` before each |

No line of the text that lands in `CoreCapture` changes. Not in the list
on purpose: lines 689, 1139 and 1213 call `coreCapture.` already, and the
field keeps that name in both files; 878 and 1027 call
`isActivePersonalTeam`, which lands in the same file.

### The files afterwards

A comment that starts with `// line` stands for that text of the old
`TeamManager` and is not typed; every other comment is typed as it stands.
Imports are named where a file gains some; the compiler has the last word.

**`RoundTime`**, complete in 4e-1. New import: `mindustry.Vars`.

| Line of `RoundTime` | Today | Afterwards |
|---|---|---|
| 1 | `// Round time: the round's runtime for /time ...` | `// The round's clock: which round it is, whether it is running and for how long; /time, console 'round', each player's first-join timer.` |
| 6, 21, 23-25 | the import, the field `teamManager`, the constructor | deleted; in their place old lines 133, 135 and 183-196, then `startRound()` |
| 36, 43, 55; 63, 106; 65, 85; 99; 104 | `teamManager.roundPausedMillis()`; `teamManager.isRoundActiveForSystems()`; `teamManager.roundRuntimeMillis()`; `teamManager.setElapsedTimeMillis(`; `teamManager.roundStartedAtMillis()` | the same without `teamManager.` |
| 78-82 | the comment and `logStatus()` | deleted; console `round` makes the two calls |
| between `fallbackFirstJoin` and `formatDuration` | - | old lines 1879-1885, 1901-1961 |

```java
    // A new round: the next number, the clock at zero, running. Called before anything asks for the round number.
    public void startRound() {
        // lines 272-275: roundSerial++ to pauseStartedAtMillis = 0L
        // lines 277-278: resetting = false; roundActive = true;
    }
```

In `fallbackFirstJoin` the local `roundStartedAtMillis` now carries the
name of a field; it is filled from the method and stays as it is.

**`HexGrid`**, complete in 4e-1. New imports: `mindustry.Vars`,
`mindustry.game.Team`, `mindustry.gen.Building`, `mindustry.gen.Unit`,
`mindustry.world.Tile`, `mindustry.world.blocks.storage.CoreBlock.CoreBuild`;
`java.util.HashMap`, `Map`. `HexSlot` and `HexGeometry` are not touched.

| Line of `HexGrid` | Today | Afterwards |
|---|---|---|
| after 31 | - | old lines 86-104 and 119-120 |
| 33-34 | `private HexGrid() {` | `public HexGrid() {`; behind it `beginRound`, then old lines 864-872, 965-1018, 1649-1698, 1706-1708, 1828-1877, 1963-2045 |

```java
    // A new round's hexes, as the generator handed them over; every one is Fallen's again.
    public void beginRound(List<HexSlot> newSlots, List<HexSlot> filledHexes) {
        // lines 243-252: slots, locationHexes
        // line 260: maximumOwnedHexesByTeamId.clear();
        // lines 264-269: the loop over the hexes
    }
```

**`Elimination`**, new in 4e-2. Imports: `Extinction.round.HexGrid.HexSlot`;
`arc.func.Cons`, `arc.util.Log`; `mindustry.Vars`,
`mindustry.content.Blocks`, `mindustry.game.Team`, `mindustry.gen.Call`,
`Groups`, `Player`, `Unit`, `mindustry.world.Tile`,
`mindustry.world.blocks.storage.CoreBlock.CoreBuild`; `java.util.ArrayList`,
`HashMap`, `HashSet`, `List`, `Map`, `Set`.

```java
// A team is out: it lost its last core, surrendered, or Extinction took its cores; and which team claims its players.
package Extinction.round;

public final class Elimination {

    private final RoundTime roundTime;
    private final HexGrid hexGrid;
    private final CoreCapture coreCapture;
    private final TeamManager teamManager;

    // lines 116-118, 122, 125: claimTeamIdByPlayerUuid, capturesByDefenderTeamId, eliminatedTeamIds, inviteManager
    private RoundEnd roundEnd;
    // lines 138-145, 154-160, 177-182: duelMode, duelSurrenderRestoresFallenCores, duelEliminationHandler

    public Elimination(RoundTime roundTime, HexGrid hexGrid, CoreCapture coreCapture, TeamManager teamManager) {
        this.roundTime = roundTime;
        this.hexGrid = hexGrid;
        this.coreCapture = coreCapture;
        this.teamManager = teamManager;
    }

    // lines 202-208: setInviteManager, setDuelMode

    public void setRoundEnd(RoundEnd roundEnd) {
        this.roundEnd = roundEnd;
    }

    // lines 214-219, 238-240: setDuelSurrenderRestoresFallenCores, setDuelEliminationHandler

    public void beginRound() {
        // lines 258, 259, 262: the three clear() calls
    }

    // lines 710-862, 874-963, 1020-1224, 1488-1492, 1552-1554, 1751-1826
}
```

**`RoundEnd`.** In 4e-1: the field and first parameter `roundTime`, and
lines 33, 39, 55, 80, 142 read `roundTime.` where they read `teamManager.`
for `roundSerial()`, `isRoundActiveForSystems()` and `roundRuntimeMillis()`.
In 4e-2, new imports `Extinction.round.HexGrid.HexSlot`, `arc.func.Cons`,
`arc.util.Log`, `java.util.ArrayList`, `java.util.List` - not
`java.util.Map`: the file's `Map` is the game's map:

| Line of `RoundEnd` | Today | Afterwards |
|---|---|---|
| 1 | `// Ending an Extinction round from chat: ...` | `// How a round ends: the last team standing, the early end with /over, a surrender with /die, Extinction's last hex; and the map the next round is hosted on.` |
| 21-22 | the fields | `roundTime`, `hexGrid`, `teamManager`, `elimination`, `referee`; then old lines 109-114, 124, 147-152 |
| 27-30 | the constructor | `public RoundEnd(RoundTime roundTime, HexGrid hexGrid, TeamManager teamManager, Elimination elimination, Referee referee, Cons<Team> victoryHandler)`, six assignments; behind it old lines 210-212 |
| 62; 88 | `teamManager.surrenderTeam(`; `teamManager.isActivePersonalTeam(` | `elimination.` |
| 89, 102, 146 | `teamManager.eligibleEarlyEndTeam()`, `teamManager.endRoundEarly(`, `teamManager.activeMatchPlayerNamesSummary()` | without `teamManager.` |
| 96 | `TeamManager.EarlyEndStatus status = teamManager.earlyEndStatus(team);` | `EarlyEndStatus status = earlyEndStatus(team);` |
| 109, 124 | `TeamManager.EarlyEndStatus`, `TeamManager.EarlyEndBlocker` | without `TeamManager.` |
| between `announceOpeningPeriodEnded` and `pinNextMap` | - | old lines 1226-1439, 1509-1516, 1535-1550, 1710-1749 |
| before the last brace | - | old lines 2059-2071 |

Lines 50 and 126 (`teamManager.isLeader`, `teamManager.displayTeam`) stand.

**`InviteManager`.** In 4e-1: the field and first parameter `roundTime`;
line 117 reads `roundTime.isRoundActiveForSystems()`. In 4e-2:

| Line of `InviteManager` | Today | Afterwards |
|---|---|---|
| 30, 43-45 | the field, the constructor | fields `roundTime`, `teamManager`, `elimination`; `public InviteManager(RoundTime roundTime, TeamManager teamManager, Elimination elimination)` |
| 103, 143, 289, 302, 428 | `teamManager.claimTeamId(` | `elimination.claimTeamId(` |
| 429 | `teamManager.isActivePersonalTeam(` | `elimination.isActivePersonalTeam(` |
| 239, 240, 266 | `teamManager.joinSpectatorToTeam(`, `teamManager.joinFallenPlayerToTeam(`, `teamManager.activeTeamsWithOnlineLeader()` | without `teamManager.` |
| between `handleLeaderInvite` and `availableTeamsFor` | - | old lines 1518-1533, 1556-1586, 1601-1625 |

Every other `teamManager.` of the file stands (`isFallenPlayer`,
`isSpectatorPlayer`, `isLeader`, `onlineLeader`, `displayTeam`).

**`CoreCapture`.**

| Line of `CoreCapture` | Today | After 4e-1 | After 4e-2 |
|---|---|---|---|
| 84-88 | the field `team`, `CoreCapture(TeamManager team)` | fields `team`, `roundTime`, `hexGrid`; `CoreCapture(TeamManager team, RoundTime roundTime, HexGrid hexGrid)` | fields `roundTime`, `hexGrid`, then `private Elimination elimination;`, `private RoundEnd roundEnd;`, then old line 136; `public CoreCapture(RoundTime roundTime, HexGrid hexGrid)`; `setElimination`, `setRoundEnd` |
| 101, 119, 131, 197, 276, 277, 390, 402 | `team.isRoundActiveForSystems()`, `team.roundSerial()` | `roundTime.` | - |
| 112, 159 | `team.slotForCore(`, `team.updateMaximumOwnedHexes(` | `hexGrid.` | - |
| 102, 485, 486, 498 | `team.isCaptureSuppressed()`, `team.setCaptureSuppressed(` | - | without `team.` |
| 178, 192; 195 | `team.recordCoreDestruction(`, `team.announceEliminationIfNeeded(`; `team.checkVictory();` | - | `elimination.`; `roundEnd.checkVictory();` |
| between `validCaptureAttacker` and the banner `hex building cleanup` | - | - | old lines 1893-1899 |

**`TeamManager`, what stays.** New fields: `private final RoundTime
roundTime;` and `private final HexGrid hexGrid;` in 4e-1, `private
Elimination elimination;` in 4e-2. In 4e-1 its constructor is:

```java
    public TeamManager(RoundTime roundTime, HexGrid hexGrid, Cons<Team> victoryHandler) {
        this.roundTime = roundTime;
        this.hexGrid = hexGrid;
        this.victoryHandler = victoryHandler;
        this.coreCapture = new CoreCapture(this, roundTime, hexGrid);
    }
```

`coreCapture` is built there, behind the two assignments, because it is
handed them; line 130 keeps only the declaration. In 4e-2 the constructor
and its new neighbour are:

```java
    public TeamManager(RoundTime roundTime, HexGrid hexGrid, CoreCapture coreCapture) {
        this.roundTime = roundTime;
        this.hexGrid = hexGrid;
        this.coreCapture = coreCapture;
    }

    public void setElimination(Elimination elimination) {
        this.elimination = elimination;
    }
```

`beginRound`, where the old one stands; the two marked lines are there in
4e-1 and gone in 4e-2:

```java
    public void beginRound(long seed) {
        // lines 254-257: four clear() calls
        // lines 258, 259: claimTeamIdByPlayerUuid.clear(); capturesByDefenderTeamId.clear();     <- 4e-1 only
        // line 261: usedPersonalTeamIds.clear();
        // line 262: eliminatedTeamIds.clear();                                                  <- 4e-1 only
        // line 271: random = new Random(seed ^ TEAM_RANDOM_XOR);
        // line 276: roundActivated = false;
        // lines 280-287: the log line, with hexGrid.slots.size()
    }
```

**The other files.** Each gets fields and constructor parameters in the
order shown, and its calls the owner's name; nothing else changes.

| File | Constructor after 4e-1 | After 4e-2 | Lines |
|---|---|---|---|
| `round/Attrition` | `(RoundTime roundTime, HexGrid hexGrid)` | - | 45 `roundTime.isRoundActiveForSystems()`; 55 `hexGrid.isWithinOneHexOfOwnedCore(` |
| `round/FullAssault` | `(RoundTime roundTime, HexGrid hexGrid)` | - | 36, 39, 41 `roundTime.`; 45 `hexGrid.snapshotSlotCores()`; 78 `hexGrid.closestEnemyCore(` |
| `round/ExtinctionWave` | `(RoundTime roundTime, HexGrid hexGrid, TeamManager teamManager)` | `(RoundTime roundTime, HexGrid hexGrid, CoreCapture coreCapture, Elimination elimination, RoundEnd roundEnd)` | 4e-1: 98, 186, 300 `roundTime.`; 134 `hexGrid.slots()`. 4e-2: 203 `elimination.`; 204, 282 `roundEnd.`; 210, 211, 223 `coreCapture.`. `TeamManager.FALLEN_TEAM` in 282 stands |
| `matches/worker/TrainingRestart` | `(EvictRuntimeState runtime, RoundTime roundTime, HexGrid hexGrid, TeamManager teamManager, Referee referee)` | - | 96, 164 `roundTime.roundSerial()`; 226 `hexGrid.slots()`; 222 stands |
| `server/Restart` | `(Matches matches, RoundTime roundTime)` | - | 150, 251 `roundTime.roundRuntimeMillis()` |
| `discord/DiscordStatus` | `(Leaderboard leaderboard, RoundTime roundTime, ExtinctionWave extinction, Matches pool, Restart restart)` | - | 218 `roundTime.roundRuntimeMillis()` |
| `commands/Console` | `register(...)` gets `TeamManager teamManager` behind `RoundTime roundTime` | - | 215: `case "" -> {`, `teamManager.logStatus();`, `roundTime.logElapsed();`, `}` |

Outside `round/` the import of `TeamManager` becomes the import of what
the file now names. `commands/Player`, `round/Rules`, `round/StartLoadout`
and the generator are not touched: `TeamManager.FALLEN_TEAM` stays.

**The plugin**, beyond the fields above:

| Line | Today | Afterwards | In |
|---|---|---|---|
| 35-42 | the imports of `Extinction.round` | `HexGrid` added in 4e-1, `CoreCapture` and `Elimination` in 4e-2 | 1, 2 |
| 164, 168 | `new Restart(matches, teamManager)`; `new DiscordStatus(leaderboard, teamManager, ...` | `roundTime` in its place | 1 |
| 380, 388 | `teamManager.setDuelMinimumTeams(`; `teamManager.setDuelSurrenderRestoresFallenCores(` | `roundEnd.`; `elimination.` | 2 |
| 533 | `teamManager.coreCapture().handleCoreChange(coreBuild, attrition);` | `coreCapture.handleCoreChange(coreBuild, attrition);` | 2 |
| 538 | `teamManager.updatePauseTracking();` | `roundTime.updatePauseTracking();` | 1 |
| 663-664 | `teamManager.setInviteManager(inviteManager);`, `teamManager.setDuelMode(duelWorker);` | the six lines of "Who is built when" | 2 |
| 681, 685 | `teamManager.setDuelEliminationHandler(`; `teamManager.isActivePersonalTeam(` | `elimination.` | 2 |
| 775 | `matches, roundTime, playerStats, ...` | `matches, roundTime, teamManager, playerStats, ...` | 1 |
| 793 | `teamManager.beginRound(round.slots(), round.filledSlots(), seed);` | the lines of "The orders", 1 | 1, 2 |
| 932, 933 | `teamManager.roundRuntimeMillis()`; `teamManager.lastVictoryDescription()` | `roundTime.`; `roundEnd.` | 1; 2 |

Lines 200, 212-213, 395, 448, 498, 676, 703, 709, 821, 906, 910, 929 and
961 keep `teamManager`.

### The orders

**1. `beginRound`.** Today, lines 243-287 in one method:

| # | Old lines | What |
|---|---|---|
| 1 | 243-252 | `slots` and `locationHexes` emptied and filled: the hexes with a core, then the filled ones |
| 2 | 254-257 | four maps of the teams cleared |
| 3 | 258, 259 | the claims and the core-kill counts cleared |
| 4 | 260 | the most-hexes map cleared |
| 5 | 261 | the used team numbers cleared |
| 6 | 262 | the eliminated teams cleared |
| 7 | 264-269 | every hex: Fallen's, not being captured, not extinct |
| 8 | 271 | the generator from the seed |
| 9 | 272 | the round number, one up |
| 10 | 273 | the start is now - the one reading of the clock |
| 11 | 274, 275 | the pauses at zero |
| 12 | 276 | `roundActivated = false` |
| 13 | 277, 278 | `resetting = false`, `roundActive = true` |
| 14 | 280-287 | the line `Team round initialized. ...` |

Then, in the plugin: `playtime`, `attrition`, `fullAssault`,
`inviteManager`, `roundEnd` (reads the round number, sets the ten-minute
timer), `roundTime` (clears the first joins, notes who is connected),
`extinctionWave`, the scan for connected players, `lastSeed`, the chat
mirror's line, the line `Done.`

Afterwards the plugin's line 793 is four calls - three in 4e-1, without
the second -, the rest of the list as it is. The numbers behind are those
of the table and are not typed:

```java
        hexGrid.beginRound(round.slots(), round.filledSlots());   // 1, 4, 7
        elimination.beginRound();                                   // 3, 6
        roundTime.startRound();                                     // 9, 10, 11, 13
        teamManager.beginRound(seed);                               // 2, 5, 8, 12, 14; in 4e-1 also 3, 6
```

This is the one place where the sequence cannot stay line for line: four
owners cannot each reset their own state in an order that weaves through
all of them. What can be seen is the same: it is one call on the main
thread and nothing reads the state between the lines; the clock is read
once, a few `clear()` calls earlier than today; the log line is still the
last thing and reads only the number of hexes, so `hexGrid` goes first
and `teamManager` last; everything from `playtime.beginRound()` on finds
exactly what it finds today. `roundTime.beginRound()` keeps its place and
is not joined with `startRound()`: joined at the top it would stamp the
first joins earlier; joined at the bottom `roundEnd.beginRound()` would
note the old round number and the "Playing:" line would never be said.

**2. A player joins.** The plugin's `PlayerJoin` handler (lines 415-502)
is not touched: warning, name filter, on a match server admin and lock
reminder, on the hub the bounce back into a running match, the spectator
branch, playtime, first-join time, the lock gate,
`teamManager.handlePlayerJoin`, the referee. Inside `TeamManager`, before
and after - only the names in the last column are new:

| Case | Sequence | Asks, after the cut |
|---|---|---|
| any | 1. returns unless a round is running | `roundTime.roundActive`, `roundTime.resetting` |
| remembered player | 2. the team of `teamIdByPlayerUuid`; 3. a returning leader's name is noted again; 4. the player is put on the team; 5. one line: `Reconnected to your previous team: #N.`, or as Fallen `... Use /invite ...`, or `... You were claimed by X's team.` | 5: `elimination.claimTeamIdByPlayerUuid` |
| teammate, match server | 2. the first team mate who has a team that is not out; 3. noted, put on it, `You joined X's team.`, one log line | 2: `elimination.eliminatedTeamIds` |
| new player | 2. the start hex; 3. the team number; 4. if either is missing: Fallen, `No safe starting hex ...`; else 5. the hex is wiped under the capture switch, the start package placed, the switch put back; 6. the hex is the team's, its most-hexes count noted; 7. number, player, name, leader, order noted, `roundActivated`; 8. the player is put on the team; 9. `You claimed a protected starting hex as team #N.` and one log line | 2: `hexGrid.slots`, `hexGrid.effectiveOwnerTeamId`; 3: `elimination.eliminatedTeamIds`; 5: `coreCapture.suppressCoreChangeEvents`, `coreCapture.clearBuildingsInHex`; 6: `hexGrid.updateMaximumOwnedHexes` |
| spectator | noted as team 0, put on derelict | - |
| locked or waiting for its verdict | `assignLocked`: noted as Fallen, put on Fallen. `releaseLocked`: the note dropped if it says Fallen, then the join from the top | - |
| the scan | returns unless a round is running; every connected player without a note: spectator, locked, or the join | `roundTime.` |

**3. The team generator.** One object, the field `random` of `TeamManager`,
made in `beginRound(seed)` from `seed ^ TEAM_RANDOM_XOR`. A new team draws
twice, lines 455 and 456, in this order: `chooseSafeStartHex()` - one
`Collections.shuffle` of the best-protected free hexes, taken in the order
of `hexGrid.slots`, not drawn when there is none -, then
`chooseUnusedPersonalTeamId()` - one `Collections.shuffle` in `TeamColors`,
also when no hex was found. Nothing else draws: not a reconnect, a team
mate, a spectator, a locked account. Both methods and `TeamColors` end in
the same file; no second generator is made anywhere.

**4. A core falls.** All of it is `CoreCapture`'s own text.

| # | When | What | Asks, after the cut |
|---|---|---|---|
| 1 | the plugin's two tile events | a core with no health left is noted before the change and handed over after it | `coreCapture.handleCoreChange` |
| 2 | now | returns unless a round is running and the switch is off | `roundTime`; its own switch |
| 3 | now | the hex of the core; defender, attacker, round number | `hexGrid.slotForCore`; `roundTime.roundSerial()` |
| 4 | now | the hex is "being captured" for the attacker; the attacker's most-hexes count; the line `Core destroyed at hex ...` | `hexGrid.updateMaximumOwnedHexes` |
| 5 | one tick | guard: round running, same round number, hex still being captured | `roundTime` |
| 6 | | the core kill is counted; the wipe ripples out, each ring guarded by the round number; attrition; `Cleared N synthetic buildings ...` | `elimination.recordCoreDestruction`; `roundTime` |
| 7 | | is the defender out; then is the round won | `elimination.announceEliminationIfNeeded`, then `roundEnd.checkVictory()` |
| 8 | | round over: `Final capture resolved the round ...`, nothing more. Else `Waiting 5 seconds ...` | `roundTime` |
| 9 | 300 ticks | the guard of 5; second wipe; the new core placed under the switch, the old value put back; the hex is the attacker's; `Capture complete ...`. Blocked: again every 60 ticks, ten times, then the hex is nobody's | `roundTime`; its own switch |

**5. A team is out.** Three paths in `Elimination`, each in today's order.

| # | By its last core (`announceEliminationIfNeeded`) | By surrender (`surrenderTeam`) | By Extinction (`eliminateCorelessTeamsThroughExtinction`) |
|---|---|---|---|
| 1 | returns for Fallen, for the attacker itself, for a team already out or still holding a hex | returns `false` unless a round is running and the team is in play | for each personal team in the order made, not out and without a hex: |
| 2 | - | the name and the claimant are worked out: the most core kills against it, none on a tie or without kills | - |
| 3 | - | its hexes become Fallen's, or nobody's on a match that ends with it; the switch on; its cores removed, its buildings rippled out, its units killed, **the switch off**; Fallen cores placed; the switch off | - |
| 4 | the team is out | the team is out | the team is out |
| 5 | the claimant: the most core kills against it, on a tie the last attacker | - | no claimant |
| 6 | its players become Fallen and are told so, then who claimed them; on a match server the handler is called instead | the same, with `Your team surrendered ...` | the same, with `... consumed by EXTINCTION ...` |
| 7 | claims the team held go to the claimant | the same | claims the team held are dropped |
| 8 | the invites are told | the same | the same |
| 9 | to all: `X has been eliminated by Y.`, one log line | to all: `X has surrendered.`, with the claimant if there is one; one log line | to all: `X was eliminated by EXTINCTION.`, one log line |
| 10 | back in `CoreCapture`: the victory check | `roundEnd.checkVictory()`, then `true`; then on a match server the referee | after the last team: no personal team left - `roundEnd.finishExtinction(Fallen)`; back in `ExtinctionWave`: the victory check |

**6. Victory.** Three paths in `RoundEnd`, the same five statements in
each: the two flags (`roundTime.resetting = true`, `roundTime.roundActive
= false`), the sentence into `lastVictoryDescription`, the line to all, the
log line, **then** `victoryHandler.get(winner)`.

| Path | Guard | Sentence |
|---|---|---|
| `checkVictory` to `finishRound` | a round is running; there are hexes; on a match server enough teams exist; one owner is left over all hexes that are not extinct - a hex being captured counts for the attacker, a hex without a core for nobody, on a match server Fallen for nobody; Fallen wins only once a personal team has existed | `Conquered every remaining hex.` |
| `endRoundEarly` | the early-end status says yes and a round is running | `Ended the round early with at least 50% of all cores (/over).` |
| `finishExtinction` | a round is running, there is a winner | `No personal team survived Extinction.` or `Held the center core through Extinction's final phase.` |

The handler is the plugin's `handleVictory`, handed to `RoundEnd`'s
constructor as it is handed to `TeamManager`'s today: on a match server
the referee; on the hub the next seed, the round-end report - which reads
`roundEnd.lastVictoryDescription()` -, `GameOverEvent`, the restart.

**7. The six match-server switches.**

| Switch | Set | Today on | Afterwards on |
|---|---|---|---|
| a match server at all | start-up, `bootstrap()`, both roles | `teamManager.setDuelMode` | `elimination.setDuelMode` |
| team mates share a team | start-up, `configureWorkerReferee()` | `teamManager.setTeammateResolver` | the same |
| what happens to a wiped team | start-up, `configureWorkerReferee()` | `teamManager.setDuelEliminationHandler` | `elimination.setDuelEliminationHandler` |
| teams needed before a victory counts | `PlayEvent` | `teamManager.setDuelMinimumTeams` | `roundEnd.setDuelMinimumTeams` |
| a surrender leaves Fallen cores | `PlayEvent` | `teamManager.setDuelSurrenderRestoresFallenCores` | `elimination.setDuelSurrenderRestoresFallenCores` |
| start hexes one hex closer | `PlayEvent` | `teamManager.setDuelFfaReducedStartDistance` | the same |

The calls keep their lines and their order. Beside them, untouched:
`inviteManager.enableSandboxJoinMode` at `PlayEvent`, and
`duelWorkerReferee.setStillCompeting`, whose test asks
`elimination.isActivePersonalTeam` from 4e-2.

### Tests and docs

No test builds a `TeamManager`, a `CoreCapture`, an `InviteManager`, a
`RoundEnd`, a `RoundTime`, a `Restart` or a `DiscordStatus`, and none
reaches into one or calls `Console.register` (searched in `tests/`:
`Extinction.round`, `teamManager`, `HexGrid`, `locationHexes`, the
constructors). `NoContestTest` and `WorkerSurrenderTest` build a `Referee`,
which this step does not touch. No test file changes; the nine
`test-*.ps1` stay nine. No doc changes; what `docs/GAMEPLAY.md` names is
collected for step 6.

`tests/round/` is new in 4e-1 and **not touched in 4e-2**. Three of its
files were changed between the two commits, by the proof's Coder, when
the proof was made stronger: `drive.js`, `scenes/hub-round.js`,
`scenes/hub-extinction.js`. The Coder of 4e-2 finds them as "Proving a
round" describes them and leaves them so.

### Expected differences

None, in all three lists and in both commits. `restructure/verify.sh` ends
with VERIFIED and `./check.sh` with GREEN.

- `inventory-before.txt`: every text and number of the old file arrives
  once. The new lines - constructors, setters, the heads of four
  `beginRound` pieces - hold no text and no number; nor do the deleted
  ones (`coreCapture()`, `RoundTime.logStatus()`).
- `smoke-before.txt`: no command is touched; console `round` keeps its
  text.
- `maps-before.txt`: every line stands. **`restructure/maps.ps1` needs no
  change.** From 4e-1 the list is the field `locationHexes` of the
  `HexGrid`, and the plugin holds that object in a field of its own
  (`hexGrid`), which is where the script looks. The list is filled by the
  same two `addAll` in the same order.
- The round proof, in 4e-2 as in 4e-1: six `ok` against the jar of step
  4d, with 3620, 1756, 347, 655, 397 and 422 lines, and `PASS`. No line
  of any transcript reads `not-found` or `in 2 places`, and every `state
  objects of the round:` reads `no class has more than one`. The whole
  of what a right run prints is in "Proving a round".
- **Not in any list:** a stack trace names the new classes.

### Proving a round

`tests/round/` plays the same scripted rounds on two jars - real dedicated
servers, booted as `restructure/smoke.ps1` boots them - and compares what
was said, what was logged and what the round's parts hold: once before
the first step and again after every step. It is the seventh check of
`restructure/verify.sh` and goes when `restructure/` goes.

It was built in 4e-1. The Reviewer of 4e-1 then showed that it passed a
wrong jar - `teamManager.beginRound(seed)` above `hexGrid.beginRound(...)`
in `generate()` - and it was made stronger before 4e-2 began: a start-up
block, three paused stretches, a third round on a map with fewer hexes, a
count of the round's objects, and a wider search for a field of state.
This section describes the proof as it is now.

**For 4e-2, in short:**

1. **4e-2 changes no file of `tests/round/`.** A scene that differs is a
   finding about the jar, never a reason to edit the helper or a scene; a
   proof that looks wrong is a question for the Chef. The first ten
   characters `git hash-object` gives: `2d5c7d3d62` for
   `tests/round/drive.js`, `72de078b5e` for `scenes/hub-round.js`,
   `734590aad3` for `scenes/hub-extinction.js`. `compare.ps1` and the four
   match scenes are those of the commit of 4e-1.
2. The helper finds every name it looks for on the jar of 4e-2 **without
   learning a new place** - the table under "Where a name is looked for".
3. The line `state objects of the round:` reads `no class has more than
   one` in every state of every scene, on both jars - "The objects line".
4. `hub-round` has 48 steps, `hub-extinction` 18; a step number in this
   plan or in a `DIFFERENT` line is a number of the tables below.
5. Three mistakes pass the proof and are the Reviewer's to read - the
   table of wrong jars.

**`tests/round/drive.js`** - loaded once by the console, runs inside the
server, the same file for both jars: whatever it looks for must be found
on the jar of step 4d as well. It names no class of the round:

| It needs | How |
|---|---|
| to be loaded | `js Vars.mods.getScripts().runConsole(new Fi("drive.js").readString())`, then the scene the same way. `eval` gives wrong variables on this server |
| a scripted player | `Player.create()` with a `NetConnection` of its own - `new JavaAdapter(NetConnection, {send: ..., close: ...}, "127.0.0.1")`, `uuid` set to `uuid-<name>` -, then what the game does at a join: `Vars.netServer.admins.updatePlayerJoined(uuid, address, name)`, `player.team(Vars.netServer.assignTeam(player))`, `NetServer.connectConfirm(player)`. The last adds the player, says `has connected` and fires `PlayerJoin`. Without the first the lock gate takes every join for a first one. The address is local, so the VPN scan never looks it up: no call leaves the machine |
| a player leaves, comes back | `NetServer.onDisconnect(player, "left")`; back as a new player and connection with the same uuid |
| the players after a world reload | the game has taken them out of `Groups.player`; `NetServer.connectConfirm(player)` again, in the order of the first joins - what a client does once it has the new world. The plugin's scan then gives them teams |
| a chat command | `Vars.netServer.clientCommands.handleMessage("/die", player)` |
| a console line | `ServerControl.instance.handler.handleMessage("round time 601")` |
| the game to stand still | console `pause on`, `pause off`. The plugin's pause tracking runs in the update trigger, which also runs while paused |
| a locked account | the part `playerLock`, found by the name of the plugin's field: `lock(uuid, name, "127.0.0.1", null, 1)` before the join |
| a core falls | `core.damage(attackerTeam, 1e9)` on the core at the hex centre: the game's own way from damage to the tile events |
| what one player reads | its connection's `send`: the text of `SendMessageCallPacket*` and `InfoMessageCallPacket`; a `MenuCallPacket` with its number, title and text; a kick with its reason; a connect with its address; other `Menu*`, `Kick*`, `Connect*` by name. Everything else is dropped, the HUD popups too |
| what everyone reads | the private field `provider` of `Vars.net` is replaced by a `java.lang.reflect.Proxy` that answers `getConnections()` with the scripted connections and hands every other call on |
| the log | from the first step on `arc.util.Log.logger` wrapped: level and text, a line from another thread marked `(another thread)`. Before the first step the server's own log file, `ServerControl.instance.currentLogFile`: the first round begins while the map is hosted, before the helper is loaded |
| the plugin's parts | the mod's main object; a part is an object the main object holds in a field of one of the plugin's own types. See "Where a name is looked for" |
| the clock to jump | console `round time <seconds>`. Extinction: 600000 taken off `ExtinctionWave`'s private `startedAtMillis` once it runs - it then eats 455 tiles a tick. Minute ten: the one waiting run of `arc.util.Time.runs` with more than 30000 ticks left gets `delay` 0 |
| the capture switch to matter | a core's `health` field written to 0 - not damaged - before a step that removes cores on purpose, and written back after it. The plugin hands a removed core on only when it has no health; with the switch on nothing follows, without it a capture starts |
| the moment of victory | its own listener on `GameOverEvent`, which the hub's victory handler fires: the sentence, the two flags and the winner as they are then |
| to wait | a step is followed by its condition, checked every tick of `Trigger.update`, which also runs while paused; never a bare time. Without a condition of its own: no hex is being captured and no building of a team that is out still stands, or the round is over. A condition that does not come within 120 seconds is written `TIMEOUT`, a step or a condition that throws `ERROR`; the state follows and the scene ends with `__FAILED__` |
| to end | the line `__DONE__`, then `Core.app.exit()`. The command file does not end in `exit`: the server reads to the end of its input and runs on |

**What a transcript holds.** Each scene writes `round.txt`. It begins
with one block before the first step, headed `== <scene>, start-up: what
the plugin logged before the first step`:

- every line of the server's log that carries `[EvictMapGenerator]`, from
  the server's start to the helper's first tick, in the log's order, the
  level letter kept, the timestamp dropped. **On the hub 17 lines:**
  `Loaded persistent settings`, `Loaded 0 synced admin(s).`, `Word filter
  armed`, `Applied rules.`, `Ban screen armed`, `Player lock armed (hub)`,
  `Created the secrets file`, the warning `VPN scan is on with ip-api
  only`, `VPN scan is on (ip-api)`, `Loaded. Code revision 1.15.32.`,
  `Next seed: 42`, `World loaded. Generating ...`, `Skipped per-tile
  client sync`, `Rebuilt vanilla world indexes`, `Team round initialized.
  ... neutralHexes=61`, `Done. seed=42 ...`, `Scheduled connected-player
  start assignment scan`. Then, under the line `sorted, their place in
  the log is not steady:`, three more in sorted order: `One-time stats
  repair done`, `Player data storage ready` - the database writes both
  from its own thread - and the first `metrics` line, which comes with
  the hub's first tick. Their text and their presence are compared, their
  place is not. **On a match server 15 lines,** all in order: no secrets
  file and no VPN lines, and `Duel worker loaded handshake ...` between
  `Done.` and `Scheduled`;
- the state, as after a step. On a match server it already holds the six
  switches: they are set at start-up and at `PlayEvent`.

Then for every step, in the order things happened: the head `== <scene>,
step N: <title>`; what the step did (`alice joins`, `alice > /die`,
`console > round time 601`, `the core at (0,4) is destroyed by #11`);
each line a player read, with the player; each log line with its level;
the `GameOverEvent` line; and the state:

- `state <name> = ` for 32 fields by name - every field of "The state"
  but the object `coreCapture` and a hex's own fields, then
  `firstJoinByPlayerUuid` (its keys) and `InviteManager`'s `joinRequests`
  and `claimedOrderByPlayerUuid` -, maps and sets in their own order; a
  hex list as its size and a checksum; the team generator as a checksum
  of its bytes, so a draw too many or too few shows in the step it is
  made; a handler or a reference as `null` or `set`;
- `state invites:` the counter and the sandbox switch; `state wave:`
  running, triggered, the next warning;
- `state objects of the round:`, see "The objects line";
- `hexes: N of M are Fallen's and untouched; the others:` and for every
  other hex its owner, capture, extinct flag and core;
- every scripted player's team, whether the game lists them, admin, name;
- `game:` paused, game over, the number of players; on a match server
  the match's state, its mode, the participants and who is out.

**Masked,** because a clock decides them: the digits in `Round time:`,
`first-join time:`, `time = ` and `Prepared random seed`; the date line of
a result file; the clock's three fields are written as `zero` or `set`.
No mask meets a start-up line. **Dropped:** from the first step on the
`metrics` line, which comes once a minute; the helper's own `__ROUND__`
marks.

**Where a name is looked for.** Two rules, and they differ:

- **A field of state** is looked for by its name in every part, and in
  every object of a class of `Extinction.round` - a class of its own, not
  one nested in another - that can be reached from the main object, from
  object to object through the fields of the plugin's own classes, what a
  lambda holds included. Found once: its value. Not found: `not-found`.
  Found more than once: `in N places - <class>: <value> ...`, every place.
- **A question** is asked by the name of a public method, and only of the
  parts - the objects the main object holds itself. No part has it:
  `not-found`. More than one: `in N places - <classes>`.

`compare.ps1` fails a scene on any `not-found`; an `in N places` differs
from the old jar's line and fails that way. Every name the helper and the
scenes look for, and where it lives on each jar:

| Looked for | As | On the jar of step 4d | After 4e-1 | After 4e-2 | After 4e-2 the plugin holds it in |
|---|---|---|---|---|---|
| `compactStatus`, `displayTeam`, `isLeader`, `leaderUuidOf`, `playerUuidsForTeam`, `isPersonalRoundPlayer` | question | `TeamManager` | `TeamManager` | `TeamManager` | `teamManager` |
| `isActivePersonalTeam` | question | `TeamManager` | `TeamManager` | `Elimination` | `elimination` |
| `earlyEndStatus`, `eligibleEarlyEndTeam` | question | `TeamManager` | `TeamManager` | `RoundEnd` | `roundEnd` |
| `roundSerial`, `isRoundActiveForSystems` | question | `TeamManager` | `RoundTime` | `RoundTime` | `roundTime` |
| `snapshotSlotCores`, `isWithinOneHexOfOwnedCore`, `closestEnemyCore` | question | `TeamManager` | `HexGrid` | `HexGrid` | `hexGrid` |
| `finishExtinction` (`hub-extinction`, step 18) | question | `TeamManager` | `TeamManager` | `RoundEnd` | `roundEnd` |
| `stateName`, `matchMode`, `participantUuids`, `outUuids` (match server: the `game:` line, and `stateName` in a condition) | question | `Referee` | `Referee` | `Referee` | `duelWorkerReferee` |
| `slots`, `locationHexes`, `maximumOwnedHexesByTeamId` | field | `TeamManager` | `HexGrid` | `HexGrid` | `hexGrid` |
| `roundActive`, `resetting`, `roundSerial`, `roundStartedAtMillis`, `roundPausedMillis`, `pauseStartedAtMillis` | field | `TeamManager` | `RoundTime` | `RoundTime` | `roundTime` |
| `firstJoinByPlayerUuid` | field | `RoundTime` | `RoundTime` | `RoundTime` | `roundTime` |
| `teamIdByPlayerUuid`, `playerNameByTeamId`, `leaderUuidByTeamId`, `usedPersonalTeamIds`, `personalTeamCreationOrder`, `random`, `roundActivated`, `minimumStartDistance`, `teammateUuidsResolver` | field | `TeamManager` | `TeamManager` | `TeamManager` | `teamManager` |
| `eliminatedTeamIds`, `claimTeamIdByPlayerUuid`, `capturesByDefenderTeamId`, `duelMode`, `duelSurrenderRestoresFallenCores`, `duelEliminationHandler`, `inviteManager` | field | `TeamManager` | `TeamManager` | `Elimination` | `elimination` |
| `lastVictoryDescription`, `victoryHandler`, `duelMinimumTeams` | field | `TeamManager` | `TeamManager` | `RoundEnd` | `roundEnd` |
| `suppressCoreChangeEvents` | field | `TeamManager` | `TeamManager` | `CoreCapture` | `coreCapture` |
| `joinRequests`, `claimedOrderByPlayerUuid`; beside `joinRequests` its `sequence` and `sandboxJoinMode` | field | `InviteManager` | `InviteManager` | `InviteManager` | `inviteManager` |
| `startedAtMillis`; beside it `running`, `triggered`, `nextWarning` | field | `ExtinctionWave` | `ExtinctionWave` | `ExtinctionWave` | `extinctionWave` |
| the part `playerLock`, to lock an account | the plugin's own field | - | - | - | `playerLock` |

So after 4e-2 every name is found once, on both jars, and `drive.js`
learns no new place. That rests on three things this plan orders anyway,
and the Coder keeps them:

- the plugin holds `teamManager`, `elimination`, `roundEnd`, `roundTime`,
  `hexGrid` and `coreCapture` in fields of its own ("Who is built when").
  A question's owner that only another part held would read `not-found`;
- every method of the table moves with its `public` and exists once. A
  forwarder left behind - `TeamManager.isActivePersonalTeam` handing on to
  `elimination` - reads `in 2 places - TeamManager, Elimination`;
- a field moves, it is not copied, and no new field takes a name of the
  table. The new fields of 4e-2 are called `roundTime`, `hexGrid`,
  `coreCapture`, `teamManager`, `elimination` and `roundEnd`; the one
  name that is both a field of the plugin and a name of the table,
  `inviteManager`, is looked for in the parts, not in the plugin itself,
  and after 4e-2 only `Elimination` has it.

**The objects line.** `state objects of the round:` counts, among
everything that can be reached from the main object, the objects of each
class of `Extinction.round` that is not nested, and names the classes
that have more than one: `2 x HexGrid`. It cannot name the classes with
one object, because which classes there are changes from jar to jar. On
a right jar it reads `no class has more than one`, in all 101 states of
the six scenes (49, 19, 6, 12, 7 and 8).

**4e-2 as planned never makes a second object, so right code does not
trip the line.** Ten classes of the round have objects after it:
`RoundTime`, `HexGrid`, `CoreCapture`, `TeamManager`, `Elimination`,
`Attrition`, `InviteManager`, `RoundEnd`, `ExtinctionWave` and
`FullAssault`. Each is built by one `new` in the plugin's field block
and nowhere else. `TeamManager` stops building the `CoreCapture` and is
handed the plugin's; `TeamColors`, `HexGeometry`, `Rules` and
`StartLoadout` are never built. Anything else in that line is a mistake:
`2 x CoreCapture` says `TeamManager` still builds its own, and `state
suppressCoreChangeEvents` then reads `in 2 places`.

**`tests/round/scenes/`** - one file per server start, each a list of
steps. Every server gets `config roundExtraTime 3` and `oregen seed 42`
before `host`; alice joins first, bob second. The map is a plain
1024x1024 one that `compare.ps1` makes first, with
`duel.worker.map=integration` in the settings file so the next round is
pinned to it.

| Scene | Server | Steps | Lines of `round.txt` | Rounds: seed, hexes with a core |
|---|---|---|---|---|
| `hub-round` | hub | 48 | 3620 | 42: 61; 777: 61; 55: 55 |
| `hub-extinction` | hub | 18 | 1756 | 42: 61; 777: 61; 3: 59 |
| `match-1v1` | match server, `mode=1v1`: alice against bob, carol watches | 5 | 347 | 42: 61 |
| `match-ffa` | match server, `mode=ffa`: alice, bob and carol; dave, who is not in the file, watches | 11 | 655 | 42: 61 |
| `match-teams` | match server, `mode=teams`: alice and bob against carol and dave | 6 | 397 | 42: 61 |
| `match-sandbox` | match server, `mode=sandbox`: alice owns the room, bob and carol are guests | 7 | 422 | 42: 61 |

The third round of the two hub scenes had seed 4242 when 4e-1 was
committed. Seeds 55 and 3 give fewer hexes with a core than the round
before, so a count left over from the round before shows.

`hub-round`, 48 steps:

| Steps | Plays |
|---|---|
| 1-6 | alice, bob, carol, dave, erin and frank join, one step each |
| 7-8 | bob leaves; comes back under the name `bobby` |
| 9-10 | the account `mallory` is locked, then joins; types `/time` |
| 11 | `/time`, `/die` in the first ten minutes, `/over` too early, `/invite` with nothing to show |
| 12-14 | console `pause on`; `/time` while the game is paused; `pause off` |
| 15 | alice and carol each take a Fallen core |
| 16 | the questions, and the two with a unit for alice and for bob |
| 17 | minute ten: the `Playing:` line |
| 18-21 | alice destroys frank's only core; frank leaves; comes back; `/invite` from both sides, the leader lets him in, his `/die` |
| 22 | `round time 601`, console `round`, `round time` |
| 23-24 | `pause on`, `pause off` a second time: `round time N` puts the paused time back to zero, on both jars, so it is set again here |
| 25 | erin surrenders with no core lost, her own core without health |
| 26-27 | erin leaves and comes back; Fallen and free, she asks two teams, dave lets her in |
| 28-29 | dave destroys the core carol took; carol surrenders and is claimed by dave |
| 30-32 | dave's team is destroyed by two others in turn, first bob, then alice with its last core; alice looks at her claims, the questions |
| 33 | alice, whose team holds three claims, surrenders with nobody to claim it |
| 34-35 | grace joins while every Fallen core stands without health; heidi joins |
| 36-37 | grace destroys heidi's only core and bob takes 29 Fallen cores at once; `/over` refused for bob while a rival stands and for a Fallen player while no team qualifies, `/invite`, the questions |
| 38 | Fallen destroys both cores of grace's team, which holds a claim: nobody claims it |
| 39 | dave, erin, frank, grace and heidi leave |
| 40 | `pause on` a third time; it is still on when the round changes |
| 41 | `/over` by a Fallen player ends the round for bob; `oregen seed 777`; round 2 begins |
| 42-44 | everyone has the new world; console `free mallory`; the questions, with a unit for carol |
| 45 | alice takes every other core at once, bob's first: the round is decided before any new core stands |
| 46-48 | `oregen seed 55`, round 3 begins on 55 hexes; everyone has the new world; console `round` |

Reaches: of order 2 the new player, the remembered one with each of its
three lines (steps 8, 20, 26), the locked account and its release, the
scan after a reload; order 3; order 4 but for the four pieces named
under "What it cannot see"; order 5, first and second column, with and
without a claimant, the tie, a claim handed on and dropped; order 6,
first and second path; order 1 twice more - once while the game is
paused with both pause clocks set, once on fewer hexes.

`hub-extinction`, 18 steps:

| Steps | Plays |
|---|---|
| 1-5 | alice, bob and carol join; six more in one step, the map is full; judy joins and finds no safe hex |
| 6-9 | `round time 4800`, `5100`, `5340`, `5400`: the three warnings, then the wave begins |
| 10 | the wave, hurried: every team is consumed and Fallen wins |
| 11-12 | `oregen seed 777`, round 2 begins; everyone has the new world |
| 13 | alice takes the centre core, ivan destroys bob's only core and so holds a claim |
| 14-15 | `round time 5400` at once: the three warnings a tick apart, then the wave; hurried, alice holds the last hex and wins |
| 16-17 | `oregen seed 3`, round 3 begins on 59 hexes; everyone has the new world |
| 18 | `finishExtinction` asked directly with alice's team |

Reaches: `No safe starting hex ...`; the three warnings; order 5, third
column, with a claim dropped (step 15); order 6, third path with Fallen
(step 10) and, asked directly, with a team (step 18). In round 2 the
team at the centre wins by the first path while the wave runs. **Not
reached: the switch around the wave.** No core is put without health in
the wave's way: the wave declares a hex extinct before it touches the
hex's core, and the core of an extinct hex is no capture either way.

The four match scenes:

| Scene | Steps, in order | Reaches |
|---|---|---|
| `match-1v1` | 1 alice joins and takes a Fallen core before the gate freezes the game; 2 bob joins, the countdown begins; 3 carol joins as a spectator, the match starts; 4 `/over` by a player, `/invite` and `/die` by the spectator, the questions; 5 bob surrenders, the result file | the match-server switch alone, two teams needed, no Fallen cores after a surrender: the hexes go to nobody, Fallen's cores do not count, the other wins |
| `match-ffa` | 1 alice joins; 2 bob joins; 3 dave joins as a spectator; 4 carol joins, the match starts; 5 `/over`, the questions, a unit for bob; 6 carol surrenders; 7 bob, still in play, leaves: the match pauses; 8 bob comes back; 9 carol, who is out, leaves: no pause; 10 alice destroys bob's core and wins with Fallen cores standing; 11 the result file | all six switches but the team mates: the closer start, Fallen cores back after a surrender, the wiped team made spectators, the pause for a team still in play, victory with Fallen cores standing; the result file |
| `match-teams` | 1 alice joins; 2 bob joins his team mate's team; 3 carol joins and claims the second hex; 4 dave joins his team mate's team, the match starts; 5 the questions, a unit for bob; 6 dave, not the leader, surrenders, the result file | the team-mate switch; a team of two out at once |
| `match-sandbox` | 1 alice joins; 2 bob joins as a guest; 3 carol joins as a guest; 4 bob asks with `/invite`, alice lets him in; 5 alice takes a Fallen core; 6 `/die` by a guest who was let in and by one who was not, the questions; 7 alice ends the sandbox with `/die`, the result file | a spectator joins a team; no victory ever |

"The questions" in a step are the fourteen of the table's first five
rows, asked for Fallen, for team 0, for every personal team and for
every scripted player; the two with a unit are asked for a unit set down
in an own hex, a neighbour's, a filled hex and two hexes away.

A match server is started with `-Devict.duelWorker=true` from a handshake
file `duel.properties`, as `restructure/smoke.ps1` writes one: `mode`,
`label`, `team.count`, one `team.<n>` per roster with its uuids, one
`name.<uuid>` each, `hub.ip`, `hub.port`. It runs two folders below its
scene's folder (`.../duel-workers/duel-1/`), because it reads the hub's
files two levels up. It may end itself five seconds after a result: its
scene writes `__DONE__` before that.

**`tests/round/compare.ps1`** - the frame of `tests/data-file/compare.ps1`
with its three parameters. `-OldCommit` is the commit of step 4d,
`70fbfa0545c6306e1d7203eec37665f539c88c0a`, in both commits of this step;
the old jar is built from it once and kept in
`build/round/before-<hash>/`. For each run a fresh folder
`build/round/<guid>/`, with `old/<scene>/` and `new/<scene>/` in it. The
two jars play a scene side by side, each on its own port. It compares
`round.txt`, old against new, byte for byte, prints `ok` or `DIFFERENT`
for every scene - with the first differing line and the step it stands
in -, and ends with 1 on a difference, on a missing `__DONE__`, and on a
`TIMEOUT`, an `ERROR` or a `not-found` on either side. All six scenes on
both jars take about 160 seconds.

```bash
pwsh -NoProfile -File tests/round/compare.ps1
```

`restructure/verify.sh` runs exactly this and keeps what it prints in
`build/verify/round.log`. A right run of 4e-2 prints, apart from the
paths:

```text
Java ...
Old jar: ... (built from commit 70fbfa0545c6306e1d7203eec37665f539c88c0a; has no Elimination)
New jar: ... (has Elimination)
  ok         hub-round (3620 lines)
  ok         hub-extinction (1756 lines)
  ok         match-1v1 (347 lines)
  ok         match-ffa (655 lines)
  ok         match-teams (397 lines)
  ok         match-sandbox (422 lines)
Outputs: ...
PASS: 6 scenes, both jars play the round alike
```

The six numbers are the old jar's and do not move while `tests/round/`
is not touched; `has Elimination` says the new jar is the one of 4e-2.
To tell a wobble from a difference, play the old jar against itself -
it must pass:

```bash
pwsh -NoProfile -File tests/round/compare.ps1 -New build/round/before-70fbfa0545c6306e1d7203eec37665f539c88c0a/build/libs/EvictMapGenerator.jar
```

Tried by the proof's Coder before 4e-2 began: the old jar against itself
three times, six `ok` each time and the same bytes; the old jar against
the jar of 4e-1, six `ok`; steady with twelve servers at once, with
every step lingering 7 and 40 ticks longer, and with the game clock at a
quarter tick a frame.

**Must show** on the old jar, and does: in `hub-round` alice is team #11
on hex (0,3), bob #10 on (7,5), carol #113 on (0,8) (steps 1 to 3); in
round 2, seed 777, alice #128 on (7,7), bob #50 on (7,3), carol #20 on
(0,5) (step 42); in round 3, seed 55, alice #110 on (4,0), bob #12 on
(4,8), carol #76 on (0,5) (step 47); in `match-ffa` alice #11 on (0,3),
bob #29 on (0,1), carol #92 on (7,5). At an elimination (step 18) the
loser reads `Your team was eliminated ...`, then `You were claimed by
...`, then everyone reads `... has been eliminated by ...`, then the log
line.

**A proof that sees nothing passes as well.** The proof's Coder built 33
jars with one mistake each - 23 for the proof as 4e-1 committed it, ten
more after it was made stronger, some of those once on the jar of step
4d and once on the jar of 4e-1 - and played each against the right jar.
`Elimination` does not exist yet, so a mistake of 4e-2 was made where its
lines stand today. 30 fail the proof:

| Wrong jar | Shows in |
|---|---|
| the team number drawn before the start hex | step 3 of both hub scenes, carol's hex and number; `match-ffa` step 2 |
| the hexes begin their round behind the teams in `generate()` - the Reviewer's jar | the start-up block of all six scenes: `Team round initialized. ... neutralHexes=0` for `61`; and, by the Coder's report, round 3 of both hub scenes, the 61 of the round before for 55 and 59 |
| the round's start not set anew | the start-up state of all six scenes: `roundStartedAtMillis = zero` for `set` |
| `resetting` not cleared at a new round | the `Done.` line of round 2, then the scene stops: `hub-round` step 41, `hub-extinction` step 11 |
| the paused time, or the start of a pause, not put back to zero at a new round | `hub-round` step 41: `state roundPausedMillis = set` for `zero` |
| a second `HexGrid` built and handed to `Attrition` - on the jar of step 4d, where the hexes were `TeamManager`'s, a second `TeamManager` | the start-up state of all six scenes: `state slots = in 2 places - HexGrid: 61 hexes ...` and a second `HexGrid: 0 hexes`, `state objects of the round: 2 x HexGrid` |
| the eliminated teams, the claims and the core kills not cleared at a new round - `elimination.beginRound()` missing | `state eliminatedTeamIds` when round 2 begins: `hub-round` step 41, `hub-extinction` step 11 |
| `roundTime.startRound()` behind `roundEnd.beginRound()` | `hub-round` step 17: no `Playing:` line at minute ten |
| the victory check before the elimination in `CoreCapture` | `hub-round` step 45, `match-ffa` step 10: the winner's line before the loser's |
| the invites told before the claims are handed on or dropped | `state claimedOrderByPlayerUuid` keeps what it should have lost: by the last core `hub-round` step 38, by surrender step 33, by Extinction `hub-extinction` step 15 |
| the sentence written behind `victoryHandler.get` | the `GameOverEvent` line: by conquest `hub-round` step 45 and `hub-extinction` step 15, by `/over` `hub-round` step 41, by Extinction `hub-extinction` step 10 |
| the switch not set in `claimCore` | `hub-round` step 34: `Core destroyed at hex (0,3). defender=#14 attacker=#14.` |
| the switch set neither in `surrenderTeam` nor in `clearSurrenderedTeamAssets` | `hub-round` step 25: `Core destroyed at hex (6,8). defender=#61 attacker=#61.` |
| one of the six match-server switches not set | the start-up state of the match scenes: `duelMode`, `teammateUuidsResolver` and `duelEliminationHandler` in all four; `duelMinimumTeams` in `match-ffa` and `match-sandbox`; `duelSurrenderRestoresFallenCores` in `match-ffa` and `match-teams`; `minimumStartDistance` in `match-ffa` |
| the player map keeps the order of its entries - not a `HashMap` | step 2 of every scene: `state teamIdByPlayerUuid` in another order |
| a unit's hex looked up in `slots`, not in `locationHexes` | `hub-round` step 16, `match-teams` step 5: the unit on a filled hex |

**Three pass it.** No scene tells them from the right jar:

| Wrong jar | Why nothing shows | What sees it instead |
|---|---|---|
| the switch lost in `surrenderTeam` alone (old lines 1063, 1072) | the pair in `clearSurrenderedTeamAssets` still covers the removal of step 25 | comparison 1 of "What the Reviewer compares" prints a lost line; the search no longer finds 19 lines; the Reviewer reads the four lines |
| the switch lost in `clearSurrenderedTeamAssets` alone (old lines 1192, 1222) | the pair in `surrenderTeam` covers it | the same |
| the switch not set around the wave (`ExtinctionWave.convert`, its lines 210, 211, 223) | a hex is extinct before the wave reaches its core, and the core of an extinct hex is no capture either way | the same; the Reviewer reads the three lines |

**And a fourth, found by the Reviewer of 4e-2:** `elimination.beginRound();`
behind `assignConnectedPlayersAndRecordStats();` in the plugin's
`generate()` - six `ok`. At a round change the game has emptied its player
list before `generate()` runs, so the scan in it meets nobody; and no
scene regenerates in place (console `oregen gen` with players connected),
the one case in which that scan hands out teams - on the wrong jar while
the old round's eliminated teams are still listed, and two of its lines
read that list (`chooseUnusedPersonalTeamId`, `registeredTeammateTeam`). The same goes for any other place of the
scan's line in that list. The commit of 4e-2 has both lines in their
places - 810, the second of the list, and 820, the last; its Reviewer
read them. From step 4f on a text comparison prints the list in the order
of the file (step 4f, comparison 3). Why no scene step was built: step
4f, "Not built, and what stands in its place", item 3.

Not tried, but read off the helper: `TeamManager` still building its own
`CoreCapture` gives `2 x CoreCapture`; a forwarding method left behind
gives `in 2 places` on its question; a field copied, not moved, gives `in
2 places` on its state line.

**What it cannot see.** By the way it looks:

- what goes to a client beyond chat lines, dialogs and the lock menu:
  tiles, units, cores as the client draws them;
- a real connection: the connect packet, the ban screen, a VPN verdict
  that takes time - the half-second hold of the lock gate is not reached;
- the value of any clock: the three clock fields are `zero` or `set` and
  `/time` is masked. The paused stretches prove that both pause clocks
  begin a new round at zero, not that the round time is counted right;
- a second copy of a piece of state kept under another field name;
- an object reached only through a list, a map, an array, a static field
  or an object of the game;
- a second object of a class outside `Extinction.round`, or of a nested
  class, unless the main object holds it itself;
- which of two objects a caller was handed - the line only says that
  there are two -, and a missing object: the line names only classes
  with more than one;
- the place of the hub's three unsteady start-up lines; a start-up line
  without the `[EvictMapGenerator]` tag - there is none today;
- chat filters; menu numbers but the lock menu's; files other than
  `result.properties`;
- the rest of a scene once a field of state is found in two places: the
  next condition throws (`TypeError: Cannot call method "toArray" of
  undefined`) and the scene ends at its first step. The `in N places`
  line with every place is written before that, so the cause shows; the
  later steps of that run do not. Left so on purpose: step 4f, "Not
  built", item 4.

By what the scenes play:

- a regeneration in place, console `oregen gen` with players connected -
  the one case in which the scan inside `generate()` meets a player: the
  fourth wrong jar above;
- four pieces of `CoreCapture` no scene reaches: a blocked centre tile
  with its ten retries, the hex given up, a core that is not gone one
  tick after its event (lines 130-146), a missing centre tile. Of their
  lines only 131 changes, by `roundTime.` twice, in 4e-1;
- the capture switch around the wave, and one of the two switch pairs of
  a surrender: the table above;
- `ExtinctionWave.finish()` itself: the wave judges the round when its
  last ring of hexes dies, and a team at the centre has won by then.
  What it calls is asked directly in `hub-extinction`, step 18;
- the tie of two teams that could both end a round early; a tie in core
  kills in which the last attacker is not among the tied;
- whether a surrender kills units: no scene has any;
- on a match server, the still-in-play test answering no: in `match-ffa`
  the player who is out has left the roster before she leaves (step 9);
- attrition's dice and `/fullassault` as a whole - only the two questions
  they ask of the hexes;
- `TrainingRestart`, `Restart`, `DiscordStatus`; a Training, a Ranked or
  a Random Teams match; the hub's round-end report beyond its sentence.

Of the lines 4e-2 changes, the proof cannot judge these: the four switch
lines of the surrender, of which it needs only one pair; the three of
the wave; `ExtinctionWave` line 282, `roundEnd.finishExtinction(` inside
`finish()`, which no scene runs; the plugin's line 933,
`roundEnd.lastVictoryDescription()` in the round-end report, whose text
goes to Discord. The compiler stands behind the last two - the old
method is gone from `TeamManager` - and the text comparison behind the
switch lines; the Reviewer reads all of them.

**Later steps.** Whoever changes a file of `tests/round/` changes what a
transcript holds: the three hash values above, the eight in step 4f
("Callers, tests, docs") and the six line counts are then written anew,
after the old jar has played itself three times with the same bytes. Step
4f changes none of them. The start-up block holds the plugin's start-up
lines in their order on both roles: step 4f, which edits start-up, is
measured by them - see "What proves it" in its plan. Step 5 renames methods
and fields the helper looks for by name (`isRoundActiveForSystems`
first), and the helper tells a class of the round by its package
`Extinction.round`: the plan of step 5 says how the helper learns the
new names, or ends the proof before it. The block also holds `Loaded.
Code revision 1.15.32.` unmasked: when step 7 sets the new version, all
six scenes differ in that one line, and its plan says so.

### What the Reviewer compares

For each commit against the commit before it. Access words and the names
in front are left out; with that, every moved line is the old line. The
commands are written for 4e-2. For 4e-1: `TeamColors` stands in place of
`Elimination` in the second list of comparison 1, the `Elimination` block
of comparison 2 is left out, and its last line reads `old TeamManager`
alone.

```bash
mkdir -p build/verify
norm() { tr -d '\r' | sed -E 's/\b(public|private|static|final) //g; s/\b(roundTime|hexGrid|coreCapture|teamManager|elimination|roundEnd|team|TeamManager)\.//g'; }
flat() { norm | sed -E 's/^[ \t]+//' | grep -vE '^$|^import |^package ' | LC_ALL=C sort; }
old() { git show HEAD:src/Extinction/round/$1.java; }

# 1 - nothing lost, nothing from nowhere
for f in TeamManager TeamColors CoreCapture InviteManager RoundEnd RoundTime HexGrid ExtinctionWave; do old $f; done | flat > build/verify/4e-old.txt
cat src/Extinction/round/{TeamManager,Elimination,CoreCapture,InviteManager,RoundEnd,RoundTime,HexGrid,ExtinctionWave}.java | flat > build/verify/4e-new.txt
LC_ALL=C comm -23 build/verify/4e-old.txt build/verify/4e-new.txt
LC_ALL=C comm -13 build/verify/4e-old.txt build/verify/4e-new.txt

# 2 - what a file gained is text of the old TeamManager, in the old order
for f in HexGrid RoundTime RoundEnd InviteManager CoreCapture; do
    echo "== $f"
    diff <(old $f | norm) <(norm < src/Extinction/round/$f.java) | grep '^>' | sed 's/^> //' > build/verify/4e-gained.txt
    diff <(old TeamManager | norm) build/verify/4e-gained.txt | grep '^>' | grep -vE '^> *$|^> *\}$'
done
echo "== Elimination"
diff <(old TeamManager | norm) <(norm < src/Extinction/round/Elimination.java) | grep '^>' | grep -vE '^> *$|^> *\}$|^> import |^> package '
echo "== TeamManager"
diff <({ old TeamManager; old TeamColors; } | norm) <(norm < src/Extinction/round/TeamManager.java) | grep '^>' | grep -vE '^> *$|^> *\}$'
```

The first `comm` prints only what this plan names as deleted or rewritten:
the old constructors and the fields that held a `TeamManager`; the head of
the old `beginRound`; of `TeamManager` line 130 in 4e-1, lines 127-129 and
1887-1891 in 4e-2; of `RoundTime` its lines 1 and 78-82; of `RoundEnd` its
line 1; bare braces. The second `comm` and comparison 2 print only: the
two new first lines and `Elimination`'s; the new fields, constructors and
setters; the heads and comments of `startRound` and of the three
`beginRound` pieces; bare braces. Lines that only got a name in front do
not show at all.

| Search | Finds |
|---|---|
| `grep -rn "new Random\|Collections.shuffle" src/Extinction/round` | four lines, all in `TeamManager.java` after 4e-2 (three there and one in `TeamColors.java` before) |
| `grep -rn "suppressCoreChangeEvents\|CaptureSuppressed" src/Extinction` | 19 lines as today: after 4e-2 `CoreCapture` 9, `Elimination` 4, `TeamManager` 3, `ExtinctionWave` 3 |
| `grep -rn "victoryHandler.get\|lastVictoryDescription =" src/Extinction` | seven lines, after 4e-2 all in `RoundEnd`: in each path the sentence above the handler |
| `grep -rn "eliminatedTeamIds.add\|handleTeamEliminated(" src/Extinction` | seven lines: after 4e-2 six in `Elimination`, one in `InviteManager` |
| `grep -rn "new HashMap\|new HashSet" src/Extinction/round/{TeamManager,Elimination,HexGrid}.java` | the nine lines of `TeamManager` today - eight fields, one in `recordCoreDestruction` - each `HashMap` or `HashSet` as before, and the one of `HexGeometry` |
| `grep -rn "^ *Log\.\(info\|err\|warn\)(" src/Extinction/round` | the 16 of `TeamManager` today: after 4e-2 7 stay, 5 in `Elimination`, 4 in `RoundEnd`; `CoreCapture`'s 11 untouched |
| `grep -n "setElimination\|setRoundEnd\|setInviteManager\|setDuelMode" src/Extinction/EvictMapPlugin.java` | after 4e-2 the six lines of `bootstrap()`, nothing else |
| `grep -rn "Time.run" src/Extinction/round` | seven lines as today: five calls and a comment in `CoreCapture`, one call in `RoundEnd` |
| `grep -rn "coreCapture()\|roundTime.logStatus" src tests` | nothing after 4e-2 |
| `git status --short src tests` | 4e-1: `tests/round/` new; changed `TeamManager`, `HexGrid`, `RoundTime`, `CoreCapture`, `InviteManager`, `RoundEnd`, `ExtinctionWave`, `Attrition`, `FullAssault`, `TrainingRestart`, `Restart`, `DiscordStatus`, `Console`, the plugin. 4e-2: `Elimination` new, `TeamColors` deleted; changed `TeamManager`, `CoreCapture`, `InviteManager`, `RoundEnd`, `ExtinctionWave`, the plugin. No other file - but `tests/round/drive.js`, `scenes/hub-round.js` and `scenes/hub-extinction.js` show as changed for as long as the stronger proof is not committed: they are the proof Coder's work, not this step's |
| `git hash-object tests/round/drive.js tests/round/scenes/hub-round.js tests/round/scenes/hub-extinction.js` | in 4e-2, committed or not: three lines that begin `2d5c7d3d62`, `72de078b5e`, `734590aad3`. Anything else: the proof was edited while the step was built |

Then by eye, in this order: the plugin's `generate()`, its field block and
`bootstrap()`; the three paths of order 5 and the three of order 6 in
their new files against the tables above; `claimCore`. And in 4e-2 the
lines the round proof cannot judge ("Proving a round", the three wrong
jars that pass): the four switch lines of the surrender - old lines 1063
and 1072 in `surrenderTeam`, 1192 and 1222 in
`clearSurrenderedTeamAssets`, each there, each with `coreCapture.` in
front, `true` before and `false` in the `finally`; the three of
`ExtinctionWave.convert`, its lines 210, 211 and 223; line 282 of
`ExtinctionWave`; line 933 of the plugin.

### Where it could go wrong without anyone noticing

1. **The capture switch: nine lines in three methods.** `claimCore` keeps
   the old value and puts it back; `surrenderTeam` and
   `clearSurrenderedTeamAssets` set `true` and afterwards `false`, the
   inner one before the Fallen cores are placed. Each line gets
   `coreCapture.` in front and nothing else: they are not made alike and
   not turned into calls of `setCaptureSuppressed`. The plugin hands
   `CoreCapture` only cores without health, so in an ordinary round the
   switch hardly ever decides anything, and the round proof has two steps
   that make it decide: `hub-round` step 34 for `claimCore`, step 25 for
   the surrender. Step 25 stays quiet as long as **one** of the
   surrender's two pairs is there, and no step sees the three lines
   around the wave in `ExtinctionWave.convert`: a line lost there passes
   the proof. The text comparison and the count of 19 lines see it; the
   Reviewer reads those seven lines, four of the surrender and three of
   the wave.
2. **`roundTime.startRound()` and `roundTime.beginRound()` are two calls**
   in two places of the list; see order 1.
3. **A reference that is never set** fails loudly at its first use. One
   that is set on the wrong part cannot happen for the four new setters -
   each exists once - but can for the switches: `setDuelMode` must reach
   `Elimination`, `setDuelMinimumTeams` `RoundEnd`. On the hub neither
   shows; the four match scenes show all six switches in the state before
   their first step.
4. **`duelMode` has one home.** `RoundEnd` reads `elimination.duelMode` in
   two lines and keeps its own `duelWorker` for `/die` and `/over`. If the
   two lines read `duelWorker` instead, everything works - and the switch
   has two homes.
5. **The order in a path of orders 5 and 6** is kept by moving each method
   whole. `roundEnd.checkVictory()` stays the last statement of
   `surrenderTeam`, inside `Elimination`; `victoryHandler.get` stays the
   last statement of each victory path.
6. **`HashMap` stays `HashMap`.** The order of `teamIdByPlayerUuid` is the
   order in which a team's players are told they are out, and the order
   of the claimed players in a leader's `/invite` list; the order of a
   team's core-kill counts decides a tie when the last attacker is not in
   it. The round proof sees the first - the player map is written out
   after every step - and not the second: no scene plays such a tie, and
   the one map of core kills with two entries reads the same in either
   order. For the map made in `recordCoreDestruction` the search for `new
   HashMap` is the only check.
7. **Near twins in `HexGrid`:** `slots` and `locationHexes`,
   `effectiveOwnerTeamId` and `effectiveCoreOwnerTeamId`, `closestHexSlot`
   and `closestHexSlotIncludingExtinct`. Each is moved whole, never
   retyped. A unit's hex is looked up in `locationHexes`, a core's in
   `slots`.
8. **The generator.** One field, made in `Teams.beginRound(seed)`; start
   hex, then team number; see order 3.
9. **Console `round`:** the team lines first, then `time = N`.
10. **`Log` stays `Log`** with the prefix typed out, in all 16 calls. The
    stage names in the plugin's `guarded(...)` calls are log text and
    stand.
11. **The plugin's fields.** `roundTime` moves up, `roundEnd` moves above
    `extinctionWave`, three are new. No field that registers anything
    moves. `shared/Dialogs` registers a menu in its static initialiser:
    no file of this step names it.
12. **An editor's help.** "Move method", "make static", "encapsulate
    field" and "optimise imports" rewrite more than they say. `git diff`
    of `TeamManager` must show only removed blocks and the lines of the
    list.

### Left as it is, on purpose

- **Fields reached from a neighbour file.** `Elimination` and
  `InviteManager` write `Teams`' player map; `Teams` and `InviteManager`
  read and write `Elimination`'s claims; `RoundEnd` sets `RoundTime`'s two
  flags; three files set `CoreCapture`'s switch. Each field has one home.
  A method on the owner for each of these writes would be cleaner and is
  a rewrite of the lines this step wants untouched: a change of its own,
  with the round proof to check it.
- **Five references set in `bootstrap()`.** The price of seven owners that
  call each other. `Teams`' three reads of `Elimination` are the cheapest
  to remove later.
- **Nobody calls** `belongsToCollapsedHex` (with
  `EXTINCTION_HEX_RADIUS_SQUARED` and `closestHexSlotIncludingExtinct`)
  and `gridDistanceFromCenter`. They move with the hexes; removing them
  is the owner's word.
- **`roundActivated`** says the same as "a personal team was made this
  round". Kept as a flag of its own.
- **Names.** `isRoundActiveForSystems`, `announceEliminationIfNeeded`,
  the `duel...` switches, `TeamManager` and `InviteManager` themselves,
  `HexGrid` for what is now the round's hexes. Step 5.
- **Comments** move as they are: the class comments of `TeamManager`,
  `CoreCapture` and `HexGrid` describe the old shape. Step 5.
- **Sizes afterwards,** about: `TeamManager` 780 with `TeamColors`,
  `Elimination` 650, `CoreCapture` 590, `HexGrid` 570, `InviteManager`
  550, `RoundEnd` 510, `RoundTime` 215. The plugin stays a little over
  1000 until 4f.

## Step 4f - EvictMapPlugin

`EvictMapPlugin.java` (1025 lines) hands eight pieces to the six files
they belong to and keeps what decides order: the fields, `init`, the two
command registrations, the new-round list, and the four places where hub
and match server part ways between two features. Afterwards it has about
710 lines. **One commit.** No file is new and none goes: 101 stay 101.
Nothing a player, an admin or the console can see changes; all three
`-before` lists stay as they are and the round proof passes.

**Checked against the tree on 2026-11-29, after step 4e-2 was committed
(`05cbb61`).** 4e landed as this plan had counted on. Every line number
below is one of that commit; what else was put right is listed at the end,
under "Checked against the tree after 4e-2". One check is built first, as
a commit of its own (4f-0): "Built before 4f", under "What proves it".

| Leaves the plugin | Lines | Goes to |
|---|---|---|
| the match-server rules for teams: at start-up, and at every `PlayEvent` | 683-703; 386-413 | `matches/worker/Referee`: `install`, `applyModeToRound` |
| freeing a knocked-out team | 705-733 | `Referee.freeEliminatedDuelTeam` |
| the spectator's second greeting | 460-486 | `Referee.announceSpectator` |
| the scan that gives connected players a team | 81-83, 285, 844-885, 978-981 | `round/TeamManager` |
| round victory on the hub, the round-end report | 900-976 | `round/RoundEnd` |
| the core-change detector | 289-291, 526-544 | `round/CoreCapture.install` |
| the player count the server list shows | 84-85, 286-287, 735-762 | `server/Metrics` |
| rebuilding the world indexes after generation | 284, 1012-1024 | `map/EvictTerrainGenerator` |

Line numbers are those of the commit of step 4e-2 (`05cbb61`), for every
file: the plugin has 1025 lines, `Referee` 623, `TeamManager` 777,
`RoundEnd` 506, `CoreCapture` 580, `EvictTerrainGenerator` 310, `Metrics`
37. "Unchanged" means character for character; a comment block moves with
the piece under it.

**The two rules of this step.**

1. **A moved line is the old line** with the owner's name taken off or put
   in front: `duelWorkerReferee.matchMode()` becomes `matchMode()`,
   `refreshWorldIndexes()` becomes `terrainGenerator.refreshWorldIndexes()`,
   `event.player` becomes `player`. No statement moves from one method into
   another, no two calls are joined into one, no `Log.` becomes
   `PluginLog.`, no null check is added or dropped. A moved method that
   another file calls becomes `public`.
2. **No role is decided in a moved line.** Every `if (duelWorker)` and
   every `!duelWorker` stays in the plugin, in its line: the 34 lines of
   the file that hold the word outside `duelWorkerReferee` - 31 uses of
   the role, three stage names - are the same 34 afterwards. None of the
   six files gains a test of the role, and none of the moved lines reads
   `Referee.active`, `RoundEnd.duelWorker` or `Elimination.duelMode`.

### Corrections of the outline

| The outline said | Now | Why |
|---|---|---|
| the scan goes "with its two 'leave this one out' tests" | the scan goes; `isLockedOrHeld` and `isDuelSpectator` stay in the plugin and are handed to `TeamManager`'s constructor | each is a role test in front of a question to another feature - the lock and its gate, the referee - and all three are built after `TeamManager`. `PlayerLock` and `LockGate` take `teamManager::assignLocked` and `::releaseLocked` as callbacks so that neither side has to know the other; moving the tests would turn that round |
| "round victory on the hub" to `RoundEnd` | `handleRoundVictory`, the report and its name lookup go; the eight lines of `handleVictory` - referee or hub - stay, beside `seedBan` | rule 2: it is the role switch for a victory, as `seedBan` is the one for a ban. `RoundEnd` keeps `victoryHandler` and its three `victoryHandler.get(winner)` lines untouched |
| "rebuilding the world indexes" to the generator | the method and its flag go; the call stays a line of the plugin's new-round list, and the `WorldLoadEvent` listener reads the flag there | the call inside `generate()` would need its `return` rewritten; see "Left as it is" |
| `EvictMapPlugin` (970) | 1025 today, about 710 afterwards | counted |

### Every piece of the file

| Lines | Piece | Stays, or goes to |
|---|---|---|
| 1-76 | `package`, imports | stay. Eleven imports go: `MatchMode` (16), `Players.PlayerNames` (33), `arc.Core` (53), `arc.util.Time`, `mindustry.Vars`, `mindustry.gen.Groups`, `GameOverEvent` (57-60), `TileChangeEvent`, `TilePreChangeEvent` (64, 65), `CoreBlock` (71), `java.util.HashMap` (76, with the empty line 75 above it). Checked by search: each of the eleven is named only in lines that move. The compiler has the last word |
| 78-79, 1025 | the comment, the class line, the last brace | stay |
| 81-83 | `CONNECTED_PLAYER_SCAN_INITIAL_DELAY_TICKS`, `..._INTERVAL_TICKS`, `..._ATTEMPTS` | `TeamManager`, behind `TEAM_RANDOM_XOR` (its line 78) |
| 84-85 | the comment and `ADVERTISED_COUNT_REFRESH_MILLIS` | `Metrics`, behind `INTERVAL_MS` (its line 12) |
| 87-89 | the comment and `duelWorker` | stay |
| 91-282 | the 47 parts, `runtime` to `wordFilter` | stay, each in its place; `teamManager` (107) gets three more arguments |
| 284 | `refreshingWorldIndexes` | `EvictTerrainGenerator`, its first member; `public` |
| 285 | `connectedPlayerScanSerial` | `TeamManager`, behind `teammateUuidsResolver` (its line 107) |
| 286-287 | `advertisedPlayerCount`, `advertisedPlayerCountRefreshedAtMillis` | `Metrics`, behind `lastReportMillis` (its line 16) |
| 289-291 | the comment and `prechanged` | `CoreCapture`, behind `suppressCoreChangeEvents` (its line 88) |
| 293-597 | `init` | stays; seven places change (309, 351, 383, 386-413, 460-486, 526-544, 569): |
| 295-306 | `bootstrap()`; `banScreen`, `banMenu`, `warnings`, `playerLock` installed; the lock marker | stay |
| 308-348 | the role block | stays; 309 `configureWorkerReferee();` becomes the call of `Referee.install` |
| 335-339 | `Events.on(ConnectPacketEvent ...)`, "vpn prefetch" | stays |
| 350-374 | `Events.on(WorldLoadEvent ...)` | stays; 351 reads the flag on the generator |
| 376-423 | `Events.on(PlayEvent ...)` | stays; 383 gets `teamManager.`; 386-413 go to `Referee.applyModeToRound`, in their place the call |
| 425-512 | `Events.on(PlayerJoin ...)`, the join list | stays; 460-486 go to `Referee.announceSpectator`, in their place the call |
| 514-524 | `Events.on(PlayerLeave ...)`, the leave list | stays |
| 526-544 | `Events.on(TilePreChangeEvent ...)`, `Events.on(TileChangeEvent ...)` | `CoreCapture.install`; in their place the call |
| 546-584 | `Events.run(Trigger.update ...)` | stays; 569 gets `metrics.` |
| 586-592 | the comment "After plugin joins" and the six `Events.on` under it | stay |
| 594-596 | the line `Loaded. Code revision ...` | stays |
| 599-618 | the comment and `seedBan` | stay |
| 620-681 | `bootstrap` | stays; no line changes |
| 683-703 | the comment and `configureWorkerReferee` | `Referee.install`, behind `demoteToSpectator` (its line 175) |
| 705-733 | the comment and `freeEliminatedDuelTeam` | `Referee`, behind `install`; stays `private` |
| 735-762 | the comment and `refreshAdvertisedPlayerCount` | `Metrics`, behind `update()` (its line 36); `public` |
| 764-793 | `registerClientCommands`, `registerServerCommands` | stay; no line changes |
| 795-842 | the comment and `generate` | stay; 807 and 820 get the owner's name, no line between them changes |
| 844-885 | both `scheduleConnectedPlayerAssignmentScan` | `TeamManager`, behind `beginRound` (its line 154); the first `public` |
| 887-898 | the comment and `handleVictory` | stay; 897 calls `roundEnd.handleRoundVictory(...)` |
| 900-916 | `handleRoundVictory` | `RoundEnd`, behind `finishExtinction` (its line 466); `public`, three more parameters |
| 918-955 | the comment and `reportRoundEnd` | `RoundEnd`, behind it; one more parameter |
| 957-976 | the comment and `storedPlayerName` | `RoundEnd`, behind it |
| 978-981 | `assignConnectedPlayersAndRecordStats` | `TeamManager`, behind the two scan methods; `public` |
| 983-997 | `isLockedOrHeld`, `isDuelSpectator` | stay |
| 999-1010 | `guarded` | stays |
| 1012-1024 | `refreshWorldIndexes` | `EvictTerrainGenerator`, behind `generate` (its line 110); `public` |

Not moved and gone: the empty line 386. With each moved block goes the
one empty line that parted it from its neighbour.

### The lines that change - the whole list

**In the moved text:**

| Lands in | Lines | Was | Becomes |
|---|---|---|---|
| `Referee.install` | 688 | `private void configureWorkerReferee() {` | `public void install(TeamManager teamManager, Elimination elimination) {`, and as its first statement the new line `this.teamManager = teamManager;` |
| | 692 | `duelWorkerReferee::rosterTeammates` | `this::rosterTeammates` |
| | 699 | `duelWorkerReferee.setStillCompeting(` | `setStillCompeting(` |
| `Referee.freeEliminatedDuelTeam` | 713; 720 | `duelWorkerReferee.matchMode()`; `duelWorkerReferee.demoteToSpectator(` | without `duelWorkerReferee.` |
| `Referee.applyModeToRound` | 391; 397; 411 | `duelWorkerReferee.victoryMinimumTeams()`; `duelWorkerReferee.matchMode()`; `duelWorkerReferee.sandbox::addParticipant` | without `duelWorkerReferee.` |
| | 387-413 | the first line has sixteen spaces in front | every line eight spaces fewer |
| `Referee.announceSpectator` | 460, 465, 472, 477 | `event.player` | `player` |
| | 464; 478 | `duelWorkerReferee.matchMode()`; `duelWorkerReferee.isParticipant(` | without `duelWorkerReferee.` |
| | 460-486 | the first line has sixteen spaces in front | every line eight spaces fewer |
| `TeamManager` | 844; 978 | `private void` | `public void` |
| | 980 | `teamManager.assignConnectedPlayers(this::isDuelSpectator, this::isLockedOrHeld);` | `assignConnectedPlayers(scanSpectator, scanLocked);` |
| `RoundEnd` | 900 | `private void handleRoundVictory(Team winner) {` | `public void handleRoundVictory(Team winner, EvictRuntimeState runtime, ChatLogReporter chatLogReporter, Restart restart) {` |
| | 909 | `reportRoundEnd(winner);` | `reportRoundEnd(winner, chatLogReporter);` |
| | 923 | `private void reportRoundEnd(Team winner) {` | `private void reportRoundEnd(Team winner, ChatLogReporter chatLogReporter) {` |
| | 952 | `roundEnd.lastVictoryDescription(),` | `lastVictoryDescription(),` |
| `CoreCapture.install` | 543 | `coreCapture.handleCoreChange(coreBuild, attrition);` | `handleCoreChange(coreBuild, attrition);` |
| `Metrics` | 747 | `private void` | `public void` |
| `EvictTerrainGenerator` | 284; 1012 | `private boolean`; `private void` | `public boolean`; `public void` |

Not in the list on purpose, each keeps its name:

- lines 692, 697 and 701 (`teamManager.`, `elimination.`, `elimination.`)
  - in `Referee.install` these are its two parameters;
- lines 719 and 725 (`teamManager.` in `freeEliminatedDuelTeam`) and line
  405 (`teamManager.setDuelFfaReducedStartDistance(` in what becomes
  `applyModeToRound`) - in `Referee` this is the new field;
- lines 390, 398 and 410 (`roundEnd.`, `elimination.`, `inviteManager.`) -
  the three parameters of `applyModeToRound`;
- line 697 `this::freeEliminatedDuelTeam` - `this` is the referee now, and
  the method has moved with it;
- lines 867 and 979 (`runtime.`, `roundTime.`), both fields of
  `TeamManager`; line 874, the scan's own call of
  `assignConnectedPlayersAndRecordStats();`, which never had a name in
  front;
- lines 924, 925, 929, 948 and 951 (`TeamManager.`, `teamManager.`,
  `roundTime.`), all at home in `RoundEnd`; lines 901 and 906 (`runtime.`)
  and 915 (`restart.`), now parameters;
- line 961, `private static String storedPlayerName(`, stays private and
  static.

Names written out in full (`Extinction.players.Players.byUuid`,
`Extinction.discord.DiscordFormat`,
`mindustry.net.Administration.PlayerInfo`) stay written out. The two
`{@link ...}` in the comment over `refreshAdvertisedPlayerCount` (lines
741, 742) move as they are; a comment needs no import.

**In the plugin:**

| Line | Today | Afterwards |
|---|---|---|
| 16, 33, 53, 57-60, 64, 65, 71, 75-76 | the eleven imports, one empty line | deleted |
| 81-86 | four constants, one comment, one empty line | gone |
| 107 | `private final TeamManager teamManager = new TeamManager(roundTime, hexGrid, coreCapture);` | two lines, as its neighbours are written: `private final TeamManager teamManager =` and, twelve spaces in, `new TeamManager(runtime, roundTime, hexGrid, coreCapture, this::isDuelSpectator, this::isLockedOrHeld);` |
| 283-291 | an empty line, four fields, an empty line, the comment and `prechanged` | gone |
| 309 | `configureWorkerReferee();` | `duelWorkerReferee.install(teamManager, elimination);` |
| 351 | `if (!runtime.autoGenerate \|\| refreshingWorldIndexes) {` | `terrainGenerator.` before the flag |
| 383 | `scheduleConnectedPlayerAssignmentScan();` | `teamManager.` in front |
| 386-413 | an empty line, the four switches with their comments | `duelWorkerReferee.applyModeToRound(roundEnd, elimination, inviteManager);` |
| 460-486 | two messages and the Sandbox notice | `duelWorkerReferee.announceSpectator(event.player);` |
| 526-544 | the two `Events.on` | `// A core that falls: CoreCapture listens to the two tile events around it.` and `coreCapture.install(attrition);` |
| 569 | `refreshAdvertisedPlayerCount();` | `metrics.` in front |
| 807 | `refreshWorldIndexes();` | `terrainGenerator.` in front |
| 820 | `assignConnectedPlayersAndRecordStats();` | `teamManager.` in front |
| 897 | `handleRoundVictory(winner);` | `roundEnd.handleRoundVictory(winner, runtime, chatLogReporter, restart);` |
| 683-762, 844-885, 900-981, 1012-1024 | the moved methods | gone |

That is thirteen lines the diff of the plugin shows as added. No other
line of the plugin changes: none in `bootstrap()`, `seedBan`, the two
registrations, `guarded`, the leave list, the join list outside 460-486,
the update trigger but 569, `generate()` but 807 and 820, the six lines
after "After plugin joins".

### The files afterwards

A comment that starts with `// line` stands for that text of the plugin
and is not typed; a comment that starts with `// behind` says where the
piece goes, in the line numbers of the file it goes into, and is not typed
either; every other comment is typed as it stands. In `Referee` the four
pieces do not stand in the plugin's order but where a reader meets them:
start-up, a `PlayEvent`, a join.

Small things, so that nothing is left to decide. A new import goes to the
end of the block of its kind - the plugin's own classes, `arc`,
`mindustry` -; putting imports in order is step 5. A moved or new method,
with its comment, is parted from the member in front of it by one empty
line. Constants and fields go directly under the line named: the three
scan constants under `TEAM_RANDOM_XOR`, the two lines 84-85 under
`INTERVAL_MS`, the two counters under `lastReportMillis`. Three get an
empty line in front, because a comment begins them: the field of
`Referee`, the scan's fields in `TeamManager`, `prechanged` in
`CoreCapture`. The generator's flag gets one behind it.

**`Referee`.** New imports: `Extinction.round.Elimination`,
`InviteManager`, `RoundEnd`, `TeamManager`. `MatchMode`, `PlayerNames`,
`Groups`, `Player`, `Team` and `Predicate` are imported already. The
constructor stays without parameters: two tests build one.

```java
    // behind stillCompeting (line 77)
    // The round's teams; handed over by install(), on a match server only.
    private TeamManager teamManager;

    // behind demoteToSpectator (line 175)
    // lines 683-687: the comment
    public void install(TeamManager teamManager, Elimination elimination) {
        this.teamManager = teamManager;

        // lines 689-702: two comments, three statements
    }

    // lines 705-733: the comment and freeEliminatedDuelTeam

    // behind begin() (line 197)
    // Every PlayEvent on a match server: what the mode, known since the handshake, decides about the round.
    public void applyModeToRound(RoundEnd roundEnd, Elimination elimination, InviteManager inviteManager) {
        // lines 387-413
    }

    // behind welcomeSpectator (line 256)
    // Said once the join is handled, after welcomeSpectator's line; a Sandbox's players hear that a guest is watching.
    public void announceSpectator(Player player) {
        // lines 460-486
    }
```

**`TeamManager`.** New imports: `Extinction.map.EvictRuntimeState`,
`arc.util.Time`; `Log`, `Player` and `Predicate` are there. Lines 81-83
behind `TEAM_RANDOM_XOR` (line 78); lines 844-885 and 978-981 behind
`beginRound` (line 154), before the comment of `assignConnectedPlayers`.
The constructor of today (lines 109-113) becomes the one below.

```java
    // behind teammateUuidsResolver (line 107)
    // The scan for connected players: generation's switch, and whom it leaves out - the plugin decides that by role.
    private final EvictRuntimeState runtime;
    private final Predicate<Player> scanSpectator;
    private final Predicate<Player> scanLocked;
    // line 285: connectedPlayerScanSerial

    public TeamManager(
            EvictRuntimeState runtime,
            RoundTime roundTime,
            HexGrid hexGrid,
            CoreCapture coreCapture,
            Predicate<Player> scanSpectator,
            Predicate<Player> scanLocked
    ) {
        this.runtime = runtime;
        this.roundTime = roundTime;
        this.hexGrid = hexGrid;
        this.coreCapture = coreCapture;
        this.scanSpectator = scanSpectator;
        this.scanLocked = scanLocked;
    }
```

**`RoundEnd`.** New imports: `Extinction.discord.chatlog.ChatLogReporter`,
`Extinction.map.EvictRuntimeState`, `Extinction.server.Restart`,
`arc.Events`, `mindustry.game.EventType.GameOverEvent`; `Log`, `Vars`,
`Team` and `Player` are there. Lines 900-976, in that order, between
`finishExtinction` (ends in line 466) and the comment of `pinNextMap`
(line 468). No new field, no setter; the constructor, `victoryHandler` and
its three `victoryHandler.get(winner)` lines (301, 398, 465) are not
touched.

**`CoreCapture`.** New imports: `arc.Events`,
`mindustry.game.EventType.TileChangeEvent`, `TilePreChangeEvent`,
`mindustry.world.blocks.storage.CoreBlock` - beside the import of
`CoreBlock.CoreBuild` that is there: the moved text writes
`CoreBlock.CoreBuild`. `java.util.HashMap` is there. Lines 289-291 behind
`suppressCoreChangeEvents` (line 88). The moved lines keep their eight
spaces.

```java
    // behind setRoundEnd (line 101)
    // The two tile events around a core that falls: noted without health before the change, handed on after it.
    public void install(Attrition attrition) {
        // lines 526-544
    }
```

**`Metrics`.** New import: `arc.Core`; `Time` and `Groups` are there. Line
1 becomes `// Player counts on the hub: one log line a minute, and the
count the server list shows.` Lines 84-85 behind `INTERVAL_MS` (line 12),
286-287 behind `lastReportMillis` (line 16), 735-762 behind `update()`
(line 36).

**`EvictTerrainGenerator`.** New imports: `arc.Events`,
`mindustry.game.EventType.WorldLoadEvent`; `Log` is there. Line 284 as the
first member of the class, in front of the comment of `generate` (line
31); lines 1012-1024 behind `generate` (line 110), before `logStatus`.

**The plugin,** the three places where a block becomes a call:

```java
            teamManager.scheduleConnectedPlayerAssignmentScan();

            if (duelWorker) {
                duelWorkerReferee.applyModeToRound(roundEnd, elimination, inviteManager);
            }

            Rules.apply();
```

```java
                guarded("spectator assign", () -> teamManager.assignSpectator(event.player));
                guarded("duelWorker join", () -> duelWorkerReferee.handlePlayerJoin(event.player));
                duelWorkerReferee.announceSpectator(event.player);

                return;
```

```java
        // A core that falls: CoreCapture listens to the two tile events around it.
        coreCapture.install(attrition);

        Events.run(Trigger.update, () -> {
```

### What a moved piece needs

No holder class, no new setter, no line in `bootstrap()`, no field moved.

| Piece | Had at hand in the plugin | Gets it |
|---|---|---|
| `Referee.install` | `teamManager`, `elimination` | as arguments of the one call in `init`; `teamManager` is kept in a field, because a team is freed later |
| `Referee.freeEliminatedDuelTeam` | `teamManager`, the referee | the field; itself |
| `Referee.applyModeToRound` | `roundEnd`, `elimination`, `inviteManager`, all built after the referee; `teamManager` | three arguments at each `PlayEvent`; the field. Not kept in fields: they are used in that moment only, and a field named `inviteManager` is a name the round proof looks for |
| `Referee.announceSpectator` | the joining player | argument; the rest is the referee's own |
| the scan in `TeamManager` | `runtime`, `roundTime`, the two tests | constructor: `runtime` is built before it, `roundTime` it has, the tests are two method references of the plugin - as `this::seedBan` goes into three constructors today. A test is only asked when a scan runs, long after everything is built |
| `RoundEnd.handleRoundVictory` | `runtime`, `chatLogReporter`, `restart` - the last two built after `RoundEnd` | arguments of the one call in the plugin's `handleVictory`, as `handleCoreChange` gets `attrition` today |
| `CoreCapture.install` | `prechanged`; `attrition`, built after it | its own field; argument |
| `Metrics.refreshAdvertisedPlayerCount` | `matches` | has it |
| `EvictTerrainGenerator.refreshWorldIndexes` | the flag | its own field; the plugin's listener reads it as it reads `runtime.autoGenerate` |

### The orders

Each list is the order of today and the order after step 4f: they are the
same list. Where 4f changes the words of an entry, both are given. All
seven were read again in the commit of 4e-2.

**1. The fields - the order in which the parts are built.** No field moves,
none is new; five plain values behind the last part go (lines 284-291).

| # | Part | Registers when built |
|---|---|---|
| 0 | `duelWorker` | reads the launch switch |
| 1-7 | `runtime`, `playerDb`, `playtime`, `storedPlayers`, `leaderboard`, `matchHistory`, `adminSync` | nothing with the game; `playtime` hands `playerDb` its last writes |
| 8-12 | `roundTime`, `hexGrid`, `coreCapture`, `teamManager`, `elimination` | nothing. **4f: `teamManager` gets `runtime` and the two tests** |
| 13-14 | `duelWorkerReferee`, `duelChat` | nothing with the game; the referee reads the launch switch and builds its six helpers |
| 15-20 | `attrition`, `inviteManager`, `roundEnd`, `extinctionWave`, `fullAssault`, `trainingRestart` | nothing |
| 21-23 | `chatLogReporter`, `chatLogFile`, `chatLogCapture` | nothing |
| 24-25 | `matches`, `metrics` | `matches`: one shutdown hook |
| 26 | `matchmaking` | menus 0 to 5: challenges 0, 1; drafts 2, 3; its own 4, 5 |
| 27 | `spectateMenu` | menu 6 |
| 28 | `history` | menus 7, 8 |
| 29 | `banMenu` | menu 9; text input 0 |
| 30-33 | `terrainGenerator`, `restart`, `discordStatus`, `banLog` | nothing |
| 34 | `mutes` | menu 10 |
| 35 | `warnings` | menu 11, text input 1, menu 12 |
| 36 | `playerStats` | menu 13 |
| 37-39 | `vpnScan`, `playerLock`, `lockGate` | nothing |
| 40 | `freeMenu` | menus 14, 15 |
| 41-47 | `banScreen`, `bans`, `evasion`, `remoteBan`, `discordModCommands`, `workerBans`, `wordFilter` | nothing |
| - | in `init`, at `warnings.install()`: `shared/Dialogs` is used for the first time | menu 16 |

No constructor registers an event, a chat filter, an action filter, a
command gate or a packet handler. The numbers were read on a running
server, on the jar of step 4d and again on the jar of 4e-2: the same. No
moved line names `Dialogs`.

**2. `init`, first line to last.** The game has built the fields and
called the two command registrations before; neither changes.

| # | Line | Hub | Match server |
|---|---|---|---|
| 1 | `bootstrap()`: `MessageIdFilter.install()`, `Config.load()`, `adminSync.load()` | yes | yes |
| 2 | `playerDb.useHubDatabase(...)` | - | yes |
| 3 | `playerDb.start()` | yes | yes |
| 4 | `banLog.start()` | yes | - |
| 5 | `banMenu.freeze.install()`, `mutes.install()`, `chatLogCapture.suppress(...)`, `chatLogCapture.installChatFilter()`, `wordFilter.install()` | yes | yes |
| 6 | `duelWorkerReferee.setPlaytimeSource(...)`, `duelChat.installChatFilter()` | - | yes |
| 7 | `leaderboard.setEloChangeListener(...)` | yes | - |
| 8 | `Rules.apply()`, then the six lines that close the round's circle (675-680) | yes | yes |
| 9 | `banScreen.install()`, `banMenu.install()`, `warnings.install()`, `playerLock.install()`, `chatLogCapture.setLockMarker(...)` | yes | yes |
| 10 | `configureWorkerReferee();` - **4f: `duelWorkerReferee.install(teamManager, elimination);`** - then `workerBans.install()` | - | yes |
| 11 | `WorkerFolder.refreshJars()`, `RoundEnd.pinNextMap()`, `discordStatus.start()`, `bans.install()`, `vpnScan.start()`, `Events.on(ConnectPacketEvent)`, `chatLogReporter.start()`, `discordModCommands.start()` | yes | - |
| 12 | `Events.on(WorldLoadEvent)`, `Events.on(PlayEvent)`, `Events.on(PlayerJoin)`, `Events.on(PlayerLeave)` | yes | yes |
| 13 | `Events.on(TilePreChangeEvent)`, `Events.on(TileChangeEvent)` - **4f: `coreCapture.install(attrition);`, which registers these two in this order** | yes | yes |
| 14 | `Events.run(Trigger.update)` | yes | yes |
| 15 | `Events.on(PlayerChatEvent)` mirror; `Events.on(PlayerJoin)` mutes; `Events.on(PlayerLeave)` warnings; `Events.on(PlayerLeave)` mutes; `Events.on(PlayerJoin)` mirror; `Events.on(PlayerLeave)` mirror | yes | yes |
| 16 | the line `Loaded. Code revision 1.15.32. ...` | yes | yes |

**3. The `install()` calls - what each leaves behind, in the order of the
calls.** The game's own chat filter and action filter stand before all.

| # | Call | Chat filter | Action filter | Command gate | Packet handler | Events |
|---|---|---|---|---|---|---|
| 1 | `banMenu.freeze.install()` | 1st | 1st | 1st, innermost | - | - |
| 2 | `mutes.install()` | 2nd | - | 2nd | - | - |
| 3 | `chatLogCapture.installChatFilter()` | 3rd | - | - | - | - |
| 4 | `wordFilter.install()` | 4th | - | - | - | - |
| 5 | match server: `duelChat.installChatFilter()` | 5th | - | - | - | - |
| 6 | `banScreen.install()` | - | - | - | - | `ConnectionEvent`, `ConnectPacketEvent` |
| 7 | `banMenu.install()` | - | - | - | `AdminRequestCallPacket` | - |
| 8 | `warnings.install()` | - | - | 3rd | `MenuChooseCallPacket`, `TextInputResultCallPacket` | - |
| 9 | `playerLock.install()` | last: 5th on the hub, 6th on a match server | 2nd | 4th, outermost: asked first | - | - |
| 10 | match server: **4f `duelWorkerReferee.install(...)`**, today `configureWorkerReferee()` | - | - | - | - | - ; three references set |
| 11 | match server: `workerBans.install()` | - | - | - | - | `PlayerBanEvent`, `PlayerIpBanEvent` |
| 12 | hub: `bans.install()` | - | - | - | - | `PlayerBanEvent`, `PlayerIpBanEvent`, `PlayerUnbanEvent`, `PlayerIpUnbanEvent` |
| 13 | **4f `coreCapture.install(attrition)`**, today the two lines in `init` | - | - | - | - | `TilePreChangeEvent`, `TileChangeEvent` |

The three packets are three different ones, so the handlers have no order
among themselves. 4f adds two `install` calls and neither registers a
filter, a gate or a handler.

**4. The listeners of each event, in the order they are registered.**
Behind the game's own, which are all registered before `init`.

| Event | Hub | Match server |
|---|---|---|
| `ConnectionEvent` | `BanScreen` | `BanScreen` |
| `ConnectPacketEvent` | `BanScreen`; plugin, "vpn prefetch" | `BanScreen` |
| `PlayerBanEvent`, `PlayerIpBanEvent` | `Bans` | `WorkerBans` |
| `PlayerUnbanEvent`, `PlayerIpUnbanEvent` | `Bans` | - |
| `WorldLoadEvent` | plugin | plugin |
| `PlayEvent` | plugin | plugin |
| `PlayerJoin` | plugin: the join list; mutes; chat mirror | the same |
| `PlayerLeave` | plugin: the leave list; warnings; mutes; chat mirror | the same |
| `TilePreChangeEvent` | plugin - **4f: `CoreCapture`** | the same |
| `TileChangeEvent` | plugin - **4f: `CoreCapture`** | the same |
| `Trigger.update` | plugin | plugin |
| `PlayerChatEvent` | chat mirror | chat mirror |

Nobody else in the plugin listens to the two tile events, so their place
among the plugin's lines decides nothing; the call still stands where the
two lines stood.

**5. Inside the update trigger.**

| # | Call | Hub | Match server |
|---|---|---|---|
| 1 | `roundTime.updatePauseTracking()` | yes | yes |
| 2 | `workerBans.update()` | - | yes |
| 3 | `duelWorkerReferee.update()` | yes | yes |
| 4 | `playerLock.update()`, `banMenu.freeze.update()`, `mutes.update()`, `warnings.update()` | yes | yes |
| 5 | `attrition.update()`, `fullAssault.update()`, `extinctionWave.update()` | yes | yes |
| 6 | `refreshAdvertisedPlayerCount()` - **4f: `metrics.refreshAdvertisedPlayerCount()`** | yes | - |
| 7 | `restart.update()` | yes | - |
| 8 | `metrics.update()` | yes | - |
| 9 | `discordStatus.update()`, `bans.update()`, `banLog.update()`, `chatLogReporter.update()` | yes | - |

Entries 6 and 8 stay two calls with `restart.update()` between them.

**6. A new round.**

| # | Where | What |
|---|---|---|
| 1 | the game | loads the world, fires `WorldLoadEvent` |
| 2 | the plugin's listener | returns when generation is off or the indexes are being rebuilt - **4f: the flag is read on `terrainGenerator`**; takes the next seed; the line `World loaded. Generating ...`; `generate(seed, false)`, a failure logged as `Generation failed.` |
| 3 | `generate` | `terrainGenerator.generate(seed, syncToClients)` |
| 4 | | `refreshWorldIndexes()` - **4f: `terrainGenerator.refreshWorldIndexes()`**: the flag on, `WorldLoadEvent` fired, the line `Rebuilt vanilla world indexes ...`, the flag off |
| 5 | | `hexGrid.beginRound(...)`, `elimination.beginRound()`, `roundTime.startRound()`, `teamManager.beginRound(seed)` |
| 6 | | `playtime`, `attrition`, `fullAssault`, `inviteManager`, `roundEnd`, `roundTime`, `extinctionWave`: `beginRound()` each |
| 7 | | `assignConnectedPlayersAndRecordStats()` - **4f: on `teamManager`**: `roundTime.rememberConnectedPlayers()`, then every connected player without a note gets one |
| 8 | | `runtime.lastSeed`; on the hub the chat mirror's line; the line `Done. seed=...` |
| 9 | the game | fires `PlayEvent` |
| 10 | the plugin's listener | `duelWorkerReferee.begin()`; returns when generation is off |
| 11 | | `scheduleConnectedPlayerAssignmentScan()` - **4f: on `teamManager`**: the serial one up, the first run in one tick, the line `Scheduled connected-player start assignment scan ...` |
| 12 | | match server: the victory gate, Fallen cores after a surrender, the closer start, the Sandbox's invites, in this order - **4f: `duelWorkerReferee.applyModeToRound(roundEnd, elimination, inviteManager)`** |
| 13 | | `Rules.apply()`; match server: `Rules.applyMatchMode(...)` |
| 14 | every 15 ticks, 120 times | the scan: stops when generation is off, a newer scan was started or the attempts are used up; else entry 7 |

Console `oregen gen` runs entries 3 to 8 with `generate(seed, true)` and
nothing else. It is the one case in which players are connected while
`generate()` runs: at a round change the game has emptied its player list
before the world loads, so entry 7 meets nobody and the scan of entry 14
does the work. No scene of the round proof regenerates in place - see
"Built before 4f", item 3.

**7. A join, a leave, and the stage names.** The 19 `guarded(...)` calls
and their 18 names are log text; all stay in the plugin, untouched: `vpn
prefetch`, `warning join`, `lock join`, `spectator assign`, `duelWorker
join` (twice), `playerData join`, `roundTime join`, `lock gate`,
`teamManager join`, `playerData leave`, `invite leave`, `matchmaking
leave`, `spectate leave`, `history leave`, `info leave`, `ban leave`, `free
leave`, `duelWorker leave`.

| # | The join list | Role |
|---|---|---|
| 1 | "warning join" | both |
| 2 | the name filter; a hit ends the list | both |
| 3 | the synced admin; "lock join" | match server |
| 4 | the bounce back into a running match; it ends the list | hub |
| 5 | not in the match: "spectator assign", "duelWorker join", then the greeting outside `guarded` - **4f: `duelWorkerReferee.announceSpectator(event.player)`, outside `guarded` as today** -, end of the list | match server |
| 6 | "playerData join", "roundTime join" | both |
| 7 | "lock gate" | hub |
| 8 | "teamManager join", unless the gate took the player | both |
| 9 | "duelWorker join" | both |

Then, as listeners of their own: mutes, the chat mirror. A spectator reads
`You are now spectating this ... match. ...` (entry 5, inside "duelWorker
join") before `Spectating this match. ...` (the moved text), as today.

### Hub or match server

| Piece | Where the role is decided today | Afterwards |
|---|---|---|
| the team rules at start-up | `if (duelWorker)` in `init`, line 308 | the same line; the call inside it changes its name |
| the four switches at `PlayEvent` | `if (duelWorker)`, line 385 | the same line; one call inside it |
| freeing a knocked-out team | it is only the handler `configureWorkerReferee` sets | only the handler `install` sets; on a hub `Referee.teamManager` stays empty and nothing reads it |
| the spectator's greeting | `duelWorker && !isParticipant`, lines 454-457 | the same lines |
| the server-list count | `if (!duelWorker)` in the update trigger, line 568 | the same line |
| a victory | `if (duelWorker)` in `handleVictory`, line 892 | the same line; the hub arm calls `RoundEnd` |
| the round-end report | reached from the hub arm only | the same |
| whom the scan leaves out | `!duelWorker &&` (985), `duelWorker &&` (994) | the same lines |
| the scan, the tile events, the world indexes | both roles | both roles |

A match server and a hub each run the statements they ran, in the order
they ran them.

### Callers, tests, docs

- The plugin is the only caller of every method that becomes `public`;
  `assignConnectedPlayersAndRecordStats` is also called by the scan, which
  moves with it. `freeEliminatedDuelTeam` is the handler `install` sets.
- No test names the plugin, `Metrics`, `RoundEnd`, `CoreCapture`,
  `TeamManager` or the generator. `NoContestTest` and `WorkerSurrenderTest`
  build `new Referee()`, which stays as it is. No test file changes; the
  nine `test-*.ps1` stay nine.
- `plugin.json` keeps `"main": "Extinction.EvictMapPlugin"`; the startup
  line keeps its place and its text.
- `restructure/maps.ps1`, `tests/round/drive.js` and the addition to the
  server check find the plugin's parts through its fields: the 47 parts
  keep their names and their order.
- **What the round proof looks for by name** (step 4e, "Where a name is
  looked for"): a field of state in every part *and in every object of a
  class of `Extinction.round` it can reach from the plugin object* -
  through fields of the plugin's own classes, what a lambda holds
  included; a question as a public method of a part. No name of this step
  may be one of them, and none is: the new fields are `teamManager` in
  `Referee`; `runtime`, `scanSpectator`, `scanLocked`,
  `connectedPlayerScanSerial` in `TeamManager`; `prechanged` in
  `CoreCapture`; the two `advertised...` in `Metrics`;
  `refreshingWorldIndexes` in the generator. The methods that are new or
  become public are `install` (twice), `applyModeToRound`,
  `announceSpectator`, `handleRoundVictory`,
  `scheduleConnectedPlayerAssignmentScan`,
  `assignConnectedPlayersAndRecordStats`, `refreshAdvertisedPlayerCount`,
  `refreshWorldIndexes`. Each was held against the 33 field names and 19
  questions in `drive.js`. A clash reads `in 2 places` and fails the
  scene.
- **The proof also counts the objects of each round class.** 4f builds
  none: `Referee.teamManager` is the plugin's `teamManager`, handed over,
  and the two tests in `TeamManager` are method references that hold the
  plugin object, as `this::handleVictory` in `RoundEnd` does today. The
  line `state objects of the round:` keeps reading `no class has more than
  one`, in all 101 states.
- **4f changes no file of `tests/round/`.** The first ten characters `git
  hash-object` gives, today and after 4f: `2d5c7d3d62` `drive.js`,
  `52c08f1632` `compare.ps1`, `72de078b5e` `scenes/hub-round.js`,
  `734590aad3` `scenes/hub-extinction.js`, `b948bd479d`
  `scenes/match-1v1.js`, `ca5c984b56` `scenes/match-ffa.js`, `7f3e4150fc`
  `scenes/match-teams.js`, `089e3227fa` `scenes/match-sandbox.js`. A scene
  that differs is a finding about the jar. Nothing ordered under "Built
  before 4f" touches the folder either. Whoever changes a file there
  later changes what a transcript holds: these eight values, the three
  quoted in step 4e and the six line counts of the transcripts are then
  written anew, after the old jar has played itself three times with the
  same bytes.
- No doc names a moved method (searched: `docs/`, `CLAUDE.md`,
  `README.md`, `tests/`, `check.sh`). `CLAUDE.md` names the plugin file;
  step 6.

### Expected differences

None.

- `inventory-before.txt`: every text and number moves once. The new lines
  - four method heads, one constructor, four fields, three calls - hold no
  text and no number. The crown in the report and the globe in
  `generate()` are texts: an editor that saves the file in another
  encoding shows up here.
- `smoke-before.txt`, as step 4f-0 froze it, 173 lines: no line. No
  command is touched, and the 78 lines about start-up are written so that
  4f leaves them alone - a listener of the plugin is the one word
  `plugin`, whichever class registers it. 4f does not touch
  `restructure/smoke.ps1` or the list.
- `maps-before.txt`: no line; `maps.ps1` needs no change.
- The round proof: `PASS`, six scenes, against the jar of step 4d as in
  step 4e, and the lines it printed for 4e-2: `has no Elimination` for the
  old jar, `has Elimination` for the new, `ok` with 3620, 1756, 347, 655,
  397 and 422 lines.
- **Not in any list:** a stack trace names `CoreCapture`, `TeamManager`,
  `Referee`, `RoundEnd` where it named the plugin.

### What proves it

**Built before 4f - four decisions.** Taken on 2026-11-29, with 4e-2
committed. One thing is built; three are not, and for each of those this
plan says what stands in its place.

| # | What | Decision | Written out |
|---|---|---|---|
| 1 | what start-up leaves behind, read off a booted hub and a booted match server: `order.txt` in `restructure/smoke.ps1` | **built**, as step 4f-0, a commit of its own | "Step 4f-0", below the table of checks |
| 2 | one word more in the round proof: `serverListCount=` in the `game:` line of `tests/round/drive.js` | **not built** | "Not built, and what stands in its place", item 2 |
| 3 | a scene step that regenerates in place: console `oregen gen <seed>` with players connected, after a team is out | **not built** | the same, item 3 |
| 4 | the helper stops a scene at its first step once a field of state is found in two places | **left as it is** | the same, item 4 |

So nothing under `tests/round/` changes before 4f or in it, and no `git
hash-object` value this plan quotes moves ("Callers, tests, docs").

**What each check sees of this step.** "Comparison 1, 2, 3" are those of
"What the Reviewer compares"; "the order lines" are the 78 lines of step
4f-0.

| Order or piece | A mistake is noticed by | Not seen by any check; what then |
|---|---|---|
| 1 the fields: the order, what each registers | the build, when a part is used above its line; the order lines: `parts in the order they are built` and the 19 menu numbers, on both roles | - . By reading: the diff shows line 107 and no other between 91 and 282 |
| 2 `init`, first line to last | the server check: both roles boot and list their commands; the round proof: both roles play, and the start-up block of every scene holds the plugin's start-up log lines in their order, 17 on the hub and 15 on a match server; the order lines: what the order leaves behind - filters, gates, listeners | two lines exchanged that log nothing, register nothing and do not need each other. Comparison 3 prints the calls of `init` in the order of the file; by reading: the diff of `init` has the seven places and no other |
| 3 chat filters, action filters, command gates, packet handlers | the order lines: four kinds of line, for each role. No test does: every test arms one feature by itself | - |
| 4 the listeners: which, how many, on which role | the round proof: a scene stalls or reads differently when one is missing; the order lines: one registered twice, or on the wrong role, by count and place | which of the plugin's own listeners of one event comes first (`PlayerJoin`, `PlayerLeave`, `ConnectPacketEvent` on the hub) - each reads `plugin`. Comparison 3; by reading: lines 298, 335-339 and 586-592 are not in the diff |
| 5 inside the update trigger | nothing that runs sees an order inside one tick | comparison 3 prints the trigger's calls with the two role tests among them; by reading: one changed line, 569, still the first of the hub block and still its own call |
| 6 a new round | the round proof: the log lines in order (`World loaded.`, the sync line, `Rebuilt ...`, `Team round initialized.`, `Done.`, `Scheduled ...`) - for the first round in the start-up block of all six scenes, for rounds 2 and 3 in `hub-round` steps 41 and 46 and `hub-extinction` steps 11 and 16; the state after each; every player noted again after a reload (steps 42, 47; 12, 17), the locked account among them, which is where the scan's two tests show. The maps list: the same map by world load and through the console, `lastSeed` in the status lines | the scan inside `generate()` meeting a player: no scene regenerates in place, so a list of `generate()` with the scan or `elimination.beginRound()` in another place passes the proof. Comparison 3 prints that list; by reading: `generate()` has two changed lines, 807 and 820. The chat mirror's line is not touched |
| 7 the join and leave lists | the round proof: what every player reads, in order; the 18 stage names: the texts list | - |
| the team rules, freeing a team, the greeting | the round proof, four match scenes: the six switches in the start-up state and after every step; a wiped team as spectators and what its player reads (`match-ffa`); both greetings in their order (`match-1v1`, `match-ffa`) and what a Sandbox's owner reads (`match-sandbox`); in the hub scenes `teammateUuidsResolver` and `duelEliminationHandler` stay `null` | the third thing `install` sets, `setStillCompeting`: no scene lets a player leave who is out and still on the roster. Comparison 1 prints a lost line; the Reviewer reads the three statements |
| the hub's victory | the round proof: the line `Round winner: ...`, then its `GameOverEvent` listener with the sentence and the two flags, then the next round (`hub-round` 41 and 45, `hub-extinction` 10 and 15) | the report's text in Discord and `restart.onRoundEnded()`: nothing. The texts list holds the report's strings; by reading: `reportRoundEnd`, 38 lines, two of them changed, and the five statements of `handleRoundVictory` in their order |
| the core-change detector | the round proof: every capture and every step with a core at no health; the order lines: registered twice, from which nothing else follows | - |
| the world indexes | the round proof: the `Rebuilt ...` line in its place, in every start-up block; without the rebuild no team finds its cores. A flag the listener cannot see ends in a stack overflow at the first world load | - |
| the server-list count | nothing that runs, and nothing ever did | comparison 3: the call stands between `if (!duelWorker)` and `restart.update(`; comparison 1: the method lost no line; the texts list holds `"totalPlayers"`. By reading: moved whole, one caller |

**Step 4f-0 - what start-up leaves behind joins the server check.**
Orders 1 to 4 can be read off a booted server. `restructure/smoke.ps1`
runs one more console line on the hub and on the match server and puts
what it writes (`order.txt`) into its report, every line with `hub: ` or
`match server: ` in front; it stops when a log lacks `__ORDER__`. The line
is `js `, then this script, its 31 lines joined into one with nothing
between them (no line comment in it, every statement ends in `;`, no
single quote, so it stands in a PowerShell string in single quotes as it
is):

```js
(function(){
var out=[];
function host(o){var n=String(o.getClass().getName());var i=n.indexOf("$$Lambda");return i<0?n:n.substring(0,i);}
function ours(n){return n.indexOf("Extinction.")==0;}
var admins=Vars.netServer.admins;
var s=[];admins.chatFilters.each(function(f){s.push(host(f));});out.push("chat filters, first asked first: "+s.join(" > "));
s=[];admins.actionFilters.each(function(f){s.push(host(f));});out.push("action filters, first asked first: "+s.join(" > "));
s=[];var h=Vars.netServer.clientCommands;
while(h!=null){s.push(String(h.getClass().getName()));var d=null;try{d=h.getClass().getDeclaredField("delegate");}catch(e){}if(d==null)break;d.setAccessible(true);h=d.get(h);}
out.push("command gates, outermost first: "+s.join(" > "));
var nf=Vars.net.getClass().getDeclaredField("serverListeners");nf.setAccessible(true);var listeners=nf.get(Vars.net);
s=[];var pk=listeners.keys().toSeq();for(var i=0;i<pk.size;i++){var hn=host(listeners.get(pk.get(i)));if(ours(hn))s.push(String(pk.get(i).getSimpleName())+" by "+hn);}
s.sort();for(var i=0;i<s.length;i++)out.push("packet "+s[i]);
var ef=java.lang.Class.forName("arc.Events").getDeclaredField("events");ef.setAccessible(true);var events=ef.get(null);
s=[];var ek=events.keys().toSeq();for(var i=0;i<ek.size;i++){var k=ek.get(i);var seq=events.get(k);var names=[];var mine=0;
for(var j=0;j<seq.size;j++){var hn=host(seq.get(j));if(ours(hn)){mine++;names.push("plugin");}else names.push(hn);}
if(k instanceof java.lang.Class){if(mine>0)s.push("event "+String(k.getSimpleName())+": "+names.join(" "));}
else if(String(k)=="update")s.push("event trigger update: "+seq.size+" listeners");}
s.sort();for(var i=0;i<s.length;i++)out.push(s[i]);
var main=null;Vars.mods.list().each(function(m){if(m.main!=null&&String(m.main.getClass().getName()).indexOf("Extinction.")==0)main=m.main;});
var fields=main.getClass().getDeclaredFields();var names=[];var parts=[];
for(var i=0;i<fields.length;i++){if(String(fields[i].getType().getName()).indexOf("Extinction.")!=0)continue;fields[i].setAccessible(true);names.push(String(fields[i].getName()));parts.push(fields[i].get(main));}
out.push("parts in the order they are built: "+names.join(" "));
function isPart(o){for(var i=0;i<parts.length;i++)if(parts[i]===o)return true;return false;}
function menus(path,o,deep){var fs=o.getClass().getDeclaredFields();for(var i=0;i<fs.length;i++){var f=fs[i];if(java.lang.reflect.Modifier.isStatic(f.getModifiers()))continue;f.setAccessible(true);var t=String(f.getType().getName());var n=String(f.getName());
if(t=="int"&&n.length>2&&n.substring(n.length-2)=="Id")out.push("menu number "+path+"."+n+" = "+f.getInt(o));
else if(deep&&t.indexOf("Extinction.")==0){var v=f.get(o);if(v!=null&&!isPart(v))menus(path+"."+n,v,false);}}}
for(var i=0;i<parts.length;i++)if(parts[i]!=null)menus(names[i],parts[i],true);
var info=main.getClass().getClassLoader().loadClass("Extinction.shared.Dialogs").getDeclaredField("INFO_MENU");info.setAccessible(true);out.push("menu number Dialogs.INFO_MENU = "+info.getInt(null));
new Fi("order.txt").writeString(out.join("\n"));Log.info("__ORDER__ "+out.length);
})()
```

| It writes | How | Sees |
|---|---|---|
| `chat filters, first asked first:`, `action filters, first asked first:` | the two public lists of `Vars.netServer.admins`; of each entry the class in whose file it was written | order 3; a filter on the wrong role |
| `command gates, outermost first:` | from `Vars.netServer.clientCommands` down each gate's private field `delegate` | order 3 |
| `packet <name> by <class>` | the private map `serverListeners` of `Vars.net`; only the plugin's, sorted | a handler lost |
| `event <name>: ...` | the private map `events` of `arc.Events`, for every event the plugin listens to: the listeners in their order, a game listener by its class, **each of the plugin's as the one word `plugin`**; sorted by event. Of `Trigger.update` the count, because the game wraps every listener of a trigger alike | order 4: a listener lost, doubled, on the wrong role, or in front of a game listener |
| `parts in the order they are built:` | the fields of the plugin object that hold one of its own classes, by name, in the order they are declared | order 1 |
| `menu number <part>.<field> = N` | every `int` field ending in `Id` of each part and of the helpers it holds itself; `Dialogs.INFO_MENU` | order 1: who registered a menu when; `Dialogs` used earlier than today |

**Tried by the Chef on the jar of 4e-2** (`05cbb61`, built from `git
archive` outside the working tree; game version v157.4, once on the
system's Java 17 and once on VSCode's Java 25), in a copy of `smoke.ps1`
changed as ordered below, so behind a generated map on both servers: the
hub writes 40 lines, the match server 38; the same in the second run and
from the match server's reused folder; the other 95 lines of the report
are those of `smoke-before.txt` today. The script
fits the tree after 4e-2 as it stands: the new part `elimination` and the
plugin's own `coreCapture` show in the `parts` line and nowhere else, no
round class has a field the menu search picks up, and `TeamColors` was
never a part. The hub's 40 lines, without the `hub: ` in front:

```text
chat filters, first asked first: mindustry.net.Administration > Extinction.bans.BanFreeze > Extinction.moderation.Mutes > Extinction.discord.chatlog.ChatLogCapture > Extinction.moderation.WordFilter > Extinction.vpn.PlayerLock
action filters, first asked first: mindustry.net.Administration > Extinction.bans.BanFreeze > Extinction.vpn.PlayerLock
command gates, outermost first: Extinction.vpn.PlayerLock$CommandGate > Extinction.moderation.Warnings$CommandGate > Extinction.moderation.Mutes$CommandGate > Extinction.bans.BanFreeze$CommandGate > arc.util.CommandHandler
packet AdminRequestCallPacket by Extinction.bans.BanMenu
packet MenuChooseCallPacket by Extinction.moderation.Warnings
packet TextInputResultCallPacket by Extinction.moderation.Warnings
event ConnectPacketEvent: plugin plugin
event ConnectionEvent: plugin
event PlayEvent: mindustry.core.Logic mindustry.server.ServerControl plugin
event PlayerBanEvent: plugin
event PlayerChatEvent: plugin
event PlayerIpBanEvent: plugin
event PlayerIpUnbanEvent: plugin
event PlayerJoin: plugin plugin plugin
event PlayerLeave: plugin plugin plugin plugin
event PlayerUnbanEvent: plugin
event TileChangeEvent: mindustry.core.World mindustry.ai.BlockIndexer mindustry.ai.Pathfinder mindustry.ai.ControlPathfinder mindustry.game.FogControl plugin
event TilePreChangeEvent: mindustry.ai.BlockIndexer mindustry.ai.Pathfinder mindustry.game.FogControl plugin
event WorldLoadEvent: mindustry.core.World mindustry.async.AsyncCore mindustry.ai.WaveSpawner mindustry.ai.BlockIndexer mindustry.ai.Pathfinder mindustry.ai.ControlPathfinder mindustry.game.FogControl mindustry.core.Logic mindustry.server.ServerControl plugin
event trigger update: 4 listeners
parts in the order they are built: runtime playerDb playtime storedPlayers leaderboard matchHistory adminSync roundTime hexGrid coreCapture teamManager elimination duelWorkerReferee duelChat attrition inviteManager roundEnd extinctionWave fullAssault trainingRestart chatLogReporter chatLogFile chatLogCapture matches metrics matchmaking spectateMenu history banMenu terrainGenerator restart discordStatus banLog mutes warnings playerStats vpnScan playerLock lockGate freeMenu banScreen bans evasion remoteBan discordModCommands workerBans wordFilter
menu number matchmaking.challenges.selectionMenuId = 0
menu number matchmaking.challenges.challengeMenuId = 1
menu number matchmaking.drafts.pickMenuId = 2
menu number matchmaking.drafts.inviteMenuId = 3
menu number matchmaking.modeMenuId = 4
menu number matchmaking.teamCountMenuId = 5
menu number spectateMenu.viewMenuId = 6
menu number history.pickerMenuId = 7
menu number history.historyMenuId = 8
menu number banMenu.pickerMenuId = 9
menu number banMenu.reasonInputId = 0
menu number mutes.pickerId = 10
menu number warnings.pickerId = 11
menu number warnings.reasonId = 1
menu number warnings.warningId = 12
menu number playerStats.pickerMenuId = 13
menu number freeMenu.pickerMenuId = 14
menu number freeMenu.confirmMenuId = 15
menu number Dialogs.INFO_MENU = 16
```

The match server's 38 lines are these but for four: in `chat filters`
`Extinction.matches.worker.MatchChat` stands between `WordFilter` and
`PlayerLock`; `event ConnectPacketEvent` has one `plugin`; the lines of
`PlayerIpUnbanEvent` and `PlayerUnbanEvent` are missing.

**What the Coder of 4f-0 changes - three files under `restructure/`,
nothing under `src/` or `tests/`.** Line numbers are those of
`restructure/smoke.ps1` today, 162 lines.

1. *Another jar than the built one.* Line 8 gets a fourth parameter,
   `[string]$Plugin = ''`. Line 18 becomes `if (-not $Plugin) { $Plugin =
   Join-Path $repo 'build/libs/EvictMapGenerator.jar' }`; line 19 stays;
   behind it the new line `$Plugin = (Resolve-Path -LiteralPath
   $Plugin).Path`. PowerShell does not tell `$Plugin` from `$plugin`, so
   every later line reads the same variable and none of them changes. The
   comment at the top gets, behind line 7, `#   pwsh restructure/smoke.ps1
   -Plugin <jar> -Out <file>     another jar than build/libs: a wrong one,
   or an older commit's`. Without this the wrong jars below cannot be
   tried without overwriting the built one.
2. *The line.* Behind `$fingerprint` (line 65): a comment, `# What
   start-up left behind: filters, gates, packet handlers, listeners, the
   parts in build order, menu numbers. One line per fact.`, then `$order =
   'js ...'` with the script above in it, taken from this plan as it
   stands. And a function `Read-Order([string]$folder, [string]$log,
   [string]$who)`: it throws ``"No start-up order in $folder.`n$log"`` when
   the log has no `__ORDER__ \d+`, and returns the lines of
   `$folder/order.txt`, each with `"${who}: "` in front.
3. *The hub.* In line 82 `$order` becomes the last entry of the list,
   behind `$fingerprint`. Behind line 85: `$hubOrder = Read-Order $hub
   $hubLog 'hub'`.
4. *The match server.* In line 124 `$order` becomes the last entry of
   `$matchCommands`, behind `$transfer`. Behind line 129: `$matchOrder =
   Read-Order $match $matchLog 'match server'`. Behind line 135 the second
   start is read the same way into `$againOrder`, and the script throws
   ``"The reused match server started up differently.`n..."`` with those
   lines when the two lists are not the same text.
5. *The report.* Between the loop of lines 155 to 158 and line 159:
   `$report += $hubOrder`, then `$report += $matchOrder`. The lines the
   script prints at its end (161, 162) stay as they are.
6. *The comment at the top* gets one more line behind line 4: `#   - what
   start-up left behind on both servers: chat filters, action filters,
   command gates, packet handlers, the listeners of each event, the
   plugin's parts in build order, the menu numbers.`

`restructure/verify.sh`: line 53 becomes `ok "boots; same commands, same
map, same start-up order"`, line 55 `bad "boots, but commands, map or
start-up order differ - '<' before, '>' now:"`, and line 56 gets `| cut
-c1-220` behind `head -40 "$OUT/smoke.diff"`, as the two checks below it
have: the `parts` line is over 550 characters long.

`restructure/smoke-before.txt` is written anew, from the jar built of the
commit of 4e-2 with nothing under `src/` changed: `./gradlew jar`, then
`pwsh -NoProfile -File restructure/smoke.ps1 -Out
restructure/smoke-before.txt`.

**What a right run prints.** On the console what it prints today: the
five lines about the maps and `PASS: hub and match server booted, leftover
patch removed, world transferred, 88 commands listed. Logs: ...`. The
file has 173 lines where it had 95: lines 1 to 7 as today; 8 to 47 the
hub's 40 lines above, each with `hub: ` in front; 48 to 85 the match
server's 38, each with `match server: ` in front; 86 to 173 the 88
commands, sorted, as today. Three runs on the same jar give the same file.
`grep -vE '^(hub|match server): ' restructure/smoke-before.txt` gives the
95 lines of `git show HEAD:restructure/smoke-before.txt`, and
`restructure/verify.sh` ends in `VERIFIED` with the server check reading
`ok    boots; same commands, same map, same start-up order`.

**The wrong jars it must catch.** One mistake each, in
`EvictMapPlugin.java` (line numbers of today). Each jar is built outside
the working tree - `git archive HEAD` into a folder under `build/`, the
one edit, `gradlew jar` there, as `tests/round/compare.ps1` builds its old
jar - and run with `pwsh restructure/smoke.ps1 -Plugin <jar> -Out
build/verify/smoke-wrong-N.txt`. Against the frozen list each must differ
in the lines named and in no other:

| # | The edit | Differs |
|---|---|---|
| 1 | `wordFilter.install();` (652) moved in front of `mutes.install();` (646) | `chat filters`, both roles: `WordFilter` in front of `Mutes` |
| 2 | `playerLock.install();` (305) moved in front of `warnings.install();` (300) | `command gates`, both roles: `Warnings$CommandGate` in front of `PlayerLock$CommandGate` |
| 3 | a second listener, `Events.on(TileChangeEvent.class, tileChangeEvent -> {});`, in front of line 546 - what 4f would do by installing `CoreCapture` twice | `event TileChangeEvent`, both roles: ends in `plugin plugin` |
| 4 | `workerBans.install();` once more, in front of `if (duelWorker) {` (308) | the hub only: `event PlayerBanEvent` and `event PlayerIpBanEvent` read `plugin plugin`. The match server's lines stay, `WorkerBans.install()` runs once however often it is called |
| 5 | the field `history` (162) declared in front of `matchmaking` (159) | both roles: the `parts` line and nine `menu number` lines - `history` 0 and 1, `matchmaking` 2 to 7, `spectateMenu` 8 |
| 6 | `banMenu.install();` (299) deleted | both roles: the line `packet AdminRequestCallPacket by Extinction.bans.BanMenu` is missing |

The Chef tried all six, as two jars - edits 1, 3, 4 and 5 in one, 2 and 6
in the other: every line named differed as written and no other line did.
The Coder builds them one by one and lists the six diffs in the report.

- **Why every listener of the plugin is the one word.** Written with its
  class, the two tile events would read `Extinction.EvictMapPlugin` before
  4f and `Extinction.round.CoreCapture` after it. The price: the list does
  not tell the ban screen from the VPN prefetch, nor the join list from
  the two listeners behind it. Those lines are not touched; see order 4.
- **What it cannot see:** anything that happens in a tick - the update
  trigger, the scan, the server-list count. `smoke.ps1` sends all its
  lines at once and the server may run them before its first tick. An
  `install()` that guards itself against a second call (`BanScreen`,
  `WorkerBans`) hides that second call.
- **What the Reviewer of 4f-0 looks at:** `git diff HEAD --stat` names the
  three files and this plan, nothing else; the script in `smoke.ps1` is
  the script of this plan, character for character; the six wrong jars;
  three equal runs; `verify.sh` whole.
- **Later steps.** Step 5 renames parts and some of their classes: the
  lines change in those names and in nothing else, and that plan says so.

**Not built, and what stands in its place.**

*2. `serverListCount=` in the round proof - no.* The word would come from
`Core.settings.has("totalPlayers")`: `set` on a hub from its first tick,
`unset` on a match server for ever. It would see two mistakes: the call
`metrics.refreshAdvertisedPlayerCount()` lost, or standing outside the hub
block of the update trigger. Both are about where one line of the plugin
stands, and comparison 3 now prints that line with the role test in front
of it and `restart.update(` behind it; that the moved method lost nothing
is comparison 1. The value of the count it could not write - a clock
refreshes it once a second. Against that: a changed `drive.js` changes
every `game:` line of all six transcripts, so the old jar has to play
itself three times again, two wrong jars have to be built to show the
word works, and the hash values and this plan's quotes move. Too much for
one line whose place a diff shows.

*3. A scene step that regenerates in place - no.* The Reviewer of 4e-2
built a jar with `elimination.beginRound();` behind
`assignConnectedPlayersAndRecordStats();` in `generate()`; the round proof
passes it, six `ok`. The reason is order 6: at a round change nobody is
connected while `generate()` runs. Why no step is built for it:

- 4f changes two words in `generate()` - an owner's name in front of
  lines 807 and 820 - and no line between them. `elimination.beginRound()`
  is line 810. The list is that of 4e-2, whose Reviewer read it; 4f has to
  keep it, and keeping a list is what a text comparison shows best.
  Comparison 3 prints `terrainGenerator.generate(`,
  `refreshWorldIndexes();`, the eleven `beginRound(` and `startRound(` and
  `assignConnectedPlayersAndRecordStats();` in the order of the file, old
  against new: a call of the list that moved, went or was joined into
  another method shows there, whoever is connected.
- A step `oregen gen <seed>` with players connected would not catch that
  jar as it stands. When `generate()` returns, the list of eliminated
  teams is empty on both jars. The wrong order shows only while the scan
  hands out teams, and there only one line reads the old list on a hub:
  `chooseUnusedPersonalTeamId` leaves an eliminated team's colour out of
  the colours a new team must keep clear of. (The other reader,
  `registeredTeammateTeam`, runs only under the team-mate rule of a Teams
  match and needs the same chance.) So a player of the new round must
  draw a number that was out in the old round, and the next draw must
  turn on that one colour: a seed to be searched for, and a step that
  passes the wrong jar until it is found.
- No step after 4f touches the list: step 5 renames, steps 6 and 7 change
  no code.

*By eye instead:* in the diff of the plugin, `generate()` shows two
changed lines and both only gained a name in front; comparison 3 prints
no difference between `terrainGenerator.generate(` and the `if
(!duelWorker)` behind the scan; in `TeamManager.beginRound` nothing was
added. The hole itself is written into step 4e, "Proving a round", for
whoever changes the list later.

*4. The helper's stop - left.* When a field of state reads `in N places`,
the next condition throws `TypeError: Cannot call method "toArray" of
undefined` (`noRuins`, or the like in `noCapture`), and the scene ends
with `__FAILED__` at its first step. The scene still fails, and the cause
is not hidden: the state before the first step is written first, so the
first `DIFFERENT` line `compare.ps1` prints is the `state ... = in N
places - ...` line with every place and its value; the `ERROR in the
condition` it prints beside it is this stop, not a second defect. What is
lost is the later steps of that one run. A scene cannot go on meaningfully
anyway when the field is `slots` - which of two lists is the round's? -
and for the others a fix means a guess of that kind in six conditions. 4f
adds no field whose name the helper looks for, so the case does not arise
from a right jar. Fixing it changes `drive.js` and with it every quoted
hash value. If the helper is opened for step 5 - it has to learn new
names there, or the proof ends - it is fixed then.

### What the Reviewer compares

Against the commit before - the one of step 4f-0, which under `src/` and
`tests/` is the commit of 4e-2. Access words and the names in front are
left out; with that, every moved line is the old line.

```bash
mkdir -p build/verify
F="EvictMapPlugin matches/worker/Referee round/TeamManager round/RoundEnd round/CoreCapture server/Metrics map/EvictTerrainGenerator"
norm() { tr -d '\r' | sed -E 's/\b(public|private) //g; s/duelWorkerReferee::/this::/g; s/\b(duelWorkerReferee|teamManager|roundEnd|coreCapture|metrics|terrainGenerator|event)\.//g'; }
flat() { norm | sed -E 's/^[ \t]+//' | grep -vE '^$|^import |^package ' | LC_ALL=C sort; }

# 1 - nothing lost, nothing from nowhere
for f in $F; do git show HEAD:src/Extinction/$f.java; done | flat > build/verify/4f-old.txt
for f in $F; do cat src/Extinction/$f.java; done | flat > build/verify/4f-new.txt
LC_ALL=C comm -23 build/verify/4f-old.txt build/verify/4f-new.txt
LC_ALL=C comm -13 build/verify/4f-old.txt build/verify/4f-new.txt

# 2 - the role: the same 34 lines
role() { sed 's/duelWorkerReferee/R/g' | grep 'duelWorker' | sed -E 's/^[ \t]+//'; }
diff <(git show HEAD:src/Extinction/EvictMapPlugin.java | role) <(role < src/Extinction/EvictMapPlugin.java)

# 3 - what start-up, a new round and a tick call, and the role tests among them, in the order of the file
calls() { grep -oE 'Events\.(on|run)\([A-Za-z.]+|[A-Za-z.]+\.(install|installChatFilter|start|load|begin|generate|apply|applyMatchMode|applyModeToRound|announceSpectator)\(|guarded\("[^"]*"|[A-Za-z.]+\.(update|updatePauseTracking|beginRound|startRound)\(|(scheduleConnectedPlayerAssignmentScan|assignConnectedPlayersAndRecordStats|refreshWorldIndexes|refreshAdvertisedPlayerCount)\(\);|if \(!?duelWorker\)'; }
diff <(git show HEAD:src/Extinction/EvictMapPlugin.java | calls) <(calls < src/Extinction/EvictMapPlugin.java)
```

**Comparison 1.** The first `comm` - lost - prints ten lines, what this
plan names as replaced: the heads of `configureWorkerReferee`,
`handleRoundVictory` and `reportRoundEnd`; the old constructor head of
`TeamManager` and the plugin's line 107 that calls it; the calls
`configureWorkerReferee();`, `handleRoundVictory(winner);` and
`reportRoundEnd(winner);`; line 980; line 1 of `Metrics`. The second -
from nowhere - prints 41 lines: the four new heads (`install` twice,
`applyModeToRound`, `announceSpectator`) and the two changed ones; the
new field of `Referee` and its line `this.teamManager = teamManager;`; the
three new fields of `TeamManager`, the eight lines of its new constructor
head and its three new assignments; lines 909 and 980 in their new
wording; the six new or changed calls of the plugin, the constructor's on
two lines; the six new comments and the new line 1 of `Metrics`; three
bare `}`. A line of a moved method that is in neither list is in both
files: it moved whole.

**Comparison 2** prints nothing: the 34 lines stand at 88, 89, 150, 169,
183, 184, 206, 211, 234, 282, 308, 385, 420, 434, 445, 455, 459, 503, 511,
523, 552, 568, 613, 635, 642, 654, 680, 776, 790, 791, 826, 892, 985 and
994 today, none of them in a block that moves.

**Comparison 3** was widened on 2026-11-29: it now also lists
`terrainGenerator.generate(`, the four calls that get an owner's name -
printed without it, so old and new read alike -, `begin(`, `Rules.apply(`
and `Rules.applyMatchMode(`, and every `if (duelWorker)` and `if
(!duelWorker)` that stands on a line of its own. On the commit of 4e-2 it
lists 104 entries in the order of the file - `init`, `seedBan`,
`bootstrap`, `registerClientCommands`, `generate`, the scan,
`handleVictory`. After 4f it prints five differences and no other:

1. `duelWorkerReferee.install(` new, between the first `if (duelWorker)`
   and `workerBans.install(`;
2. `duelWorkerReferee.applyModeToRound(` new, between the `if
   (duelWorker)` behind `scheduleConnectedPlayerAssignmentScan();` and
   `Rules.apply(`;
3. `duelWorkerReferee.announceSpectator(` new, between the first
   `guarded("duelWorker join"` and `guarded("playerData join"`;
4. `Events.on(TilePreChangeEvent.class` and `Events.on(TileChangeEvent.class`
   gone, `coreCapture.install(` in their place;
5. one `assignConnectedPlayersAndRecordStats();` gone, between the `if
   (!duelWorker)` of `generate()` and the `if (duelWorker)` of
   `handleVictory`: the scan's own call, which moved with the scan.

What it settles without anyone reading: `refreshAdvertisedPlayerCount();`
stands between `if (!duelWorker)` and `restart.update(`;
`scheduleConnectedPlayerAssignmentScan();` between
`duelWorkerReferee.begin(` and the `if (duelWorker)` of the four switches;
and the list of `generate()` reads `terrainGenerator.generate(`,
`refreshWorldIndexes();`, `hexGrid.beginRound(`, `elimination.beginRound(`,
`roundTime.startRound(`, `teamManager.beginRound(`, `playtime`,
`attrition`, `fullAssault`, `inviteManager`, `roundEnd`, `roundTime`,
`extinctionWave` each with `.beginRound(`,
`assignConnectedPlayersAndRecordStats();`, `if (!duelWorker)` - fifteen
entries, as today. It does not see a call hidden inside another method:
that is comparison 1 and the search for `Time\.run` below.

**Two jars compared byte for byte** - not ordered here, but for whoever
does it: `git checkout-index` and `git archive` write CRLF on this
machine, while some files of the working tree have LF
(`round/CoreCapture.java` is one). The line ends change one name the
compiler makes up for debugging in `CoreCapture.class` and nothing else;
and Gradle does not build again when only line ends changed. Compare jars
built from trees with the same line ends, after `./gradlew clean`.

| Search | Finds |
|---|---|
| `grep -rc "Events\.\(on\|run\)(" src/Extinction \| grep -v ":0"` | `Bans` 4, `BanScreen` 2, `WorkerBans` 2 as today; the plugin 12, where it had 14; `CoreCapture` 2 |
| `grep -rn "Events\.fire" src/Extinction` | two lines as today: `GameOverEvent` now in `RoundEnd`, `WorldLoadEvent` now in the generator |
| `grep -rn "totalPlayers\|refreshAdvertisedPlayerCount" src/Extinction` | in `Metrics` the comment, the method, the setting and the log text; `DiscordStatus`' own two lines as today; one call in the plugin, inside `if (!duelWorker)` and above `restart.update()` |
| `grep -rn "Time\.run" src/Extinction/round` | eight lines: the seven of today and the scan's in `TeamManager` |
| `grep -rn "refreshingWorldIndexes" src/Extinction` | four lines: the field and two writes in the generator, one read in the plugin's `WorldLoadEvent` listener |
| `grep -n "victoryHandler\|setElimination\|setRoundEnd\|setInviteManager\|setDuelMode" src/Extinction/EvictMapPlugin.java src/Extinction/round/RoundEnd.java` | what the commit of 4e-2 shows; no line more, none less |
| `grep -rn "Dialogs" src/Extinction/matches/worker/Referee.java src/Extinction/round src/Extinction/server/Metrics.java src/Extinction/map` | nothing |
| `git diff HEAD --stat -- src tests restructure/smoke.ps1 restructure/smoke-before.txt` | seven files: the plugin and the six. No test, no other file, and neither file of the server check |
| `git diff HEAD -- src/Extinction/EvictMapPlugin.java \| grep -c "^+[^+]"` | 13: every added line is in the table "In the plugin" |
| `for f in tests/round/drive.js tests/round/compare.ps1 tests/round/scenes/*.js; do git hash-object $f; done` | the eight values of "Callers, tests, docs" |

Then by eye, in this order: the diff of `init`; the update trigger;
`generate()`, two changed lines; `handleVictory` and, in `RoundEnd`, the
three moved methods line by line; `Metrics`; the three new methods of
`Referee` against lines 386-413, 460-486 and 683-733 of the old plugin;
the two tests in the constructor call of line 107 and in `TeamManager`'s
constructor, spectator first, locked second, as line 980 has them.

### Where it could go wrong without anyone noticing

1. **Two calls joined because they look alike.**
   `metrics.refreshAdvertisedPlayerCount()` put inside `metrics.update()`
   runs behind `restart.update()`; `applyModeToRound` put inside `begin()`
   runs once and before the test for generation; `announceSpectator` put
   inside `handlePlayerJoin` runs inside "duelWorker join";
   `refreshWorldIndexes()` put inside the generator's `generate` is a
   rewrite; `assignConnectedPlayersAndRecordStats()` put inside
   `TeamManager.beginRound`, now its neighbour, runs in front of seven
   `beginRound` calls of the list - and no scene shows it, because nobody
   is connected at a round change. Every one of them works, and none is
   this step. Comparison 3 shows each: the call is missing from the
   plugin's list.
2. **The greeting stays outside `guarded`.** Today a failure there ends the
   listener and the two behind it; wrapped, it would be logged and
   swallowed.
3. **The server-list count and the round-end report** are the two moved
   pieces no running check sees: the count never was, the report goes to
   Discord. Each is moved whole; comparison 1 shows that, comparison 3
   where the count's call stands, and the Reviewer reads both.
4. **The two tile events** are registered once, on both roles, by the one
   `install` call. Registered twice nothing follows - the second handler
   finds the map empty - so only the order lines of step 4f-0 say so.
5. **A role test that slips into a moved method** - `if (!active) return;`
   at the top of a new `Referee` method, as its neighbours have it - changes
   nothing on a server and gives the role a second home. The second `comm`
   prints such a line.
6. **`Referee.install` outside its `if`** would make a hub ask for team
   mates and free wiped teams. The round proof's hub scenes show both
   handlers as `null`, from the state before the first step on.
7. **The scan** keeps its order: the serial one up, the first run in one
   tick, then the log line; in a run the three tests, then the first joins
   noted, then the teams. Moved whole. **Its two tests keep their places:**
   the spectator's first, the lock's second, in the plugin's line 107, in
   the constructor's head and in the call of line 980. Exchanged, a
   locked account lands on the team of the spectators after a reload -
   `hub-round` step 42 shows it; a guest of a match server who is met by
   the scan and not by the join list shows in no scene.
8. **`handleRoundVictory`** keeps its five statements: the next seed, the
   log line, the report, `GameOverEvent`, the restart. The report still
   reads the sentence `RoundEnd` wrote just before it called the handler.
9. **Names the round proof looks for.** A new field called like one of
   its fields of state - `inviteManager`, `victoryHandler`, `random`,
   `slots` and the rest of the table in step 4e - in a part or in any
   object of a round class it can reach, or a public method of a part
   called like one of its questions, reads `in 2 places` and fails the
   scene. A second object of a round class - this step builds none - is
   named in `state objects of the round:`. Loud, not silent - and the
   reason `applyModeToRound` takes arguments. Read it right when it
   happens: the scene stops at its first step with `ERROR in the
   condition: TypeError: Cannot call method "toArray" of undefined`. That
   is the helper giving up ("Not built", item 4), not a second defect; the
   first `DIFFERENT` line names the field and both places.
10. **The crown and the globe.** Two texts with a sign outside ASCII; the
    first moves. The texts list compares them byte for byte.
11. **An editor's help.** "Move method", "inline", "optimise imports"
    rewrite more than they say. The diff of the plugin must show removed
    blocks and the lines of the table, nothing else.

### Left as it is, on purpose

- **Four role switches in the plugin**: a ban, a victory, and the two
  tests of the scan. They are what is left when no feature decides the
  role for another.
- **`RoundEnd` calls the plugin, which calls `RoundEnd`.** `victoryHandler`
  stays a handler so that the three victory paths keep their last line.
  With the switch inside `RoundEnd` the field and the plugin's method
  would go: three changed lines in the paths step 4e moved, and a name
  the round proof looks for. A change of its own, after the pause.
- **`handleRoundVictory` is handed three parts at each call** and
  `applyModeToRound` three. A field for each would need a line in
  `bootstrap()` and can be forgotten; an argument cannot.
- **The plugin calls `terrainGenerator.refreshWorldIndexes()` itself,**
  right behind `generate`. As the generator's last pass it would be one
  call less to remember; that rewrites the `return` of a method step 4d
  proved line by line.
- **A spectator reads two greetings** that say nearly the same,
  `welcomeSpectator`'s and the moved one; both now stand in `Referee`.
  Making them one changes what a player reads: the owner's word.
- **`assignConnectedPlayers(Predicate)`** with one argument has no caller.
  It stays.
- **Names**: `configure...` became `install` because it needed a name in
  its new file; every other piece keeps its name -
  `assignConnectedPlayersAndRecordStats`, `freeEliminatedDuelTeam`,
  `prechanged`, `handleRoundVictory` beside two `handleVictory`. Step 5.
- **Comments** move as they are, the wrong one over
  `ADVERTISED_COUNT_REFRESH_MILLIS` too. Step 5.
- **Sizes afterwards,** by the dry run below: the plugin 708,
  `TeamManager` 846, `Referee` 746, `CoreCapture` 611, `RoundEnd` 589,
  `EvictTerrainGenerator` 328, `Metrics` 71. A line more or less is no
  finding. `Metrics` stays under the 100 lines the rules look at twice:
  it is two small things about the hub's player count, and no neighbour
  wants it.

### Checked against the tree after 4e-2

This plan was written before step 4e was built. On 2026-11-29, with 4e-2
committed (`05cbb61`, working tree clean), the Chef read it against the
tree. **4f can be built as planned;** what it counted on from 4e is there:

| This plan counted on | In the tree |
|---|---|
| the parts `roundTime`, `hexGrid`, `coreCapture`, `teamManager`, `elimination` as fields of the plugin, in this order, above `duelWorkerReferee` | lines 104-108, `duelWorkerReferee` in 110; 47 parts in the order of order 1 |
| `new TeamManager(roundTime, hexGrid, coreCapture)`, with `roundTime` a field of `TeamManager` and `assignConnectedPlayers`, `assignSpectator`, `playerUuidsForTeam`, `leaderUuidOf`, `displayTeam`, `setTeammateResolver`, `setDuelFfaReducedStartDistance` still its methods | so; the call stands on one line, 107 |
| `elimination.setDuelEliminationHandler`, `.isActivePersonalTeam`, `.setDuelSurrenderRestoresFallenCores`; `roundEnd.setDuelMinimumTeams` | so, all public |
| `RoundEnd` holds `roundTime`, `teamManager`, `victoryHandler` and `lastVictoryDescription()`, imports `Log`, ends its victory paths in `victoryHandler.get(winner)`, and gets `this::handleVictory` as its last argument | so; the three paths end in lines 301, 398 and 465 |
| `CoreCapture` is public to build, holds `suppressCoreChangeEvents` and the two setters, and `handleCoreChange(coreBuild, attrition)` keeps its head | so |
| `bootstrap()` ends in the six lines, `generate()` begins its list with the four calls | lines 675-680; 809-812, `elimination.beginRound();` the second |
| `Referee`, `Metrics` and `EvictTerrainGenerator` as they were | not touched since step 4d |
| the round proof, and the names it looks for | as "Proving a round" in step 4e describes it; the eight files of `tests/round/` are those of the commit of 4e-1 |

What was put right in this plan on that day:

- **every line number** - they were those of the commit of step 4d and are
  now those of `05cbb61`; in the six other files the places are given by
  the member a piece goes behind and that member's line;
- **the constructor call** of line 107 is written on two lines, and the
  plugin's diff has 13 added lines, counted, where the plan said "about a
  dozen";
- **comparison 3** lists 104 entries, not 77, and was widened: it now
  holds the list of `generate()`, the four calls that get an owner's name,
  and the role tests - so that what no scene sees is at least printed;
- **the three passages about the round proof** - "Callers, tests, docs",
  "What proves it", point 9 of "Where it could go wrong" - describe the
  proof as it is: the start-up block, the wider search for a field of
  state, the objects line, 48 steps in `hub-round`;
- **two things the earlier plan did not say:** `setStillCompeting` is the
  one statement of `install` no scene reaches, and the order of the two
  tests handed to `TeamManager` is seen on the hub only ("Where it could
  go wrong", point 7);
- **the sizes afterwards** are counted, not guessed;
- **the addition to the server check** was tried inside the server check,
  on the jar of 4e-2, with six wrong jars, and is now step 4f-0; the word
  in the round proof and a scene step that regenerates in place are
  decided against, the helper's stop is left ("Built before 4f").

**A dry run.** To see whether the plan can be followed without a
question, the Chef let a script follow it: on a copy of the commit
outside the working tree, by nothing but the line numbers, places and
replacements written above - no line was thought up. The copy is thrown
away; the Coder builds from this plan, not from it. What it showed:

- every place the plan names is where the plan says, and the result
  compiles at the first go, the eleven imports gone;
- the texts list (`Inventory.java`) is identical to `inventory-before.txt`;
- comparison 1 prints the ten and the 41 lines described, comparison 2
  nothing, comparison 3 the five differences and 105 entries; every row of
  the search table holds; the plugin's diff has 13 added lines; seven
  files differ, 101 files stay;
- the server check with the order lines gives the same 173 lines as the
  jar of 4e-2;
- the round proof, the jar of step 4d against that jar: `PASS`, six `ok`
  with 3620, 1756, 347, 655, 397 and 422 lines.

Not done with it: `restructure/verify.sh` as a whole, the nine tests, the
settings, data and map checks. The Coder and the Reviewer run those.

## Step 5 - Names and comments

The owner's word: no new features, no behaviour change - the code as it
is, readable for real people. Names that still say what the thing was in
the Evict days or before a cut get the name of what they are now;
comments that describe a shape that is gone are put right; comments that
are too long are cut to rule 6 of `docs/CODE_RULES.md`. All moving is
finished with step 4f: every file is in the folder where it stays.

Four sub-steps, each one commit, each planned, built, reviewed and signed
off on its own:

| # | What | Touches | What proves it |
|---|---|---|---|
| 5a | The checks learn the second names, and the step's tools are built. No code of the plugin | `restructure/`, `tests/round/drive.js`, `tests/data-file/Drive.java`, `docs/CODE_RULES.md` (rule 6, already in the working tree) | `restructure/verify.sh` says what it said before, on the unchanged jar; the transcripts and outputs of a run before the edits and of a run after them are the same bytes |
| 5b | The renames: 13 files, 61 names. Applied by a tool from a list, no edit by hand | `src/`, the nine tests, `plugin.json`, `restructure/smoke-before.txt`, two words of `CLAUDE.md` | the compiler; the compiled code before and after is the same instruction for instruction once the old names are read as the new ones; `verify.sh`; the Reviewer makes the same tree from the last commit and the list |
| 5c | Dead weight in the code: imports that do nothing, names written out in full, two methods nobody calls | `src/` | 225 of the 227 class files are the same bytes, the two others lack one method each; `verify.sh` |
| 5d | Comments: a first sentence for every file, what is no longer true, what is longer than rule 6 allows | `src/`, comments only | all 227 class files are the same bytes; the texts-and-numbers list |

**The Chef tried the step in a copy outside the repository** (the tree of
commit 9a60ed2), so the lists below are not guesses:

- the 61 names of 5b applied by a script: the tree compiles at the first
  try, and the nine tests compile against it and pass;
- `javap -c -p` of all 227 classes before and after: 76,427 lines, **no
  line differs** once the list is applied to the old side; a tree with one
  deliberately wrong line (a local variable `teams` that shadows the
  renamed field in one method of `RoundEnd` - it compiles) differs in 114
  lines;
- the texts-and-numbers list of the renamed tree, and of the tree after
  5c, is `restructure/inventory-before.txt`, line for line;
- a jar of the renamed tree boots as hub and as match server under
  `Extinction.ExtinctionPlugin`; the server check differs from
  `restructure/smoke-before.txt` in 18 lines and only in ten field names;
- the round proof with a helper that looks five fields up under both
  names: the jar of step 4d against the renamed jar, `PASS`, six `ok` with
  3620, 1756, 347, 655, 397 and 422 lines; all twelve transcripts are the
  same bytes as those of the last passing run with the committed helper
  and the jar of 4f;
- the work of 5c done by a script: compiled without debug information,
  225 class files are the same bytes, `Teams.class` and `Secrets.class`
  differ.

### For the owner

Nothing is open. What he will see in the file tree after 5b, as agreed:

```text
src/Extinction/
  ExtinctionPlugin     was EvictMapPlugin
  round/Teams          was TeamManager
  round/Invites        was InviteManager
  round/Hexes          was HexGrid
  map/MapGenerator     was EvictTerrainGenerator
  map/Resources        was ResourceGenerator
  map/Seeds            was EvictRuntimeState
  matches/MatchFolder  was WorkerFolder
  matches/MatchReports was WorkerReports
  matches/menus/PlayMenu        was Matchmaking
  players/HistoryMenu           was History
  discord/DiscordCommands       was DiscordModeration
  discord/chatlog/ChatLogSetup  was DiscordGuildSetup
```

101 files in 14 folders, two at the top, as before. For his test on the
server after step 7: commands, texts, files and the jar's name are
untouched; `plugin.json` names the new main class, so the jar must be
copied whole, as always. One thing only he can know: if an admin keeps a
`js` line of his own that names a class of the plugin
(`Packages.Extinction.round.TeamManager` and the like), it needs the new
name. Nothing in the repository holds such a line.

### What stays exactly as it is

Everything under "What never changes" at the head of this plan, and in
this step in particular:

- every string, character and number in `src/`: `inventory-before.txt`
  is not written anew in step 5, in none of the four sub-steps. A line of
  it that differs is a defect. This covers commands and their texts, log
  lines, the stage names of `guarded(...)` (`"teamManager join"`,
  `"duelWorker join"`, `"matchmaking leave"`, `"history leave"`), property
  keys, tables and columns, file names (`duel.properties`,
  `evict-players.db`, `config/evict.env`, `duel-workers/duel-<port>`), the
  launch switch `evict.duelWorker`, the HUD id `duel-hud`, thread names
  (`evict-duel-spawn`, ...), the log prefix `[EvictMapGenerator]`;
- the jar's name, `plugin.json` `name`, `build.gradle`, `check.sh` (it
  looks for the revision line in every file under `src/Extinction`, not in
  a file by name), `.github/workflows/build.yml`;
- `Config`'s fields that mirror a key (`duelServerIp`, `duelServerPort`,
  `duelMaxWorkers`, `duelWorkerMap`, `duelWorkerJar`,
  `DEFAULT_DUEL_WORKER_MAP`), `Console.duelServerSettings` (it prints the
  line `duel server: @` from those keys), `BannedWords`;
- **every enum constant, and every record component but one.**
  `tests/data-file/Drive.java` writes the component names of the records
  it is answered with into `answers.txt`, `tests/config-file/Probe.java`
  writes two records of `Config` through their own `toString()`; a
  renamed component there would make the two jars of those checks differ.
  The one exception is `duelPlayers` of `Snapshot`, a private record of
  `DiscordStatus` that no check reaches and nothing prints whole;
- every member a check or a test looks up by its name as text - the lists
  are under "The checks know names";
- the order of everything: no line of code moves in step 5. 5b replaces
  words inside lines, 5c takes lines out and puts import lines in, 5d
  changes comment lines.

### Corrections of the outline

Checked against the tree after 4f; where this section and the rename
table under "Target tree" differ, this section holds.

- **Every name of the table still fits its file, and no new name is taken.**
  None of the 13 new class names stands anywhere in `src/` or `tests/` as
  a name today. `Teams` is also a class of the game
  (`mindustry.game.Teams`); no file of the plugin imports it or
  `mindustry.game.*`, and `Vars.state.teams` is a field, so nothing
  collides. `tests/PlayMenuTest.java` has carried the name `PlayMenu`
  since step 1b.
- **`duelMode` becomes `inMatch`, not `matchMode`.** `matchMode()` is the
  referee's question for the mode (`MatchMode`), and the round proof asks
  it by that name.
- **The role flag `duelWorker` becomes `matchServer`,** in the plugin and
  in `RoundEnd`. The rule of the table stays - "Worker" in a class name
  means the code runs on the match server -, but a yes-or-no called
  `worker` reads badly (`if (worker)`, `!worker`); the docs, the checks
  and `drive.js` say "match server".
- **In `Config` only five private checkers are renamed** (they lose
  `WithoutSaving`; their saving twins went in step 4b). The fields that
  keep `EvictSettings`' names stay: `Probe.java` reads `Config` by name
  on two jars, and a name that mirrors nothing wrong is not worth a second
  name in a check.
- **`Matches.ActiveDuel` becomes `ActiveMatch`** with the methods around
  it; the table named the methods only.
- **Not renamed, though the notes proposed it:** `isRoundActiveForSystems`
  (the round proof asks it by name; the name is odd, not untrue);
  `startRound` beside `beginRound` in `RoundTime`, and `RoundTime` itself
  (5d gives `beginRound` its missing comment line); `handleRoundVictory`
  (5d says in one line that it is the hub's); `searchPlayerInfo`,
  `findPlayerInfoByUuid`, `PlayerInfo` (`Drive.java` asks them by name);
  `scanSpectator`, `scanLocked` and the constructor of `Teams` (only step
  42 of `hub-round` guards the order of the two tests - nothing there is
  touched); `prechanged`; `welcomeSpectator` beside `announceSpectator`;
  `scheduleConnectedPlayerAssignmentScan`; `neighbors` beside
  `neighbourSlots`; `recordCasualDuelResult`, `insertDuelMatch` (a 1v1).
- **No method lost its last caller in the restructure.** Measured: the
  tree of the commit before step 1b and the tree of today compiled, every
  method looked for in every class's list of what it calls. 45 methods
  that are not a record's accessor or an answer to an interface of the
  game have no caller today; every one of them had none before step 1b.
  `Teams.assignConnectedPlayers(Predicate)` is among them - the plugin
  called the one with two arguments then as `Teams` does now. So "left
  over from the cuts" is nobody. What goes and what stays is decided
  under 5c.
- **`Hexes` keeps the import of its own `HexSlot`.** The notes called it
  useless; `HexGeometry`, the second class of that file, stands outside
  `Hexes` and needs it. Without it the file does not compile.
  `CoreCapture`'s import of its own `CoreMarkerFloor` is useless and goes.
- **Shortening long comments is step 5, not step 6** - the owner's word
  of 2026-11-29, now rule 6. Step 6 gets only what a comment had to drop
  and `docs/GAMEPLAY.md` does not have (5d, hand-in).

### What depends on a name at run time

Looked for in all of `src/`, `tests/`, `restructure/`, the docs, the build
files and the workflow.

| What | Where | What follows |
|---|---|---|
| The mod loader loads the class named in `plugin.json` `main` | `"main": "Extinction.EvictMapPlugin"` | 5b: `Extinction.ExtinctionPlugin`. A wrong value: the plugin does not load, the server check says so. The loader takes the mod's own name from `name`, which stays |
| `Class.forName` in `src/` | one: `org.sqlite.JDBC` in `PlayerDb` | not ours; nothing |
| Reflection in `src/` | `cause.getClass().getSimpleName()`, four times, on a caught exception of Java's | nothing: the plugin declares no exception class |
| A class or field name written to a file or the database | none. Keys, tables, columns and file names are string literals | nothing; the texts-and-numbers list guards the literals |
| A record's own `toString()` carries the record's name and its components' names; `javap -c` does not show them | 5b renames two records (`MatchHistory.DuelMatch`, `Matches.ActiveDuel`) and one component (`duelPlayers` of `Snapshot`, a private record of `DiscordStatus`) | nothing: all three are read through their accessors only, none is put whole into a text, a log line or a file. Read for this plan: every use of `Snapshot` in `DiscordStatus`, of `ActiveDuel` in `Matches` and `SpectateMenu`, of `DuelMatch` in `History` and `MatchHistory`. The Reviewer of 5b reads the same places |
| Enum constants written to files (`MatchMode`'s ids travel in the handshake) | `matches/MatchMode` and others | none is renamed |
| Saved settings | `Core.settings`: `"totalPlayers"`, `"port"` | string literals |
| Rhino: console `js` and `/js` | the plugin holds no script. Three checks hold one each: `$order` in `restructure/smoke.ps1`, `$hexes` in `restructure/maps.ps1`, `tests/round/drive.js` | "The checks know names" |
| Names held as text in the nine tests | two classes: `"Extinction.discord.DiscordModeration$Interaction"` in `ModerationDiscordTest` and `"Extinction.discord.chatlog.ChatLogReporter$Channel"` in `MatchHistoryTest`. Members: `holds`, `formatMatch`, `byPort`, `pending`, `payload`, `definitions`, `api`, `client`, `applicationId`, `parse`, `run`, `punish`, `resolved`, `handshakeLoaded`, `mode`, `countdownStarted`, `matchStarted`, `paused`, `scheduler`, `spawnExecutor`, `workers`, `plainLine`, `format`, `settlePending`, `startFreezeApplied`, `settleSerial`, `startMatch` | the first class name follows in 5b as the `text` line of the list, the second stays; **none of the 27 members is renamed** |
| Stack traces | a log line of a failure names classes and methods | only when something fails; no check holds one |
| Lambdas | the game shows a listener as `Extinction.<folder>.<Class>$$Lambda...`; the server check cuts it to the class name | the classes it names (below) keep their names |

### The names - the whole list of 5b

This list is the file `restructure/renames.txt` (built in 5a, applied in
5b). It has three kinds of line and nothing else changes a name:

```text
file | <path today> | <path afterwards>
name | <where> | <old> | <new> | <also in comments: yes or no>
text | <one file> | <old text> | <new text>
```

`where` is `*` - every `.java` file under `src/` and the nine tests that
lie directly in `tests/` - or a list of files by their path of today. A
`name` line replaces the word wherever it stands as a whole name in code;
with `yes` also where it stands as a whole word in a comment. **It never
reaches into a string**: `"teamManager join"`, `"history leave"`, `/history`
and `Match History` stay. The entries with `no` are ordinary English
words (`history`, `runtime`, `terrain`, `data`, `duel`, ...): a comment
that says "the match history" must not become "the match historyMenu".
The numbers are what the Chef's trial replaced; the tool of 5a prints
its own and they must be these - 735 in code and 16 in comments, in 43
files of `src/` (587 changed lines) and three tests (16 lines).

**The 13 files** (`git mv`, so the history follows; each keeps its folder):

| Today | Afterwards |
|---|---|
| `src/Extinction/EvictMapPlugin.java` | `src/Extinction/ExtinctionPlugin.java` |
| `src/Extinction/round/TeamManager.java` | `src/Extinction/round/Teams.java` |
| `src/Extinction/round/InviteManager.java` | `src/Extinction/round/Invites.java` |
| `src/Extinction/round/HexGrid.java` | `src/Extinction/round/Hexes.java` |
| `src/Extinction/map/EvictTerrainGenerator.java` | `src/Extinction/map/MapGenerator.java` |
| `src/Extinction/map/ResourceGenerator.java` | `src/Extinction/map/Resources.java` |
| `src/Extinction/map/EvictRuntimeState.java` | `src/Extinction/map/Seeds.java` |
| `src/Extinction/matches/menus/Matchmaking.java` | `src/Extinction/matches/menus/PlayMenu.java` |
| `src/Extinction/players/History.java` | `src/Extinction/players/HistoryMenu.java` |
| `src/Extinction/discord/DiscordModeration.java` | `src/Extinction/discord/DiscordCommands.java` |
| `src/Extinction/discord/chatlog/DiscordGuildSetup.java` | `src/Extinction/discord/chatlog/ChatLogSetup.java` |
| `src/Extinction/matches/WorkerFolder.java` | `src/Extinction/matches/MatchFolder.java` |
| `src/Extinction/matches/WorkerReports.java` | `src/Extinction/matches/MatchReports.java` |

**The 61 names**, in the order of the file. "Where" names files by their
name of today, without `src/Extinction/` and `.java`.

**classes and nested types**

| Old | New | Where | In code | In comments |
|---|---|---|---|---|
| `EvictMapPlugin` | `ExtinctionPlugin` | everywhere | 1 in 4 files | 3 |
| `TeamManager` | `Teams` | everywhere | 50 in 14 files | 8 |
| `InviteManager` | `Invites` | everywhere | 11 in 5 files | 0 |
| `HexGrid` | `Hexes` | everywhere | 53 in 14 files | 1 |
| `EvictTerrainGenerator` | `MapGenerator` | everywhere | 8 in 4 files | 0 |
| `ResourceGenerator` | `Resources` | everywhere | 36 in 4 files | 0 |
| `EvictRuntimeState` | `Seeds` | everywhere | 14 in 6 files | 0 |
| `Matchmaking` | `PlayMenu` | everywhere | 34 in 7 files | 0 |
| `History` | `HistoryMenu` | everywhere | 10 in 4 files | not touched |
| `DiscordModeration` | `DiscordCommands` | everywhere | 11 in 5 files | 1 |
| `DiscordGuildSetup` | `ChatLogSetup` | everywhere | 8 in 2 files | 0 |
| `WorkerFolder` | `MatchFolder` | everywhere | 18 in 5 files | 1 |
| `WorkerReports` | `MatchReports` | everywhere | 13 in 3 files | 0 |
| `DuelMatch` | `PlayedMatch` | everywhere | 14 in 3 files | 0 |
| `ActiveDuel` | `ActiveMatch` | everywhere | 7 in 2 files | 0 |

**what holds an object of a renamed class**

| Old | New | Where | In code | In comments |
|---|---|---|---|---|
| `teamManager` | `teams` | everywhere | 97 in 7 files | 0 |
| `inviteManager` | `invites` | everywhere | 18 in 3 files | 0 |
| `setInviteManager` | `setInvites` | everywhere | 2 in 2 files | 0 |
| `hexGrid` | `hexes` | everywhere | 73 in 9 files | 0 |
| `terrainGenerator` | `mapGenerator` | everywhere | 5 in 1 file | 0 |
| `terrain` | `mapGenerator` | only in `commands/Console`, `map/EvictRuntimeState` | 4 in 2 files | not touched |
| `runtime` | `seeds` | everywhere | 33 in 5 files | not touched |
| `matchmaking` | `playMenu` | everywhere | 20 in 4 files | not touched |
| `history` | `historyMenu` | only in `EvictMapPlugin`, `commands/Player` | 6 in 2 files | not touched |
| `discordModCommands` | `discordCommands` | everywhere | 3 in 1 file | 0 |
| `data` | `storedPlayers` | only in `moderation/Mutes`, `moderation/Warnings` | 16 in 2 files | not touched |

**duel -> match, worker**

| Old | New | Where | In code | In comments |
|---|---|---|---|---|
| `duelWorker` | `matchServer` | everywhere | 42 in 2 files | not touched |
| `duelWorkerReferee` | `referee` | everywhere | 19 in 1 file | 0 |
| `duelChat` | `matchChat` | everywhere | 3 in 1 file | 0 |
| `isDuelSpectator` | `isMatchSpectator` | everywhere | 2 in 1 file | 0 |
| `duelMode` | `inMatch` | everywhere | 8 in 2 files | 0 |
| `setDuelMode` | `setInMatch` | everywhere | 2 in 2 files | 0 |
| `duelSurrenderRestoresFallenCores` | `matchSurrenderRestoresFallenCores` | everywhere | 5 in 1 file | 1 |
| `setDuelSurrenderRestoresFallenCores` | `setMatchSurrenderRestoresFallenCores` | everywhere | 2 in 2 files | 0 |
| `duelEliminationHandler` | `matchEliminationHandler` | everywhere | 6 in 1 file | 0 |
| `setDuelEliminationHandler` | `setMatchEliminationHandler` | everywhere | 2 in 2 files | 0 |
| `duelMinimumTeams` | `matchMinimumTeams` | everywhere | 5 in 1 file | 0 |
| `setDuelMinimumTeams` | `setMatchMinimumTeams` | everywhere | 2 in 2 files | 0 |
| `setDuelFfaReducedStartDistance` | `setMatchFfaReducedStartDistance` | everywhere | 2 in 2 files | 0 |
| `FFA_DUEL_MINIMUM_START_DISTANCE` | `FFA_MINIMUM_START_DISTANCE` | everywhere | 2 in 1 file | 1 |
| `freeEliminatedDuelTeam` | `freeEliminatedTeam` | everywhere | 2 in 1 file | 0 |
| `activeDuelByUuid` | `activeMatchByUuid` | everywhere | 7 in 1 file | 0 |
| `activeDuels` | `activeMatches` | everywhere | 4 in 4 files | 0 |
| `tryReturnToActiveDuel` | `tryReturnToActiveMatch` | everywhere | 2 in 2 files | 0 |
| `viewDuel` | `viewMatch` | everywhere | 2 in 2 files | 0 |
| `connectedDuelPlayers` | `connectedMatchPlayers` | everywhere | 6 in 4 files | 0 |
| `cachedConnectedDuelPlayers` | `cachedConnectedMatchPlayers` | everywhere | 4 in 1 file | 0 |
| `duelPlayers` | `matchPlayers` | everywhere | 6 in 1 file | not touched |
| `duels` | `active` | only in `matches/Matches`, `matches/menus/SpectateMenu` | 7 in 2 files | not touched |
| `duel` | `match` | only in `matches/menus/SpectateMenu` | 3 in 1 file | not touched |
| `findDuelHistory` | `findHistory` | everywhere | 3 in 3 files | 0 |
| `loadDuelHistory` | `loadHistory` | everywhere | 2 in 1 file | 0 |

**names that say what the thing was before a cut**

| Old | New | Where | In code | In comments |
|---|---|---|---|---|
| `assignConnectedPlayersAndRecordStats` | `scanConnectedPlayers` | everywhere | 3 in 2 files | 0 |
| `generateTerrain` | `generateNow` | everywhere | 2 in 2 files | 0 |
| `announceEliminationIfNeeded` | `eliminateIfOut` | everywhere | 2 in 2 files | 0 |
| `oldSuffix` | `modeSuffix` | everywhere | 3 in 1 file | 0 |
| `setWallPercentagesWithoutSaving` | `setWallPercentages` | everywhere | 2 in 1 file | 0 |
| `setUnitBuildSpeedMultiplierWithoutSaving` | `setUnitBuildSpeedMultiplier` | everywhere | 2 in 1 file | 0 |
| `setWaterSettingsWithoutSaving` | `setWaterSettings` | everywhere | 2 in 1 file | 0 |
| `setOreSettingsWithoutSaving` | `setOreSettings` | everywhere | 2 in 1 file | 0 |
| `setBannedBlockNamesWithoutSaving` | `setBannedBlockNames` | everywhere | 2 in 1 file | 0 |

**One text:**

```text
text | tests/ModerationDiscordTest.java | Extinction.discord.DiscordModeration$Interaction | Extinction.discord.DiscordCommands$Interaction
```

What the list means for a reader of the code:

- **A variable that holds one of the renamed classes follows its class**
  (`teamManager` to `teams`, `hexGrid` to `hexes`, `runtime` to `seeds`,
  ...), as a field, a parameter and a local alike. `Matches.reports`
  keeps its name; so do the tests' own locals (`mm`, `view`, `discord`)
  and `Console`'s parameters `discord`, `lock` and `scan`.
- **`duel` becomes `match` where any /play match is meant,** and the five
  switches a match server sets keep one prefix: `inMatch`,
  `matchSurrenderRestoresFallenCores`, `matchEliminationHandler`,
  `matchMinimumTeams`, `setMatchFfaReducedStartDistance`.
- **`history`, `data`, `terrain`, `duels` and `duel` are replaced in the
  named files only.** Elsewhere the same word is something else:
  `Warnings.history(String)`, `Team.data()` of the game, `duel` in
  `tests/data-file/Drive.java`.
- **No new name meets an old one.** For every file that gets a new word,
  the word does not stand there as a name today (looked up for each of
  the 61). The two places where that needed a second look: the loop
  variable `match` in `SpectateMenu.openViewMenu` (another method of that
  file has a local `match`), and `active` in `Matches.activeMatches` and
  `SpectateMenu.openViewMenu`.

### The checks know names

Each check below finds something by its name. The rule for all of them:
**a check that runs two jars learns the second name beside the first; a
frozen list is changed by replacing the listed words and by nothing
else; no check is made blind to make it pass.**

| Check | What it finds by name | What 5b does to that | What follows, and when |
|---|---|---|---|
| Texts and numbers: `restructure/Inventory.java`, `inventory-before.txt` | nothing; it lists literals | no literal changes | nothing. The list stays as it is through all of step 5 |
| The nine tests: `tests/*Test.java`, `tests/test-*.ps1` | the tests name classes and methods of the plugin in their code and 29 names as text (above); the nine scripts name only the test classes | six class names, `findDuelHistory` and one text | 5b: the tool reaches the nine tests; three change (`MatchHistoryTest` 11 lines, `ModerationDiscordTest` 4, `PlayMenuTest` 2). The scripts stay |
| Server check: `restructure/smoke.ps1` | (a) its helper calls `Extinction.matches.WorkerFolder.removeLeftoverNerfPatch`, with `Extinction.WorkerFolder` as the older place; (b) `$order` finds the plugin's main object by the prefix `Extinction.`, writes every field of it that holds a part **by the field's name**, the menu numbers by path of field names, and `Extinction.shared.Dialogs.INFO_MENU`; the hosts of filters, gates and packet handlers by class name; a listener of the plugin as the word `plugin` | (a) the class becomes `MatchFolder`; (b) ten fields of the plugin get new names. No class the list names is renamed (`BanFreeze`, `Mutes`, `ChatLogCapture`, `WordFilter`, `PlayerLock`, `MatchChat`, `Warnings`, `BanMenu`, and the four `$CommandGate`) | 5a: the helper tries `Extinction.matches.MatchFolder` first, then the two older names - it must go on running jars of older commits (`-Plugin`). 5b: `smoke-before.txt`, see "The frozen server list" |
| Settings file: `tests/config-file/Probe.java`, `compare.ps1` | `Extinction.Config` and the members it reads and calls there (fields of both halves, `load`, `save`, `ore`, `OreKind`, the four `compact...Settings`, the three chat-mirror methods), `Extinction.map.Layout` and four fields, `Extinction.map.EvictSettings` on the old jar | none of them. The five checkers that lose `WithoutSaving` are private and not among them | nothing |
| Player database: `tests/data-file/Drive.java`, `compare.ps1` | compiled against each jar: `Extinction.matches.WorkerFolder` (an import, `dir(port)` twice); by text: `Extinction.matches.WorkerReports`, the question `findDuelHistory` (twice), and the names of whatever record it is answered with | all three are renamed; no component is | 5a: the three are reached under either name, see 5a. The titles it writes into `answers.txt` stay `findDuelHistory uuid-bob` on both jars |
| Maps: `restructure/maps.ps1`, `maps-before.txt` | a field `locationHexes` in any part of the plugin, and `col`, `row`, `x`, `y`, `protectedSides` of a hex | the field's class becomes `Hexes`; the field and the hex keep their names | nothing |
| Round proof: `tests/round/drive.js`, the six scenes, `compare.ps1` | 32 fields of state by name and five more beside two of them, 19 questions by the name of a public method (18 in the helper, `finishExtinction` in a scene), the part `playerLock` by the plugin's field name, a hex's fields; `compare.ps1` looks for `Extinction/round/Elimination.class` to print `has Elimination` | five of the 32 fields get new names. No question, not `playerLock`, not `Elimination` | 5a: `drive.js` looks the five up under both names, see 5a. The scenes and `compare.ps1` stay |
| `check.sh` | the line `Code revision <version>.` in any file under `src/Extinction` | the file it stands in is renamed, the line is not | nothing |
| `build.gradle`, `.github/workflows/build.yml` | no class | - | nothing |
| `CLAUDE.md` | `EvictMapPlugin` (line 9), `WorkerFolder.refreshJars()` (line 56) | both renamed | 5b: the session the owner talks to changes the two words in the same commit - it is the project's instruction file, not the Coder's. Nothing checks it |
| `docs/GAMEPLAY.md` | lines 46, 60, 84, 93, 98, 131, 165 and 190 name `TeamManager`, `Matchmaking`, `WorkerFolder`, `WorkerReports`, `HexGrid`, `DiscordModeration`, `DiscordGuildSetup` | all renamed | step 6, with the names this step ends with. Not in step 5 |

**The frozen server list.** `restructure/smoke-before.txt` has 173 lines.
5b changes 18 of them and only by replacing words, on the lines that
begin `hub: parts`, `match server: parts`, `hub: menu number` and
`match server: menu number`:

| Word | Becomes | On |
|---|---|---|
| `runtime`, `hexGrid`, `teamManager`, `duelWorkerReferee`, `duelChat`, `inviteManager`, `matchmaking`, `history`, `terrainGenerator`, `discordModCommands` | `seeds`, `hexes`, `teams`, `referee`, `matchChat`, `invites`, `playMenu`, `historyMenu`, `mapGenerator`, `discordCommands` | the two `parts` lines (28 and 66): ten words each |
| `matchmaking.` at the head of a path | `playMenu.` | twelve lines: 29 to 34 and 67 to 72 |
| `history.` at the head of a path | `historyMenu.` | four lines: 36, 37, 74, 75 |

The word `history` also stands in the command lines further down
(`player history | ...`): those lines are not touched. Afterwards line 28
reads, and line 66 the same behind `match server: `:

```text
hub: parts in the order they are built: seeds playerDb playtime storedPlayers leaderboard matchHistory adminSync roundTime hexes coreCapture teams elimination referee matchChat attrition invites roundEnd extinctionWave fullAssault trainingRestart chatLogReporter chatLogFile chatLogCapture matches metrics playMenu spectateMenu historyMenu banMenu mapGenerator restart discordStatus banLog mutes warnings playerStats vpnScan playerLock lockGate freeMenu banScreen bans evasion remoteBan discordCommands workerBans wordFilter
```

The Coder makes the 36 replacements in the file by hand or by `sed` and
does **not** write the file anew from the new jar: then the list's own
diff is the 36 words, and the new jar must give that list. The Reviewer
checks it twice over: `git diff --cached --word-diff=porcelain
restructure/smoke-before.txt` shows 36 removed and 36 added words, each
pair one of the table; and `verify.sh` compares the list with what the
jar of 5b says. The order of the 47 parts and every menu number stay as
they are - that is what the list is for.

**The round proof's files.** `tests/round/` changes once, in 5a, and in
one file. The first ten characters `git hash-object` gives:

| File | Until 5a | From 5a on |
|---|---|---|
| `tests/round/drive.js` | `602f5b5276` | since step 5a (before it: `2d5c7d3d62`) |
| `tests/round/compare.ps1` | `52c08f1632` | the same |
| `scenes/hub-round.js` | `72de078b5e` | the same |
| `scenes/hub-extinction.js` | `734590aad3` | the same |
| `scenes/match-1v1.js` | `b948bd479d` | the same |
| `scenes/match-ffa.js` | `ca5c984b56` | the same |
| `scenes/match-teams.js` | `7f3e4150fc` | the same |
| `scenes/match-sandbox.js` | `089e3227fa` | the same |

From 5a on this table holds; the values quoted in steps 4e and 4f are
those of their time. In 5b, 5c and 5d a file of `tests/round/` that
differs from this table is a defect: a scene that differs is a finding
about the jar.

### 5a - the checks learn the second names

No file under `src/`. The jar stays the jar of 4f, so everything this
sub-step touches can be proven against a jar that has not moved.

**Before the first edit** the Coder runs `restructure/verify.sh` once and
keeps the two folders its logs name under `Outputs:`
(`build/verify/round.log`, `build/verify/data-file.log`): they are the
"before" of this sub-step.

**What is built or changed:**

| File | What |
|---|---|
| `restructure/renames.txt` | the list above: 13 `file` lines, 61 `name` lines, one `text` line, in that order; a remark line (`#`) above each group |
| `restructure/Rename.java` | applies the list. `java restructure/Rename.java restructure/renames.txt <root> [--move]`. It cuts a file into code, literals (strings, characters, text blocks) and comments the way `Inventory.java` does, replaces as the three kinds of line say, and writes the file back **as bytes** - no line end is touched, a file without a hit is not written. It reaches `<root>/src` and the `.java` files directly in `<root>/tests`, nothing below `tests/`. With `--move` it also moves the 13 files (for a copy outside git; in the repository the Coder uses `git mv`). It prints for every line of the list how often it replaced, in code and in comments, and ends with an error when a line replaced nothing |
| `restructure/code.sh` | compares the compiled code of a commit with the code of now. See "The code comparison" |
| `restructure/long-comments.awk` | the measure of 5d: prints every comment with more than three lines of text. Its five lines are given under 5d |
| `tests/round/drive.js` | a field of state is looked for under two names. A table of five pairs - `duelMode`: `inMatch`, `duelSurrenderRestoresFallenCores`: `matchSurrenderRestoresFallenCores`, `duelEliminationHandler`: `matchEliminationHandler`, `duelMinimumTeams`: `matchMinimumTeams`, `inviteManager`: `invites` - and `places(name)` asks every holder for the name and, when the table has one, for the second name, and gives back every field it finds. Nothing else changes: the line of a state is still written under the first name, one place is a value, none is `not-found`, more than one is `in N places`. The comment in front of `isRoundClass` names `TeamManager, HexGrid`: it becomes `Teams, Hexes`. A comment over the table says what it is and that it goes with `restructure/` |
| `tests/data-file/Drive.java` | three places reach the plugin under either name, by reflection, the way `exists` and `build` in that file already do: (1) the import of `WorkerFolder` goes; its two calls of `dir(port)` (in `report` and `credit`) go through one small method that calls the static `dir(int)` of `Extinction.matches.MatchFolder` when that class exists, else of `Extinction.matches.WorkerFolder`; (2) `build("Extinction.matches.WorkerReports", hub)` builds `Extinction.matches.MatchReports` when that class exists; (3) the two questions `findDuelHistory` are asked as `findHistory` when a data object has a public method of that name. The two titles `findDuelHistory uuid-bob` and every other text it writes stay. The comment that names `WorkerReports` follows |
| `restructure/smoke.ps1` | in the helper `RemoveLeftover`: `Extinction.matches.MatchFolder` first, then `Extinction.matches.WorkerFolder`, then `Extinction.WorkerFolder`. Nothing else |
| `docs/CODE_RULES.md` | rule 6 as the owner sharpened it. The edit is in the working tree already; it is staged with this commit and not touched |

**The code comparison** - `restructure/code.sh`, not a part of
`verify.sh`, because what it must say differs from sub-step to sub-step:

```text
restructure/code.sh [commit]             the class files, byte for byte   (commit: HEAD when left out)
restructure/code.sh [commit] --renamed   instruction for instruction, the old side read through restructure/renames.txt
```

Both ways it takes `src/` of the commit (`git archive`) and `src/` of the
working tree into two folders under `build/code/`, **makes every line end
LF in both** - git writes CRLF into an export on this machine while half
of the working tree has LF -, and compiles each with `javac -g:none
-encoding UTF-8 --release 17 -sourcepath <an empty folder>` against the
Mindustry jar and the sqlite jar of the Gradle cache. `-g:none` leaves
line numbers, variable names and the file's name out of the classes, so
a class changes only when its code does.

- Without `--renamed`: every class file of one side against the file of
  the same name on the other. It prints `same code: 227 of 227 classes`,
  or the files that differ or are missing and for each the difference of
  `javap -c -p`; exit code 1 when anything differs.
- With `--renamed`: `javap -c -p` of every class on both sides. On the
  old side every `name` line of the list is applied as a whole word -
  not behind `// String ` (there `javap` shows a text constant, and
  texts do not change), and a line with a file list only in the classes
  of those files (the class file's name up to the first `$`). The classes
  are then put in the order of their names and the two texts compared. It
  prints `same code, read through the list: <n> lines`, or the lines that
  differ; exit code 1 when any does.

Tried with a script of the Chef's own: 76,427 lines with debug
information left in, no difference; the wrong tree described at the head
of this section, 114 lines.

**Order of work.** The run "before"; `renames.txt`; `Rename.java`;
`code.sh`; `drive.js`; `Drive.java`; `smoke.ps1`; `restructure/verify.sh`;
the comparisons below; stage `restructure/`, `tests/round/drive.js`,
`tests/data-file/Drive.java`, `docs/CODE_RULES.md`.

**What proves it.**

| Proof | Must say |
|---|---|
| `restructure/verify.sh` | `VERIFIED`, every line as in the run "before". The jar has not changed: the server check ran the new helper, the player-database check the new `Drive.java` on both of its jars, the round proof the new `drive.js` on both of its jars |
| the twelve `round.txt` of the run "before" against those of the run after the edits (`old/` and `new/`, six scenes each) | the same bytes, all twelve. Two runs of one jar give the same transcript - tried: the Chef's trial run and the last passing run in the repository agree in all twelve |
| the 32 files `steps.txt`, `answers.txt`, `log.txt`, `final.txt` of the player-database check, before against after (`old/` and `new/`, four cases each) | the same bytes, all 32. Tried: two runs of the unchanged check agree in all 32 |
| `restructure/code.sh` on the untouched tree | `same code: 227 of 227 classes` |
| the tools on a copy: `git archive HEAD src tests` into a folder under `build/`, `Rename.java ... --move` there | the counts of "The names": 735 and 16; the copy compiles (`code.sh` has the `javac` line) |
| `git status` | nothing under `src/`; `git hash-object` of the eight files of `tests/round/`: seven as in the table, one new - it goes into the hand-in |

What these cannot see, and the Reviewer reads: the five pairs in
`drive.js` against the table above, letter for letter - a pair that names
an existing but wrong field would be found on the new jar and written
under the wrong line; `Rename.java`, about a hundred lines; that
`code.sh` really passes `-g:none` and really makes the line ends alike.

The Reviewer also reads the 61 names once as names, before a line of
code carries them: would a person who knows the game find the thing
under that name. An objection goes to the Chef, who changes the list
here and in `renames.txt`; after 5b a name is a new sub-step.

**The wrong results that must be caught.** A helper that no longer looks
at a field it used to (the transcripts "before" and after differ, or a
`not-found` appears on the new names in 5b). `Drive.java` skipping a
question on both jars alike (`answers.txt` before and after differ). A
`Rename.java` that reaches into a string (5b: the texts-and-numbers list)
or rewrites line ends (5b: `git diff --stat` shows whole files). A
`code.sh` that calls two different trees the same: the Reviewer changes
one `+` into a `-` in one method of a copy - or simply an unstaged line
in the working tree, taken back afterwards - and must read `DIFFERENT`.

### 5b - the renames

**Order of work.** Nothing here is typed by hand into `src/`.

1. `git status` is clean. `java restructure/Rename.java
   restructure/renames.txt .` - the counts are those of "The names".
2. `git mv` for the 13 files.
3. `plugin.json`: `"main": "Extinction.ExtinctionPlugin"`. Nothing else
   in that file.
4. `restructure/smoke-before.txt`: the 36 words of "The frozen server
   list".
5. `build/classes` and `build/libs` are deleted - not all of `build/`,
   which holds the three old jars of the two-jar checks -, then
   `./gradlew jar` and `./check.sh`. A class file of an old name left
   lying in `build/classes` would let a test compile that still says
   `TeamManager`.
6. `restructure/code.sh HEAD --renamed`, then `restructure/verify.sh`.
7. Stage `src/`, `tests/`, `plugin.json`, `restructure/smoke-before.txt`.
   The session the owner talks to adds the two words of `CLAUDE.md`.

When the compiler or a check objects, the answer is never an edit by
hand in `src/`: either the list is wrong - then the Chef changes the
list, here and in `renames.txt`, and step 1 is done again from a clean
tree - or the finding is reported.

**What proves it.**

| Proof | Says | Cannot see |
|---|---|---|
| The compiler (`./gradlew jar`, and the nine test scripts compile the tests) | every place that names a renamed thing in code has followed | a name held as text; a word that now means another thing of the same type (a field hidden by a local of its new name) |
| `restructure/code.sh HEAD --renamed` | `same code, read through the list`: every method of every class does instruction for instruction what it did, on the same fields and methods under their new names. This is the proof for all the code no scene reaches - the round-end report's text for Discord, `restart.onRoundEnded()`, the count for the server list, `setStillCompeting`, the scan's two tests on a match server, `generate()` with players connected | what is not an instruction: a record's own `toString()` ("What depends on a name at run time": none is used), names held as text |
| Texts and numbers | `identical`: the tool did not reach into a string, and nothing was lost or doubled | names |
| The nine tests | pass: the 29 names they hold as text are still found; the one renamed class among them followed | - |
| Real server | boots as hub and as match server: the mod loader found `Extinction.ExtinctionPlugin`; the helper found `MatchFolder`; `same commands, same map, same start-up order` against the list with its 36 words replaced - the 47 parts in their order, the 19 menu numbers, filters, gates, packet handlers and listeners as before | - |
| Settings file | `identical`, eleven cases: `Config` under its old names still reads and writes alike | - |
| Player database | `identical`, four cases: `MatchFolder`, `MatchReports` and `findHistory` are found under their new names and answer as the old ones did; every component name in `answers.txt` is the old one | - |
| Maps | `identical`, 36 maps: `locationHexes` is found in `Hexes` | - |
| Rounds | six `ok` with 3620, 1756, 347, 655, 397 and 422 lines: the five fields are found under their new names, once each, and hold what the old ones held in all 101 states; `no class has more than one` | what `code.sh` is there for |

**What the Reviewer does.**

1. Makes the tree a second time: `git archive HEAD src tests` into a
   folder under `build/`, `java restructure/Rename.java
   restructure/renames.txt <folder> --move`, then `diff -r
   --strip-trailing-cr` of that folder's `src` against `src/` and of its
   nine tests against `tests/*.java`. **No difference** - the commit is
   the last commit with the list applied and nothing besides. (The line
   ends are left out of this one comparison because git's export has its
   own; that the tool kept them shows in the next point.)
2. `git diff --cached -M --stat HEAD -- src tests`: 46 files, 13 of them
   shown as renamed, 604 lines in and 604 out. A file that shows all its
   lines has had its line ends rewritten: a defect.
3. Reads `restructure/renames.txt` against "The names", line for line -
   after point 1 the list is the only thing that can be wrong.
4. Reads the 18 changed lines of `smoke-before.txt` by word, and
   `plugin.json`.
5. `restructure/code.sh HEAD --renamed` and `restructure/verify.sh`.
6. Reads the three places of "What depends on a name at run time" where
   a record is used.
7. `grep -rnwE "TeamManager|InviteManager|HexGrid|EvictMapPlugin|EvictTerrainGenerator|ResourceGenerator|EvictRuntimeState|Matchmaking|DiscordModeration|DiscordGuildSetup|WorkerFolder|WorkerReports|DuelMatch|ActiveDuel" src tests/*.java plugin.json`:
   nothing. (`History` is left out of this line: the word stands in two
   player texts. The older names in `tests/data-file/Drive.java`,
   `tests/config-file/` and `restructure/smoke.ps1` are there on purpose,
   for the old jars.)

**The wrong results that must be caught.** A string that changed
(texts and numbers). A place that did not follow (the compiler; for a
name as text the nine tests and the three two-jar checks). A word
replaced that was another thing (`code.sh --renamed` shows the lines; the
Reviewer's reading of the five entries with a file list). A field hidden
by a local of the same new name (`code.sh --renamed`: 114 lines in the
Chef's wrong tree). A field found under both names or under none (the
round proof: `in 2 places`, `not-found`). A part built in another order
(the `parts` lines). A frozen list written anew from the jar instead of
changed by word (point 4: more than 36 words differ, or the Coder's
hand-in says so). A stale class in `build/` hiding a place that did not
follow (step 5 of the order).

### 5c - dead weight in the code

Lines that do nothing, taken out by hand. File names are those after 5b.
No line of code moves, no name changes, no comment is rewritten except
the one named under point 5.

**1. Imports of the file's own folder: 25 lines go.** A class of the same
folder needs no import.

| File | The import lines that go |
|---|---|
| `commands/Admin`, `commands/Console` | `Extinction.commands.Commands` |
| `commands/Player` | `Extinction.commands.Help`, `Extinction.commands.Commands` |
| `discord/BanLog`, `discord/DiscordStatus` | `Extinction.discord.DiscordFormat`, `...DiscordJson`, `...DiscordWebhook` |
| `discord/DiscordApi` | `Extinction.discord.DiscordFormat`, `...DiscordJson` |
| `discord/DiscordCommands` | `Extinction.discord.DiscordFormat`, `...DiscordWebhook` |
| `discord/DiscordGateway` | `Extinction.discord.DiscordJson` |
| `round/CoreCapture` | `Extinction.round.Hexes`, `Extinction.round.Attrition` |
| `round/ExtinctionWave` | `Extinction.round.Hexes`, `Extinction.round.Teams` |
| `round/RoundEnd`, `round/Rules` | `Extinction.round.Teams` |
| `round/Teams` | `Extinction.round.StartLoadout`, `Extinction.round.Hexes` |
| `server/Restart` | `Extinction.server.Ticks` |
| `shared/PropertiesFile` | `Extinction.shared.PluginLog` |

An import of a type nested in a class of the same folder stays
(`Extinction.round.Hexes.HexSlot`, `Extinction.players.Leaderboard.Elo`,
...): without it the short name is not known. That holds for `Hexes`'
own file too ("Corrections of the outline").

**2. Imports nothing in the file uses: 11 lines go.** `mindustry.gen.Call`
in `bans/BanMenu`, `matches/menus/Challenges`, `MatchDrafts`, `PlayMenu`
and `SpectateMenu`, `players/HistoryMenu`, `players/PlayerStats`,
`vpn/FreeMenu`, `vpn/PlayerLock` - nine files that open their menus
through `Dialogs` since step 1b. In `round/CoreCapture`:
`Extinction.round.CoreCapture.CoreMarkerFloor`, its own nested type; and
`mindustry.world.blocks.storage.CoreBlock`, once the type the file writes
two ways is written one way - `CoreBlock.CoreBuild` becomes `CoreBuild`
in its three places (the field `prechanged` and the two listeners in
`install`); the import of `CoreBlock.CoreBuild` stays.
`tests/MutesTest.java` imports `java.util.Map` without using it: a test,
left alone.

**3. Names of the plugin written out in full: 43 places get the short
name,** and the file an import where it has none. One more of the same
kind was noted in step 4a: `mindustry.gen.Groups` in `Seeds.generateNow`.

| File | Written out | Times | Import line added |
|---|---|---|---|
| `Config` | `Extinction.round.Attrition` | 2 | yes |
| `Config` | `Extinction.Config` | 1 | no: its own name |
| `ExtinctionPlugin` | `Extinction.discord.chatlog.ChatLogReporter` | 2 | yes |
| `ExtinctionPlugin` | `Extinction.discord.chatlog.ChatLogFile` | 2 | yes |
| `ExtinctionPlugin` | `Extinction.discord.DiscordFormat` | 1 | yes |
| `ExtinctionPlugin` | `Extinction.commands.Admin` | 1 | no: `Extinction.commands.*` is imported |
| `bans/BanMenu` | `Extinction.shared.Dialogs` | 2 | no: it is imported |
| `discord/chatlog/ChatLogCapture` | `Extinction.vpn.PlayerLock` | 1 | yes |
| `matches/menus/Challenges`, `MatchDrafts`, `PlayMenu`, `SpectateMenu` | `Extinction.shared.Dialogs` | 2 each | yes, each |
| `matches/worker/Referee` | `Extinction.players.Players` | 1 | yes |
| `players/HistoryMenu` | `Extinction.shared.Dialogs` | 2 | yes |
| `players/PlayerStats` | `Extinction.shared.Dialogs` | 1 | yes |
| `players/Leaderboard` | `Extinction.players.Leaderboard` | 1 | no: its own name |
| `players/MatchHistory` | `Extinction.players.Leaderboard` | 7 | no: same folder |
| `players/MatchHistory` | `Extinction.players.MatchHistory` | 3 | no: its own name |
| `players/PlayerDb` | `Extinction.players.Leaderboard`, `Extinction.players.MatchHistory` | 1 each | no: same folder |
| `round/RoundEnd` | `Extinction.discord.DiscordFormat` | 2 | yes |
| `round/RoundEnd` | `Extinction.players.Players` | 1 | yes |
| `vpn/FreeMenu` | `Extinction.shared.Dialogs` | 2 | yes |
| `vpn/PlayerLock` | `Extinction.shared.Dialogs` | 1 | yes |
| `map/Seeds` | `mindustry.gen.Groups` | 1 | yes |

**`Extinction.commands.Player.register(...)` in the plugin stays written
out:** `Player` is the game's player there. So does the same line in
`tests/PlayMenuTest.java`. Other names of the game or of Java written
out in full (`mindustry.game.EventType.ConnectPacketEvent`,
`java.io.File`, ...) were written so before the restructure and stay.

A new import line goes behind the file's last `import Extinction.` line;
in a file that has none it becomes the first import, with an empty line
after it. **No import line is moved:** the code rules ask for no order,
so the blocks keep theirs - also the six files of 4f whose new imports
stand at the end. Where a line that goes leaves two empty lines in a
row, one of them goes too.

**4. Two methods nobody calls go; 43 stay.** They are the 45 of
"Corrections of the outline".

| Method | Goes or stays | Why |
|---|---|---|
| `Teams.assignConnectedPlayers(Predicate)`, with its comment | **goes** | one line that hands on to the method with two arguments. Since 4f the scan lives in `Teams` and calls that one itself; three methods of nearly one name in a row, and this one was the door for a caller that never came |
| `Secrets.file()`, with its comment | **goes** | public, and it hands out `EnvFile`, a type that nothing outside `shared/` can name since the join of step 3 |
| `Hexes.belongsToCollapsedHex`, `Hexes.gridDistanceFromCenter` | stay | taking them out takes a constant and two methods of `HexGeometry` with them (`EXTINCTION_HEX_RADIUS_SQUARED`, `closestHexSlotIncludingExtinct`, `gridDistanceFromCenter`) and three numbers out of the texts-and-numbers list. A clean-up of round code of its own, with the round proof, if the owner wants it |
| `MatchHistory.recordRankedResult` with four arguments | stays | `tests/data-file/Drive.java` calls it by name |
| the command toolbox: `Command.builder`, `Builder.aliases`, `Builder.both`, `Builder.perm`, `CommandContext.fail` (two), `get`, `getBool`, `getFloat`, `getLong`, `has`, `isConsole`, `player`, `success`, `Commands.all`, `Perm.description`, `Perm.require`, `ArgType.id` | stay | never called, before the restructure or after; parts of a toolbox, not leftovers. Thinning a toolbox is not names and comments |
| the text toolbox: `Text.cyan`, `gray`, `orange`, `num(float, int)`, `of(String)`, `sendToTeam`, `Text.Colors.hex`, `Text.Msg.usage`, `playerNotFound`, `leaderOnly`, `needPersonalTeam` | stay | the same |
| `Ticks.minutes`, `Ticks.toSeconds`, `Dialogs.textInput` with seven arguments, `PropertiesFile.getLong`, `EnvFile.has`, `EnvFile.keys`, `DiscordJson.Arr.isEmpty`, `Players.isOnline`, `WorkerExit.hubIp()`, `WorkerExit.hubPort()`, `ChatLogReporter.isConfigured` | stay | the same: small questions of their classes that nobody asks yet |

Doubles are not dead and stay: `Invites`' private `onlinePlayer` beside
`Teams.onlinePlayer`; `MatchHistory`'s `deliver`, `addColumnIfMissing`
and `DEFAULT_ELO` beside `PlayerDb`'s; the twins of step 4d. Making two
one changes who calls whom: not this step. Access is not narrowed either
(`Teams.assignConnectedPlayers` with two arguments is public and called
only from inside; `Commands.command()` and `all()`).

**How the Reviewer knows nothing called the two that go.** The compiler:
a caller in `src/` or in one of the nine tests would not compile. By
name as text: `grep -rnE "assignConnectedPlayers|Secrets\.file|\bfile\(\)"
tests restructure` finds nothing today, and must find nothing. The Rhino
scripts of the three checks ask 19 questions and call `lock`; neither
method is among them. And the Chef's measurement: in the jar of today no
class refers to either.

**5. One comment, because its neighbour goes.** The comment over
`assignConnectedPlayers` with two arguments begins "As above, plus a
second predicate". It becomes: every connected player who has no team in
this round gets one; a player the first test accepts is parked on
derelict as a spectator, one the second accepts on Fallen - locked, or
still waiting for a verdict -, everyone else is taken in like a fresh
join.

**6. Two leftovers of layout.** `matches/MatchSlot`: two empty lines in a
row behind the `package` line, one goes. `Teams`, in the scan's loop:
the three calls `assignSpectator(player);`, `assignLocked(player);` and
`handlePlayerJoin(player);` stand at the depth of their `if`; each gets
the four spaces it lacks.

**Order of work.** Points 1 to 6; `./gradlew jar`, `./check.sh`;
`restructure/code.sh HEAD`; `restructure/verify.sh`; stage `src/`.

**What proves it.**

| Proof | Must say |
|---|---|
| The compiler | builds: no import that went was needed, every short name is known |
| `restructure/code.sh HEAD` | `DIFFERENT: 2 of 227` - `Extinction/round/Teams.class` and `Extinction/shared/Secrets.class`, and for each a `javap` difference that is one method gone and not one other line. The other 225 the same bytes. Tried by the Chef with points 1 to 4 done by script: exactly this |
| Texts and numbers | `identical` (tried). Neither method holds a text or a number |
| `restructure/verify.sh` | `VERIFIED`, nothing written anew |
| `git diff --cached --stat HEAD` | files of `src/` only - no test, no check; and `git diff --cached HEAD -- src \| grep -c "^[-+]import"`: 36 lines out, 17 in |

What they cannot see and the Reviewer reads: nothing of the code - a
class file that is the same bytes does the same. He reads the two
removed methods, the comment of point 5, and that no import line moved.

**The wrong results that must be caught.** An import taken out that was
needed (the compiler). A short name that now means another class - the
game's `Player` for the plugin's (`code.sh`: the class differs). A third
method gone, or a line of a kept method with it (`code.sh`: the `javap`
difference shows more than one method). A text touched (texts and
numbers).

### 5d - comments

Comment lines only, in `src/`. No test, no check, no doc. **The measure
is rule 6 of `docs/CODE_RULES.md`** as it stands since 5a; this section
does not say it again. It says what the Coder does with it.

**How long a comment is, counted the same way by everyone.** The file
`restructure/long-comments.awk` (built in 5a with the other tools; it is
these lines):

```text
function e() { if (t > 3) print FILENAME ":" s " (" t ")"; r = 0; t = 0 }
FNR == 1 { e() }
/^[ \t]*(\/\/|\/\*|\*)/ { if (!r) s = FNR; r++; if ($0 ~ /^[ \t]*(\/\/+|\/\*+|\*+\/?)[ \t]*[^ \t*\/]/) t++; next }
{ e() }
END { e() }
```

`find src -name '*.java' | sort | xargs awk -f restructure/long-comments.awk`
prints every comment that has more than three lines of text - comment
lines that stand one under the other are one comment, a line that holds
only `/**`, `*` or `*/` is not text. On commit 9a60ed2 it prints **111**
(727 lines of text; 43 of them have six lines or more, 17 have ten or
more; most in `round/Teams` 10, `round/CoreCapture` 9, `round/Hexes`,
`round/Elimination` and `commands/Commands` 7 each). All comments
together: 1,492 with 3,010 lines.

**The work, in this order.**

**1. Every file starts with one sentence.** 77 files have one. These 24
begin with `package`; each gets its line in front of it, as `//`, the
way the 77 have it. Where the comment over the class said the same in
its first sentence, that sentence goes from there; what is left of that
comment falls under point 3.

| File | First line |
|---|---|
| `ExtinctionPlugin` | The plugin: builds every part in order, switches each on, and wires the events that belong to no single part. |
| `commands/Commands` | How a command is declared, checked and run: the builder, the argument types, the permissions, and the bridge onto the game's command handler. |
| `discord/DiscordFormat` | Player names and other server text made safe for a Discord message. |
| `discord/DiscordJson` | A small JSON writer for Discord payloads. |
| `discord/DiscordWebhook` | Sending and editing one Discord webhook message, one request at a time. |
| `discord/chatlog/ChatLogFile` | A match server's chat.log: written there line by line, read on the hub from where the last read stopped. |
| `discord/chatlog/ChatLogMessage` | How the chat mirror looks in Discord: plain lines, and the embeds for a match's start and end and a round's end. |
| `discord/chatlog/ChatLogReporter` | The Discord chat mirror on the hub: queues every line and posts it, one channel for the hub and one per match-server port. |
| `discord/chatlog/DiscordBotChannel` | Posts into one Discord channel as the bot. |
| `discord/chatlog/ChatLogSetup` | Has the bot create the chat mirror's channels: one category, a channel for the hub and one per port. |
| `map/Seeds` | The next seed, the last seed and the generation switch, and what console 'oregen' does with them. |
| `map/MapGenerator` | One generation of the hex map, pass by pass, and its sync to connected clients. |
| `map/Resources` | The resource passes in their order, the noise they share, and the count of what was placed. |
| `players/Players` | An online player: found by name or UUID, and how a name is shown. |
| `round/CoreCapture` | Taking a core: the five seconds the hex stands empty, the wipe, and the new core. |
| `round/Hexes` | The hexes of a round and who owns them; the grid's measures and its distance math. |
| `round/Invites` | /invite: Fallen players ask to join a team, and the team's leader lets them in. |
| `round/StartLoadout` | The start package a new team gets around its first core. |
| `round/Teams` | Who is on which team: a new player's team and start hex, reconnects, the leader, and the scan that places connected players. |
| `shared/MessageIdFilter` | Cuts the message ids some modified clients append to chat out of the console log, and only there. |
| `shared/PluginLog` | Log lines with the plugin's [EvictMapGenerator] prefix. |
| `shared/PropertiesFile` | Reading and writing .properties files: folders made, errors logged, typed getters with a default. |
| `shared/Secrets` | The secrets file config/evict.env: read, never written, and the names of its keys. |
| `shared/Text` | Coloured chat text built from fragments, and the standard messages. |

Four first lines that exist are no longer true and are put right:

| File | Today | Becomes |
|---|---|---|
| `commands/Console` | "one entry each, nothing else" | one entry each; the methods under `register` serve single entries |
| `server/Restart` | points at `docs/RESTART_LOOP.md`, which does not exist | points at `docs/GAMEPLAY.md`, "Console commands" |
| `matches/worker/Referee` | names roster, joins and leaves, victory, surrender, result | also the mode's rules for the round, and no contest |
| `matches/MatchFolder` | describes the hub's side only | also says that `AdminSync`, in the same file, is read on the match server |

**2. What is no longer true is put right.** Line numbers are those of
commit 9a60ed2; 5b moves no line, 5c takes a few out above some of
them, so the quoted words are the handle. Where a comment both is untrue
and is too long, it is written once, to rule 6.

| Where | What it says | What is true |
|---|---|---|
| `round/Teams` 31-56, the comment over the class | "Phase 1 of the Evict round system", then capture, elimination, victory and the round reset as its own | goes whole. The first line says what the file holds |
| `round/CoreCapture` 27-51, its last five lines | "only asks TeamManager for shared round/team state (slots, victory, elimination)"; "TeamManager calls back for" three methods | the hexes are `Hexes`', victory is `RoundEnd`'s, elimination `Elimination`'s. `Elimination` calls `placeCore` (a surrender gives Fallen its cores back) and `explodeCore` (a team that is out), `Teams` calls `clearBuildingsInHex` (a new start hex is wiped first) |
| `round/Hexes` 20-24, over the class | "Shared hex-grid geometry" and nothing else | the file holds the round's hexes and their owners too; the sentence about the measures goes to the constants it is about |
| `round/Hexes` 345-355 (`HexSlot`), 379-385 (`HexGeometry`) | "Owned jointly by ... so it lives as its own top-level type instead of nested in TeamManager"; "keeps this math out of TeamManager" | both clauses go: they tell where the code once was |
| `round/ExtinctionWave` 209 | "TeamManager skips extinct slots when counting" | `Hexes` leaves extinct hexes out of its counts, `RoundEnd` out of the victory check |
| `map/Layout` 132-137 | `TeamManager.locationHexes` (after 5b: `Teams.locationHexes`) | `Hexes.locationHexes` |
| `map/Layout` 421 | "the normal 25/25/25/25 probabilities" | the chances are settings (`wall.*`); 25 each is their default |
| `map/MapGenerator` 24-28, over the class | "owns geometry, wall templates, resources and neutral core placement" | it owns none of them since 4d; goes, the first line stands |
| `map/MapGenerator` 33, 116 | the flag `refreshingWorldIndexes` and `refreshWorldIndexes()` have no comment | one line each: the method fires a `WorldLoadEvent` so the game rebuilds its own indexes over the new terrain; the flag is up meanwhile, so the plugin's listener for that event does not generate again |
| `map/Resources` 17-28, over the class | "Evict-style resource generator", then what the ore and water passes do | those passes are `Ores` and `Liquids` since 4d; goes, the first line stands |
| `map/Resources` 31-37, 95-97 | "Independent seed stream" above `DIRECTIONS_8`; "fallback patch growth" above helpers that water and tar use too | each banner names what stands under it, or goes |
| `map/Liquids` 70-72; `map/Ores` 104-120 | the banner "Global noise generation" above the bounded water patches; `generateOreNoise`, the main pass, without a banner under "Tiny fairness corrections" | the same: a banner that names the wrong thing is put right, the main pass gets its own |
| `map/Walls`, at the sort of the edges | a tie-break between two edges that claim one tile | one line: no tile is ever claimed by two edges (an edge reaches 2.81 tiles from its wall line and 39 from a centre; two wall lines meet 42.7 from each centre), so the comparator decides nothing. The code stays |
| `commands/Commands` 21-30 | "so the ~319-line hand-rolled `ConsoleCommands.register()` becomes a list of declarations" | the class is gone since 4a; the clause goes |
| `discord/DiscordFormat` 18 | `Extinction.DiscordStatus` | `DiscordStatus` |
| `server/Metrics` 14 | "Worker chat, playtime and ban requests share this background status poll" over `ADVERTISED_COUNT_REFRESH_MILLIS` | how often the count for the server list is worked out anew |
| `ExtinctionPlugin` 66 | "Plugin lifecycle and direct event wiring" | becomes the first line of point 1 |
| `ExtinctionPlugin` 316 | "the chat.log files the duel manager tails" | `MatchReports` reads them |
| `ExtinctionPlugin` 618-625, over `generate` | "(duel restart, oregen gen)" as the callers that regenerate in place | the Coder reads who calls `generate(seed, true)` today and names that; `TrainingRestart` reloads the world |
| `ExtinctionPlugin` 688 | "anyone who is not one of the two duelists is a viewer" | anyone who is not in the match's roster |
| `ExtinctionPlugin`, the comments in the field block | several describe code that 4f took out of the file | each is read against what the field's class does now; one line each |
| `round/RoundEnd` 473, `handleRoundVictory` | no comment; it stands beside `handleVictory` in the plugin and in `Referee` | one line: the hub's end of a round - what it does, in the order it does it -, and that on a match server the plugin hands the victory to the `Referee` instead |
| `round/Teams` 81-83, 177-223 | the scan's three constants and its three methods have no comment | one line for the constants (first after one tick, then every 15 ticks, 120 times: 30 seconds), one for each method |
| `round/RoundTime`, `beginRound` | no comment, beside `startRound`, which has one | one line: what it resets, and that it runs with the other parts' `beginRound`, after `startRound` |
| `Config`, over the strict half | says how the two halves differ, not why they are two | one line: one write for all keys would change the file on disk after a bad value; details in `docs/GAMEPLAY.md`, "Properties-only settings" |
| `Config`, over `OreKind` | nothing about the keys | the shape of the key - `ore.<kind>.` and then `scale`, `threshold`, `octaves` or `falloff` -, so a search for `ore.copper.scale` leads here |

Two words run through many comments:

- **"duel".** 63 comment lines say it. Where the match-server role or
  any /play match is meant, the comment says so: "duel worker" becomes
  "match server", "in a duel" and "in duel mode" become "on a match
  server" or "in a match", "duelists" becomes "the players of the match"
  or "participants". It stays where a 1v1 or Ranked is really meant
  (`MatchMode` 12 and 96, `MatchChat` 1 and 33, `MatchHandshake` 130) and
  in every name of a file or switch (`duel.properties`,
  `duel-workers/duel-<port>`, `-Devict.duelWorker=true`).
- **"Evict".** Ten comment lines use it for the game or its round
  ("an Evict round", "Evict-style", "the real Evict core range"). The
  game is Extinction: the word goes or becomes "Extinction". It stays in
  the log prefix and in file names. "worker" for a match server stays
  everywhere: it is the code's word.

Besides the tables, every comment of every file is read once against
the code under it. What the Coder finds beyond the tables he puts right
by the same rule and names in the hand-in.

**3. Every comment of more than three lines is cut to rule 6.** The 111
the measure prints, and those of the tables above. How the Coder decides
what survives - for each such comment, sentence by sentence:

| The sentence is | It |
|---|---|
| what the thing is | stays, as one sentence. If the name already says it, it goes |
| **a guard**: a reason without which someone would undo the code - why not the obvious way, what breaks otherwise, which order, which thread, what must run while the game is paused, what a format has to stay compatible with | **stays, always, as one sentence each.** A guard is never cut to reach three lines |
| the story of the bug or of an earlier shape ("no longer", "used to", "the former", "replaces hundreds of", version numbers, dates) | goes. Its place is the commit message, and that commit is in the history |
| how the game works inside, further than the guard needs | goes |
| what the code under it says again: what each parameter is, what is returned, an example call | goes |
| a rule of the game at the length of a paragraph | goes to one line with a pointer when `docs/GAMEPLAY.md` has it; when it has not, the comment is cut all the same and the Coder names it in the hand-in, with the file and the lines of the commit before 5d - step 6 writes it |

Then the comment is written as `//` lines, the way the newer files have
it. A comment of at most three lines that is true stays as it is, in
whatever form: nothing is rewritten for taste. Where the guards of one
comment do not fit into three lines, it takes the lines they need, one
reason a line, and the Coder names it in the hand-in with the count -
the rules are recommendations and a reviewer judges; a lost guard is a
defect.

The measure, by the owner's own example - twelve lines in
`server/Metrics` over `refreshAdvertisedPlayerCount` become two: the
player count the server list shows, hub plus every match server; and
that it runs from the update trigger because a `Time.run` chain dies on
every map reload. The story of the frozen count, `Logic.reset()` and the
"totalPlayers" setting are gone; the one reason that keeps someone from
turning it back into a `Time.run` chain is there.

**The 24 longest - eight lines of text or more - and what must survive
in each,** so that the guards of the comments most at risk are named by
the Chef, not found by chance. 17 of them have ten lines or more.
"Nothing" means: no guard, the first line of the file says what it is.

| Comment (lines of 9a60ed2) | The guards that stay |
|---|---|
| `shared/MessageIdFilter` 5, over the class | the message itself is never changed: the clients use the id among themselves. It wraps the log formatter, not the log handler, because only there the id still stands at the end of the argument. Every logged text argument is checked, names too; the test is two characters inside one range |
| `discord/chatlog/ChatLogReporter` 19, over the class | a bot and not a webhook, for the rate the hub channel needs. One message a second per channel: the bot's own limit, so no 429. Nothing is dropped to keep up - lines waiting are merged into one message; only a full queue loses lines, counted and marked. The embeds ride the same queue, so they stay in order, and are never merged. Lines may be queued from any thread; sending is on the main thread |
| `round/CoreCapture` 383, over `explodeCore` | a real `kill()`, not `removeNet`: only then each client keeps the blueprint to rebuild from. `fade` spreads the removals over ticks - a team's whole base in one tick desynced clients; without it all in this tick (the second wipe). `onlyTeam` keeps a surrender from wiping a neighbour's buildings; `null` clears every team's on purpose. Cores are never removed here, so the fade needs no event switch |
| `round/CoreCapture` 27, over the class | the four steps and their times stay as the file's map (`handleCoreChange` now, `startCapture` now, `captureClearHex` one tick later, `replaceCapturedCore` five seconds later with retries). Nothing waits by blocking: each step schedules the next. `captureStepValid()` is the one test whether this is still the live capture. Who calls in from outside: the table of point 2 |
| `round/Teams` 31, `map/Resources` 17, over the class | nothing (point 2) |
| `shared/Secrets` 89, over `EnvFile` | secrets do not go through a command (it lands in the log) or the settings file (the plugin rewrites it and copies it to match servers): this file is only read. It is created once from the template and never touched again, with the rights of every other config file on purpose - an admin edits it over FTP or a panel |
| `discord/chatlog/ChatLogSetup` 18, over the class | a channel or category of the same name is adopted, not made twice: running it again adds only what is missing. Every channel denies viewing to everyone - they carry all chat - and allows the bot, which the deny would lock out. It blocks: the caller runs it off the main thread; requests are paced and a 429 is waited out |
| `discord/chatlog/DiscordBotChannel` 13, over the class | one request in flight; a 429 is honoured; a hard rejection marks the channel broken instead of retrying for ever; a new token mends it without a restart. Why a bot: one pointer to `ChatLogReporter`, not said twice |
| `commands/Commands` 257, over `Command` | nothing; the example call goes |
| `discord/DiscordWebhook` 16, over the class | the first send creates the message and asks Discord for its id, every later one edits it - an edit notifies nobody. Java's own `HttpClient`, because Arc's `Http` cannot send a PATCH |
| `discord/chatlog/ChatLogFile` 65, over the reader | read from two places, the status poll and the main thread at a match's end; one lock over reading and handing on, so no range is read twice or out of order. The place is reset when a port's server is spawned |
| `shared/Text` 9, over the class | nothing; every colour method closes its own tag, `add` appends raw markup |
| `discord/DiscordFormat` 7, over the class | everything a player typed goes through `playerName`. Mentions are not filtered here: the payload's `allowed_mentions` switches them off, which no clever name gets past |
| `map/MapGenerator` 35, over `generate` | `syncToClients` is false inside a world load: the world the server sends already carries the terrain, and the per-tile flood on top of it dropped players with "(error)" at a match's end. True only when the map is regenerated in place |
| `discord/chatlog/ChatLogFile` 14, over the writer | one line per event, time, a tab, the text: the hub cuts everything up to the first tab, so the shape must stay. The match server only appends and never talks to Discord; the hub deletes an old file when it spawns the server |
| `discord/chatlog/ChatLogReporter` 610, over the setup | the calls to Discord block, so they run on a thread of their own; the ids are stored on the main thread. What was created before a failure is stored too |
| `map/Walls` 29 | nothing: the points are data. "Updated points" and "the former polygon points" are the story of an earlier shape and go; what the points are - offsets from the hex centre - stays |
| `round/Hexes` 345, over `HexSlot` | nothing (point 2) |
| `round/Invites` 17, over the class | the five rules are rules of the game: a pointer to `docs/GAMEPLAY.md` when it has them, else the hand-in |
| `server/Metrics` 43 | the example above |
| `round/RoundEnd` 243, over `eligibleEarlyEndTeam` | it is a property of the map, not of who asks - that is why a Fallen player may call `/over`. Two teams cannot both qualify; if they ever did, it answers none rather than pick a winner |
| `round/Teams` 608, in the start of a new team | a reconnect never comes here, so the package is not given twice. The hex is wiped first, as a capture wipes it; the event switch keeps the removal of Fallen's core from being taken for a capture |
| `round/Teams` 780, over the colour pick | when no colour is far enough from those in play, the one farthest is taken rather than none; `null` only when no team number is left |

The same guards turn up in more than one place - the sync flag stands in
`MapGenerator`, in the plugin's `generate` and in its `WorldLoadEvent`
listener; "the hub is the single writer" in `PlayerDb` and in the
plugin. Each place keeps its one line.

**Order of work.** Folder by folder, the folders in the order of the
tree, so that the hand-in and the Reviewer's reading follow the same
path. After each folder: `./gradlew jar` and `restructure/code.sh HEAD`.
At the end `./check.sh`, `restructure/verify.sh --quick`, the measure;
stage `src/`.

**The hand-in.** (1) What the measure still prints, each with the number
of guards that keep it over three lines. (2) Every rule of the game that
was cut from a comment and is not in `docs/GAMEPLAY.md`: file, lines of
the commit before 5d, one line. (3) What was put right beyond the
tables of point 2. The Chef moves (2) into "Collected for step 6" at the
sign-off.

**What proves it.**

| Proof | Must say |
|---|---|
| `restructure/code.sh HEAD` | `same code: 227 of 227 classes`. A comment does not reach a class; compiled without line numbers the classes are the same bytes. Tried in a copy with the twelve lines of `Metrics` cut to two: all 227 the same bytes. Compiled with line numbers left in, `Metrics.class` differs although no code changed - which is why `code.sh` leaves them out |
| Texts and numbers (`verify.sh --quick`) | `identical`. A text that was touched beside a comment - a string on the next line - shows here and in the class |
| `git diff --cached --stat HEAD` | files of `src/` only |
| the lines the diff changed, the command below this table | nothing: every changed line is a comment line or an empty one. (A comment that shares its line with code would show here; `code.sh` is the proof either way) |
| the measure | only the comments of the hand-in |

```text
git diff --cached HEAD -- src | grep "^[-+]" | grep -vE "^(\+\+\+|---)" | grep -vE "^[-+][ 	]*(//|/\*|\*|$)"
```

The Coder runs `verify.sh --quick`; the Reviewer runs
`restructure/verify.sh` in full once - not because 5d could change what
a server does, but because it is the last sub-step and the state step 6
starts from.

**What the Reviewer reads.** Only comments, and for one thing above all:
for each of the 111, the old text beside the new - is there a reason in
the old that the new has lost? The 24 against the table. Then the 24
first lines against point 1, the tables of point 2, the hand-in. He does
not judge wording that is true and short.

**The wrong results that must be caught.** A guard that went with the
story around it (the Reviewer's reading; nothing else sees it - this is
the one risk of 5d). A comment that is short and now untrue. A line of
code touched (`code.sh`). A text touched (texts and numbers). A rule of
the game cut and not handed in (the Reviewer's reading of the comments
that pointed at nothing in `docs/GAMEPLAY.md`).

### What no check sees, in all of step 5

- **Whether a name is good.** The Reviewer judges the list of 5b once,
  in 5a, before a line of code carries it: can a person who knows the
  game find the thing by that name.
- **Whether a comment still tells what it must.** 5d, by reading.
- **Code no scene reaches** (named by the Reviewer of 4f: the round-end
  report's text for Discord, `restart.onRoundEnded()`, the count for the
  server list on a live server, `setStillCompeting`, the order of the
  scan's two tests on a match server, `generate()` with players
  connected). For 5b the code comparison covers all of it, reached or
  not; for 5c and 5d the class files do.
- **A `js` line an admin typed by hand.** "For the owner".

### Left as it is, on purpose

Seen while planning; none of it is names or comments, each is a change
of its own if the owner wants it.

- The 43 methods nobody calls that stay (5c, point 4), `Hexes`' two
  among them.
- The doubles and the public methods that could be private (5c, point 4).
- `RoundEnd.matchServer` beside `Elimination.inMatch`: two switches for
  one fact, one read from the launch switch, one set by the plugin.
- `Referee.install` sets three references and registers nothing with the
  game, unlike every other `install()`. A spectator reads two greetings
  that are nearly one.
- `commands/Console`: `Log` beside `PluginLog`; the `chatlog` entry and
  its two pieces of work.
- `tests/PlayMenuTest.java` creates two players nobody clicks and fills
  a list nothing reads; `tests/MutesTest.java` imports `java.util.Map`
  for nothing. Tests are checks: step 5 changes them only where a name
  forces it.
- In `Config`: the moved fields that do not mirror their keys;
  `setOreSettings` still refuses a missing ore kind nobody can pass.
- In the generators: `Layout.startHexSlots` and `filledHexSlots` handed
  the layout's own fields; `first` and `last` in the thin-wall template;
  an ore's richness multiplied by 0; the sort in `Walls` that decides
  nothing (5d says so in a line).
- The size hints of `check.sh` for the files under 100 lines.
- `restructure/` and the three two-jar checks under `tests/` keep their
  older names (`WorkerFolder`, `EvictSettings`, `PlayerDataManager`) for
  the old jars. They go when `restructure/` goes.

## Step 6 - Docs

The owner does not read Java. He reads these files and the file tree and
judges the project by them: they are to be short and true. Nothing under
`src/` changes in this step, no test and no check; the jar stays the jar
of 5d. The owner's decisions at the end of this plan bind this step.

Two commits, so that nothing waits while the owner reads:

| # | What | Touches | Who says yes | What proves it |
|---|---|---|---|---|
| 6a | The spec says what the tree holds | `docs/GAMEPLAY.md`, `docs/CHATLOG_SETUP.md` (one line), `build.gradle` (one comment) | Reviewer, Chef | every line but the listed ones is the same bytes; every code span, number and bold label of the old spec is in the new one, but for a list; every name the spec quotes is in the tree; every comment in `src/` that points into a doc finds what it promises |
| 6b | What the owner reads first | `README.md`, `CLAUDE.md`, `CONTRIBUTING.md` (new), `docs/CODE_RULES.md` | Reviewer, Chef, **the owner** | the files are the texts of this plan; every fact in them against the place that confirms it; every sentence of the old `CLAUDE.md` accounted for |

- **6a starts when 5d is committed** - not before: the Coder of 5d and
  the Coder of 6a would share one working tree, and 6a needs 5d's
  hand-in.
- **6b waits for the owner and blocks nothing.** Its texts stand below,
  so the session can show them to him as soon as this plan is signed. If
  he has not answered when 6a is committed, step 7a goes first: a jar
  holds no doc. 6b must be committed before 7c.
- This step names `docs/CODE_RULES.md` and `CLAUDE.md`: the Coder
  places the texts written here and changes nothing else in them.
- The whole texts of three files stand in this section, and the text of
  the pull request in step 7, each inside a fenced block. They have
  headings of their own: a search for `^## ` in this plan finds those
  too. The sections of the plan are "Step 6 - Docs", "Step 7 - The end"
  and "Target tree".

### What stays, in all of step 6

- `src/`, `tests/`, `restructure/` (but this plan), `plugin.json`,
  `check.sh`, `.github/workflows/build.yml`, `.claude/`, `LICENSE`,
  `.gitattributes`.
- **`docs/GAMEPLAY.md` stays the spec.** No rule of the game is dropped
  and none is reworded into something else. It does not get shorter:
  since 5d it is also the place the comments in the code point at for
  the reason behind a piece of code.
- **Its 21 section names stay, letter for letter.** Comments in `src/`
  point at them by name ("see docs/GAMEPLAY.md, Bans", `"Console
  commands"`, `"Properties-only settings"`, `"/over"`).

Looked at and left, because no name in it is wrong:

- `check.sh`: it names no file of the plugin; its three numbers are the
  three of the code rules.
- `.github/workflows/build.yml`: no comment, no class; `EvictMapGenerator`
  is the jar's name. Its own Gradle 8.7 and the missing `pull_request:`
  are points 2 and 6 of the cleanup list.
- `.claude/agents/*.md`: they name `restructure/PLAN.md` and
  `restructure/verify.sh`, which exist until step 7c. They change there.
- `plugin.json`: its `description` says "Evict-style". The server's mod
  list prints it; not a doc.
- `LICENSE`: the owner's text. Two things in it are his to look at, see
  "For the owner, before 6b".

### 6a - `docs/GAMEPLAY.md`

Four kinds of change and nothing else. Line numbers are those of the
file at the commit of 5d (the file has not changed since step 1b); the
quoted words are the handle.

**1. Names and paths the restructure made wrong.** Replace the words,
leave the sentence.

| Line | Old | New |
|---|---|---|
| 46 | `TeamManager.eligibleEarlyEndTeam()` | `RoundEnd.eligibleEarlyEndTeam()` |
| 60 | `Matchmaking` | `PlayMenu` |
| 84 | `WorkerFolder` | `MatchFolder` |
| 84 | `WorkerReports` | `MatchReports` |
| 93 | (`TeamManager` skips extinct slots) | (`Hexes` leaves extinct hexes out of its counts, and the victory check in `RoundEnd` passes over them) |
| 93 | `TeamManager.finishExtinction` | `RoundEnd.finishExtinction` |
| 98 | `HexGrid.HEX_RADIUS` | `Hexes.HEX_RADIUS` |
| 131 | `DiscordModeration` | `DiscordCommands` |
| 143 | `src/Extinction/BannedWords.java` | `src/Extinction/moderation/BannedWords.java` |
| 165 | `TeamManager.assignLocked` | `Teams.assignLocked` |
| 165 | `TeamManager.releaseLocked` | `Teams.releaseLocked` |
| 173 | `core/util/MessageIdFilter` | `shared/MessageIdFilter` |
| 180 | (`core/io/EnvFile` + `core/io/Secrets`) | (`shared/Secrets`, with `EnvFile` inside it) |
| 190 | `DiscordGuildSetup` | `ChatLogSetup` |
| 197 | `core/util/MessageIdFilter.strip` | `MessageIdFilter.strip` |
| 216 | `docs/CODE_RULES.md`, rule 2 | `docs/CODE_RULES.md`, rule 3 |

Checked for this plan and true as they stand, so not touched:
`MatchBans` (line 71; a class inside `Referee`'s file), `AdminSync`
(inside `MatchFolder`'s file), `ChatLogTail` (inside `ChatLogFile`'s
file), `assignConnectedPlayers(spectator, locked)` (line 165; the method
with two arguments stays in `Teams`), `Help.DISPLAY_ORDER`,
`Help.UNLISTED_ARGS`, `StartGate.restart`, `Matches.matchStatuses()`,
`RoundEnd.pinNextMap`, `checkVictory` and
`eliminateCorelessTeamsThroughExtinction()` (line 93, written without
their class: `RoundEnd` and `Elimination`), and the category name *Evict
Logs* (line 190: it is the text the code sends to Discord).

**2. Sentences that tell where code once was.** They are not rules of
the game.

| Line | Today | Becomes |
|---|---|---|
| 3 | "Moved here from `CLAUDE.md` unchanged." | goes. At the end of that line comes: "The section names are fixed: comments in the code point at them by name." |
| 28 | "`MatchHistory` owns the history schema, reader and one-time stats recount (move-only, 1.15.25); it uses the same player-data queue and connections." | "`PlayerDb` owns the file and its one writer thread; `StoredPlayers`, `Playtime`, `Leaderboard` (with `Elo`) and `MatchHistory` queue their work there." The recount itself is described further down, under "One-time stats repair", and stays there |
| 69 | "the same generated Evict map" | "the same generated hex map" - the game is Extinction |
| 90 | "(`ExtinctionManager`, deleted in 1.9.4) " | goes; "It replaced the ring collapse and inherited ..." stays |
| 111 | "; moved into the new shape 1.15.18" | goes |
| 131 | "; moved into the new shape 1.15.19" | goes |
| 153 | "; moved into the new shape 1.15.21" | goes |
| 162 | "; moved into the new shape 1.15.15" | goes |
| 188 | "`ChatLogCapture` lives at the source root; its chat/join/leave events are wired directly in the plugin (move-only, 1.15.23)." | "`ChatLogCapture` and the other classes of the mirror are in `discord/chatlog`; its chat, join and leave events are wired in the plugin file." |

Everything else that carries a version number or a name ("1.15.20,
Vinny's request", "since 1.15.16", "the 1.9.2/1.9.3 test switch
`/extinction` is gone") is the history of a rule of the game, not of the
code, and stays.

**3. What the spec says and the code does not do, and what the code's
comments promise and the spec does not have.** Each text below is
written from the code; the Reviewer reads the named place.

*Line 222, the build speed.* The spec says the setting applies. Nothing
applies it. The bullet becomes:

```text
- Build speed: `rules.unitBuildSpeedMultiplier` — read, checked (0 to 100), written back, printed by `oregen` and copied into every worker; default `1.4`. **Nothing applies it:** every round sets unit-factory build speed to a fixed `1.0` and building speed to a fixed `1.4` (`Rules`). The key stays so that the file stays as it is.
```

Confirmed in `round/Rules` (`buildSpeedMultiplier = 1.4f`,
`unitBuildSpeedMultiplier = 1.0f`) and in `Config` (the value is only
read, checked, printed and written).

*A new bullet behind line 224,* in the same list:

```text
- Banned blocks: `rules.bannedBlocks` — a comma-separated list of block names. At every spawn the hub writes the blocks banned in its running round into the worker's copy of the file. Nothing reads the key to ban a block: the banned blocks are fixed in `Rules` (see Matches, Sandbox).
```

*Line 216,* one sentence in front of "Set once, ...": "Every key of the
file is a field of `Config`."

*Two new paragraphs at the end of "Properties-only settings",* behind
the list. The comment over the second half of `Config` points here:

```text
**A bad value.** The file is read in two halves, and they treat a bad value differently. The first half — `moderation.*`, `discord.webhook.url`, `discord.message.id`, `discord.banlog.webhook.url`, `discord.commands.*`, `duel.*`, `attrition.*` and `extinction.terrainChangesPerTick` — reads each key on its own: a value that cannot be read or is out of range leaves that key at its default and the default is written over it in the file; a number out of range also logs an error. `1,5` counts as `1.5` there. The second half — walls, build speed, water, the six ores, the chat mirror's channels and the banned blocks, in this order — reads in one go: the first bad value ends it with `Could not load persistent settings. Keeping defaults.` What was read before it holds, everything behind it keeps its default, and nothing is written back. The chat mirror's channels come nearly last, so one mistyped ore number leaves the mirror without channels for that run. `1,5` is a bad value there, and the four wall percentages must add up to exactly 100.

**Why two halves.** One load that falls back key by key and one write for all keys would be simpler. It would change what lies on disk after a bad value and after an edit made by hand while the server runs, so both halves are kept as they are. Known and kept with them: after a bad value in the second half, the next `chatlog` command that stores a channel writes that whole half from memory — defaults over everything that was not read.
```

Source: step 4b of this plan, "Two halves, and why both stay" and the
table of cases under it; `Config.load`, `loadStrict`, `saveStrict`.

*A new paragraph at the end of "Generation".* The comment over the
records `Cell` and `Edge` in `map/Layout` points here:

```text
**Same seed, same map.** The seed, the settings (walls, water, ores) and the size of the base map decide the map tile for tile, on the hub and on a match server alike. Two random generators are made from the seed: one for the layout (which hexes are filled, which wall stands between two neighbours, the repairs that keep the map connected) and one for the resources (water, tar, the few ore tiles every hex is guaranteed); each is drawn from in a fixed order. The ore fields come from noise, which depends on the seed and the tile alone. Two hash sets are walked while drawing — the filled hexes and the pairs of neighbours — and their order is part of the result: that is why the records `Cell` and `Edge` in `map/Layout` keep their components in their order. On another world size the grid lies elsewhere on the noise: the same hexes and walls, other ore and water.
```

Source: step 4d of this plan, the table of draws and "Hash order".

*Line 84, one sentence at its end.* The comment over
`MatchFolder.refreshJars` points at "Matches" for it:

```text
At hub start-up `MatchFolder.refreshJars` copies the hub's server jar over the jar of every existing worker folder that differs from it in size or is older, so a folder left from before a server update never hosts the old server version; the folders are kept, with their logs.
```

*Line 69, one sentence at its end.* The comment in `StartGate` points at
"Matches" for it:

```text
A joining participant is frozen only after 18 ticks: frozen at once, their camera would stay at the map's origin instead of landing on their unit.
```

**4. The rules step 5d hands over.** Where 5d cut a rule of the game
from a comment and the spec did not have it, the Coder of 5d names it in
his hand-in; at the sign-off of 5d the Chef writes the list into
"Collected for step 6 (docs)", under its bullet on rule 6. 6a does not
start before that list is there, or says "none". For each entry:

- it goes into the section of the spec its comment now points at, as a
  bullet of that section's list or as a sentence at the end of the
  paragraph it belongs to - never into a new section;
- it is written from the old comment (the hand-in names file and lines
  of the commit before 5d: `git show <commit>:<file>`) **and** read
  against the code under that comment. Where the two differ, the code
  holds and the Coder says so in the hand-in;
- it says what a player or an admin sees and, where the comment gave
  one, the reason. No history of the code.

**The pointers.** After 5d the Coder lists every comment that points
into a doc:

```text
grep -rnE "GAMEPLAY|CODE_RULES|CHATLOG_SETUP|CLAUDE\.md|docs/" src
```

For each line the hand-in says where in the doc the promised thing
stands. On the tree of 5c fourteen comments point into the spec and one
at `docs/RESTART_LOOP.md`, which does not exist. Two of the fourteen
find nothing there (`MatchFolder`, `StartGate`). 5d adds more - the one
over the second half of `Config` among them - and turns the one in
`server/Restart` to "Console commands". Point 3 serves those three. A
pointer that still finds nothing after point 4 either gets its sentence
in the spec, by the rules of point 4, or is reported: `src/` is not
touched in this step.

**Not done, on purpose.** No sentence is reworded because it is long or
technical. No section is moved, joined or renamed. The paragraphs on why
something is built as it is ("Why a wave", "Two permission layers", the
ban cascade) stay whole: comments point at them. Seen and left: lines
38, 121 and 195 call the hub's poll of a worker's files "~2 s", line 83
"once a second" - the hub asks once a second, the worker writes once a
second, so news is at most about two seconds old; both are true, neither
is changed.

### 6a - the two small files

- `docs/CHATLOG_SETUP.md`, last line: "See `CLAUDE.md`, section "Discord
  chat mirror", for the full specification." becomes "See
  `docs/GAMEPLAY.md`, section "Discord chat mirror", for the full
  specification." The section moved there before the restructure.
  Nothing else: the jar's name, `config/evict.env`, `duel.maxWorkers`,
  the category *Evict Logs* and the console words are those of the code.
- `build.gradle`, the comment over the encoding: its last sentence "Pin
  it so the build works on any JDK, not just the VSCode-bundled 21."
  becomes "Pin it so the build works on any JDK." No line of the build
  changes.

### 6a - what proves it

The Coder runs these and puts their output into the hand-in; the
Reviewer runs them again.

| # | Proof | Must say |
|---|---|---|
| 1 | `git diff --cached --stat HEAD` | three files: `docs/GAMEPLAY.md`, `docs/CHATLOG_SETUP.md`, `build.gradle`. Nothing under `src/` |
| 2 | `git diff --cached -U0 HEAD -- docs/GAMEPLAY.md \| grep "^@@"` | every changed line of the old file is a line of points 1 to 3, or a line an entry of point 4 was added to. Every other line is the same bytes |
| 3 | the token comparison below | on the side of the old file only the tokens of "What goes". On the side of the new file only the new names of point 1 and what stands in the texts of points 2 to 4 |
| 4 | the name check below | no name of the plugin's code that the tree does not hold |
| 5 | `git show HEAD:docs/GAMEPLAY.md \| grep "^## "` against `grep "^## " docs/GAMEPLAY.md` | the same 21 lines |
| 6 | the pointer list of the hand-in | every pointer lands |
| 7 | `restructure/verify.sh --quick`, `./check.sh` | `VERIFIED`; `GREEN` - the one comment in `build.gradle` broke nothing. The full run is 7a's |

**The token comparison** - how the Reviewer proves that no rule was
lost. A token is a code span (command names, setting keys, file names,
messages, class names: everything between two backticks), a bold label,
or a number. Each is counted, as the texts-and-numbers list counts:

```text
tokens() { grep -oE '`[^`]+`|\*\*[^*]+\*\*|[0-9]+([.,:][0-9]+)*' | LC_ALL=C sort | uniq -c; }
git show HEAD:docs/GAMEPLAY.md | tokens > build/gameplay-old.txt
tokens < docs/GAMEPLAY.md > build/gameplay-new.txt
diff build/gameplay-old.txt build/gameplay-new.txt
```

The old file has 717 different tokens, 1,085 in all. **What goes** -
the whole list; a `<` line of the diff that is not explained by it is a
lost command, key, number or message, and a defect:

- eighteen code spans, each of them once in the old file: the sixteen of
  point 1 (every row but the last has one; in the row of line 93 it is
  `TeamManager`, the row of line 180 has two, `core/io/EnvFile` and
  `core/io/Secrets`), and `CLAUDE.md` and `ExtinctionManager` of point 2;
- seven numbers: `1.15.25`, `1.15.18`, `1.15.19`, `1.15.21`, `1.15.23`
  and `1.9.4`, each once in the old file, and one of the two `1.15.15`;
- one of the eight `2` (the rule's number; a `3` comes for it).

A token that is new, or whose count rises, is not a loss: `RoundEnd`,
`Hexes`, `Elo`, `Rules`, `100` and others stand in the added texts. What
the comparison cannot see is a sentence that keeps its tokens and says
something else. That is what proof 2 is for: the Reviewer reads every
changed line, old beside new - about thirty lines.

**The name check.** Every word in a code span that looks like a name of
code is looked for in `src/`:

```text
grep -o '`[^`]*`' docs/GAMEPLAY.md | grep -oE '[A-Za-z_][A-Za-z0-9_]*' \
  | grep -E '^[A-Z][a-z]+[A-Z]|^[a-z]+[A-Z]|^[A-Z][a-z]{2,}$|^[A-Z_]{4,}$' | sort -u \
  | while read -r word; do grep -rqw -- "$word" src || echo "$word"; done
```

On the tree of 5c it prints 25 words. After 6a it prints these sixteen:
`ArcConnection`, `ArcNetProvider`, `CHATLOG_SETUP`, `CODE_RULES`,
`HttpURLConnection`, `Independently`, `KickReason`, `Mod`, `Name`,
`Net`, `Quan`, `TeamData`, `Units`, `eachClass`, `filterMessage`,
`getCap` - classes of the game and of Java, two file names and three
words of example text. A seventeenth can only be a class of the game or
of Java whose last mention in `src/` was a comment that 5d cut; the
Coder names it. A name of the plugin's own code in the output is a
defect. Then every `Class.member` the spec quotes: the
Reviewer greps the member in the class's file. The ones of our code
after 6a: `Bans.Origin`, `Bans.Request`, `ChatLogCapture.setLockMarker`,
`DiscordFormat.playerName`, `DiscordFormat.sanitize`,
`Help.DISPLAY_ORDER`, `Help.UNLISTED_ARGS`, `Hexes.HEX_RADIUS`,
`LockGate.prefetch`, `Matches.matchStatuses`, `MatchFolder.refreshJars`,
`MessageIdFilter.strip`, `PlayerLock.NAME_PREFIX`, `PlayerLock.free`,
`PlayerLock.stripPrefix`, `RoundEnd.eligibleEarlyEndTeam`,
`RoundEnd.finishExtinction`, `RoundEnd.pinNextMap`, `StartGate.restart`,
`Teams.assignLocked`, `Teams.releaseLocked`, `VpnScan.check`,
`VpnScan.prefetch`, `VpnSources.Result`, `VpnVerdict.Hit`.

**The wrong results that must be caught.** A rule that went with a
sentence around it (the token comparison; the reading of proof 2). A
name replaced by a name that also exists but is the wrong owner (the
`Class.member` list). A section renamed, so that a comment points at
nothing (proof 5). An added text that says more than the code does (the
Reviewer reads the place named under each text of point 3; for point 4
the code under the comment). A line reflowed, so that the diff shows the
whole file (proof 2: `docs/GAMEPLAY.md` has one line per paragraph and
keeps it).

### 6b - `README.md`, the whole text

Today the file is called "Evict Map Generator", gives version 1.9.1, and
lists rules, modes and commands that the spec holds. The owner's order:
what Extinction is, the Discord link, the server address. The file
becomes this and nothing else:

````markdown
# Extinction

Persistent PvP for [Mindustry](https://mindustrygame.github.io/) on a hex map
that is generated anew every round. Every player gets a team of their own and
one hex. Take your neighbours' cores, hex by hex. After an hour and a half the
Extinction eats the map from the outside in, and whoever holds the centre wins.
`/play` starts a match on a server of its own: 1v1, ranked, teams or
free-for-all.

Nothing to install: the plugin runs on the server.

- **Play:** `extinction.servegame.com`
- **Discord:** <https://discord.gg/ytT9caGCjj>

How the game works: [docs/GAMEPLAY.md](docs/GAMEPLAY.md).
Want to change something: [CONTRIBUTING.md](CONTRIBUTING.md).

© Vini2309. All Rights Reserved. 2026 — see [LICENSE](LICENSE).
````

The last line is the old file's, unchanged. What goes: the old title,
the version, the lists of rules, modes and commands, and the section
"Credits" - see "For the owner, before 6b".

### 6b - `CLAUDE.md`, the whole text

The file becomes this. The paragraph that begins "**A restructure is in
progress**" is today's, word for word, and goes in step 7c.

````markdown
# CLAUDE.md — Extinction

Server-side Mindustry plugin (game v157.4, Java 17) for persistent PvP on a
procedurally generated hex map. It runs on a dedicated server; clients install
nothing. Extinction started as a copy of the retired Evict plugin: its jar, its
log lines and its files on the server still carry the name "Evict". The
project's name is Extinction.

One jar, two roles:
- **Hub** — the server players connect to, with the round everyone plays.
- **Match server** ("worker" in the code) — started by the hub for one `/play`
  match, with `-Devict.duelWorker=true`. It runs the same game plus the
  `Referee`, and exits by itself when it is empty.

## Read first, every session

1. `docs/CODE_RULES.md` — how the code is shaped and how a change is made.
2. The section of `docs/GAMEPLAY.md` that the task touches — the spec of how the
   game behaves. Keep it in sync when behaviour changes.
3. Only then the code files the task touches. There is no code map: the file
   tree under `src/Extinction/` is the map.

## How work runs

The owner talks to one session, and that session tells him in plain words what
happened.

- A small fix is made without the roles. Everything beyond that runs through
  the three roles in `.claude/agents/` — see `docs/CODE_RULES.md`, "Who does
  what".
- A change is a branch and a pull request against `main`. Nobody commits on
  `main`; only the owners merge.
- One commit per task, not one per file or sub-step.
- No `Co-Authored-By` line in a commit message.
- English everywhere outside the chat with the owner: code, comments, docs,
  commit messages, branch names, pull requests.

**A restructure is in progress on branch `restructure`.** Its plan, its state and its
checks are in `restructure/PLAN.md`.

## Build

```bash
./gradlew jar   # → build/libs/EvictMapGenerator.jar
./check.sh      # GREEN, or RED when plugin.json and the start-up line disagree; sizes are hints
```

Needs a JDK 17 with `JAVA_HOME` pointing at it; `./gradlew` fetches its own
Gradle. The tests are `tests/test-*.ps1` (PowerShell 7, `pwsh`, Windows only);
they run against the classes of the last build. GitHub builds the jar on every push
(`.github/workflows/build.yml`).

The version stands in two places that must match: `version` in `plugin.json`
and the start-up line in `ExtinctionPlugin` (`Code revision <version>.`). A
version is finished when the build is clean, `./check.sh` says GREEN and every
changed and new file is in the commit.

## The server

Deploy is done by the owner: copy the jar into the server's `config/mods/` and
restart. Nothing else.

- `duel-workers/` is left alone. Every match server's folder gets `config/mods`
  and `config/maps` copied in each time it is started, and when the hub starts,
  `MatchFolder.refreshJars()` brings the server jar in every folder up to date.
  So match servers pick up a new plugin by themselves; deleting the folder
  gains nothing and loses their logs.
- The plugin does not host the hub and does not set its port: that is the
  server's own configuration. Whenever a world loads, the plugin builds the hex
  map on it and a round begins (`oregen auto`, on by default, not saved).
- A match server is hosted by the hub, which types `config port <port>` and
  `host <map> pvp` into it.
- The hub is the only writer of the player database. A match server reads it
  and reports its results through files.

## Other docs

- `CONTRIBUTING.md` — for people who want to change something: fork, build,
  pull request.
- `docs/CHATLOG_SETUP.md` — operator walkthrough for the Discord chat mirror.
````

**Each fact, and what confirms it** - the Reviewer goes to every place:

| The text says | Confirmed by |
|---|---|
| a JDK 17 with `JAVA_HOME`; the wrapper fetches Gradle | this machine: `JAVA_HOME` is set for the whole machine to Temurin 17.0.19, `java -version` says 17.0.19, `./gradlew --version` runs as it is and says Gradle 9.4.1 on that JDK. There is no `gradle` on the path, and none is needed. The JDK inside the VS Code extension is 25 and is not used. GitHub builds with Temurin 17 (`build.yml`) |
| the tests need `pwsh` and the last build's classes | every `tests/test-*.ps1` takes `$env:JAVA_HOME` and puts `build/classes/java/main` on the class path; `pwsh` 7.7 is installed |
| GitHub builds on every push | `build.yml`: `on: push` |
| the version in two places; RED otherwise | `check.sh`, its first check |
| a match server exits by itself when empty | `matches/worker/WorkerExit`; `docs/GAMEPLAY.md`, "Matches" |
| `config/mods` and `config/maps` copied at every start | `MatchFolder.provision`, called for every spawn from `Matches` |
| `refreshJars()` at hub start | `ExtinctionPlugin.init`, the hub's branch; `MatchFolder.refreshJars` and `jarOutOfDate` |
| deleting the folder gains nothing and loses logs | `provision` makes a missing folder anew and copies the server jar when it is missing; `launch` writes the match server's console into `worker.log` in that folder |
| the plugin does not host the hub nor set its port | the only `host` and `config port` in `src/` are the two lines `MatchFolder.launch` types into a match server |
| a world load builds the map; on by default; not saved | the `WorldLoadEvent` listener in `ExtinctionPlugin`; `Seeds.autoGenerate = true`; console `oregen auto` sets the field and nothing writes it |
| the hub types `config port` and `host <map> pvp` | `MatchFolder.launch` |
| only the hub writes the database; a match server reads it | `ExtinctionPlugin.bootstrap`: `playerDb.useHubDatabase("../../config/evict-players.db")` on a match server; `PlayerDb.start` creates the schema only when not read-only |

### 6b - `CLAUDE.md`, before and after, for the owner

The session shows him this list, in German. It is also the Reviewer's
list: every sentence of the old file is either still in the new one or
in one of these rows.

**Gone, because it was not true**

- "No system `java`/`gradle` on this machine - point `JAVA_HOME` at the
  VS Code JDK." Java 17 is installed and the build runs as it is.
- "Set the port with `config port <n>`, host with `host evict-map pvp`",
  and "the server console is not a shell". The owner types neither; his
  server hosts by itself.
- "Workers ... never touch SQLite." A match server reads the hub's
  player database - that is how `/info`, `/top` and `/history` work
  there. It never writes. The new sentence says that.

**Gone, because `docs/CODE_RULES.md` says it and every session reads
that file first**

- The three lines that describe Chef, Coder and Reviewer.
- "They are recommendations a reviewer judges; the build is the one hard
  gate. The rules and `./check.sh` are edited only when the owner asks."
- "Preserve existing gameplay unless a gameplay change is explicitly
  requested."
- "Restructuring is move-only ... 'Improve while moving' is two
  changes."
- "Build after every code change; fix compile errors immediately."
- "... the owner copies it to the server and tests." The copying stays under
  "The server"; that a change is only done once he has played it is said in
  the code rules, "Who does what".

**Gone, because it goes stale**

- The version number (1.15.32). It stands in `plugin.json` and in the
  start-up line; a third copy is the one nobody updates - the README
  still said 1.9.1. The rule that the two must match stays.

**Gone, because the owner decided otherwise**

- "Review is internal, not on GitHub." From the merge on a change is a
  pull request; the Reviewer reads it and only the owner merges.

**New**

- The working conventions: a change is a branch and a pull request,
  nobody commits on `main`, only the owner merges; one commit per task;
  no `Co-Authored-By` line; English everywhere outside the chat with
  him.
- A small fix is made directly; everything beyond it runs through the
  three roles.
- What the build needs (a JDK 17), and where the tests are.
- Two facts about the server, read from the code: a round begins
  whenever a world loads; a match server is started and hosted by the
  hub.
- A pointer to `CONTRIBUTING.md`.

**Said differently**

- "Worker" is introduced as "Match server ('worker' in the code)", and
  "self-terminates (`System.exit`)" is "exits by itself". The hub is
  "the server players connect to, with the round everyone plays"
  instead of "the normal FFA server".
- "`oregen auto` defaults ON, so hosting auto-generates a round" becomes
  "whenever a world loads, the plugin builds the hex map on it and a
  round begins (`oregen auto`, on by default, not saved)".
- "Before declaring a version finished: clean build, check GREEN,
  startup revision matches `plugin.json`, every changed and newly
  required file included" loses its third part: that the two versions
  match is what GREEN means.
- "The code still says 'Evict' in many places" becomes "its jar, its log
  lines and its files on the server still carry the name" - after step 5
  the class names no longer do.
- "`duel-workers/` must **not** be deleted" becomes "is left alone ...
  deleting the folder gains nothing and loses their logs": a deleted
  folder is simply made anew at the next match.
- The section "Build & deploy" is two sections, "Build" and "The
  server". "Working rules" is gone as a heading: two of its four lines
  are in the code rules, the database line stands under "The server",
  the version line under "Build".

**Goes in step 7c, not now:** the paragraph "A restructure is in
progress".

### 6b - `CONTRIBUTING.md`, the whole text

New, at the top of the repository, for people.

The owner approved this text on 2026-11-29. It follows Fish-Community's
file in shape and is shorter. He struck the step "test it on a Mindustry
server of your own": he does not recommend testing locally.

````markdown
# Contributing

What kind of change do you want to make?

## A small change, like fixing a text

You can do it entirely on the GitHub website. You need a GitHub account.

1. Open the file you want to change. If you do not know which one, use GitHub's
   search.
2. Click the edit icon. If GitHub asks you to create a fork, do that.
3. Make your change and click "Commit changes...".
4. Say what you changed, click "Propose changes" and create the pull request.

## A bigger change

Talk to us first on [Discord](https://discord.gg/ytT9caGCjj), so that nobody
builds something twice. Then read [docs/CODE_RULES.md](docs/CODE_RULES.md).

1. Fork this repository and clone your fork.
2. Make a branch for your change.
3. Build it. You need a JDK 17; Gradle comes with the repository.

   ```bash
   ./gradlew jar   # → build/libs/EvictMapGenerator.jar
   ./check.sh      # must end with GREEN
   ```

4. Commit, push, and open a pull request against `main`. Say what a player or an
   admin will notice.

If your change alters how the game behaves, change
[docs/GAMEPLAY.md](docs/GAMEPLAY.md) in the same pull request.

## What happens to a pull request

It is read before it is merged, and only the owners merge. One pull request is
one change. Everything in English: code, comments, commit messages.
````

### 6b - `LICENSE`, the whole text

Ordered and approved by the owner on 2026-11-29 (his answers 1 to 3): the
credits stand here and not in the README; using the plugin needs his
permission, changing the code to contribute does not; "Evict" is
"Extinction". The file becomes this and nothing else. It is the fifth file
of 6b.

````markdown
© Vini2309. All Rights Reserved.
2026

This plugin is not open source.

You may read the code, fork it, change it and run it privately. A pull request
to this repository needs no permission. What you contribute becomes part of the
project under these terms.

Running a public server with it, or passing it on - changed or not - needs my
written permission first. Ask me.

Extinction is run by actualquak, Vini2309 and Virogens. All three are owners of
the server and the project, equally — nobody is above the others. Copyright and
all rights to this code are held by Vini2309.

No warranty of any kind. Use at your own risk.
````

All of 6b has the owner's go (2026-11-29): `README.md`, `CONTRIBUTING.md`,
`LICENSE`, the new `CLAUDE.md`, the rule changes. On the licence he said what
he means: nobody is to run a public server of their own with the plugin;
private use does not concern him. The two paragraphs above say that.

**The hint for small files goes** - his decision: a hint nobody acts on is
either a wrong check or wrong files, and it is the check. `check.sh` loses
the line `SMALL=100 ...` and the line that prints `- part of a neighbour?`;
nothing else in it changes. The hints for a file over 1000 lines, for a
folder with more than 12 files and for files at the top stay. `check.sh` is
the sixth file of 6b. After it `./check.sh` prints no hint for a small file.

### 6b - `docs/CODE_RULES.md`, every change

The first paragraph, rule 2, rule 6 and the first three lines of
"Changing code" stay as they are, byte for byte. Seven passages change.
The whole new text of each:

**Rule 1** - one sentence more, at its end:

```text
1. **A folder is a feature.** `src/Extinction/` itself holds only the plugin
   file and `Config`. Everything else lives in a folder named after something
   a player or an admin would recognise — `bans`, `matches`, `round`,
   `discord`. A feature with parts of its own may have folders inside it.
   What several features use lives in `shared`.
```

**Rule 3** - one sentence more, at its end:

```text
3. **Commands are data, in one place.** Every command is one entry in
   `commands/Player`, `commands/Admin` or `commands/Console` — arguments,
   description, permission, handler. A command is never its own class; what
   the command does lives in its feature's folder. A console command exists
   only for something an admin changes while the server runs; a value set
   once lives in the properties file, without a command. Two exceptions
   stand, on purpose: a match server's `/t` is registered by
   `matches/worker/MatchChat`, because it has to replace the game's own; and
   the Discord wiring (`discordstatus`, `banlog`, `chatlog`,
   `discordcommands`) is set from the console although it is set once.
```

**Rule 4:**

```text
4. **One config.** Every setting is a field of `Config`, which reads and
   writes the properties file. A new setting is one new field and its line
   in `load()` and in `save()` — no getter, no setter, no command. The map's
   settings (walls, water, ores) and the chat mirror's channels are an older
   half of the same file, read, checked and written as groups. They stay as
   they are, and a new setting does not copy them.
```

**Rule 5:**

```text
5. **Start-up is one readable list.** The plugin file builds the features and
   switches them on, in order. A feature registers its own events, chat
   filters and packet handlers itself, in the method the plugin file calls
   for it: `install()`, or `start()` when it also reads what it stored or
   opens a connection. An event that belongs to no single feature, or whose
   place among the other listeners matters, is wired in the plugin file,
   with the call it makes. Features that need each other in a circle are
   introduced to each other there as well. No class whose job is to hold
   other classes, none that only forwards.
```

**"Sizes worth a second look"** - the middle bullet goes ("A file under
about 100 lines is probably part of its neighbour."), by the owner's
decision; the other two bullets and the sentence above them stay. Nothing is
added: whether a short file is a topic of its own is rule 2's question and
the Reviewer's judgement, not a count of lines.

**"Changing code"**, its last bullet:

```text
- Build after every change: `./gradlew jar`. Then `./check.sh` and the tests
  (`tests/test-*.ps1`).
```

**"Who does what"** - its first sentence, and the paragraph behind the
three roles. The three bullets for Chef, Coder and Reviewer and the last
line stay:

```text
A small fix is made without the roles. Everything beyond that runs through
three roles (`.claude/agents/`), started one after another by the session the
owner talks to:
```

```text
A change reaches `main` as a pull request. The Reviewer reads it before it is
merged, and only the owners merge. GitHub builds the jar on every push; the
owner copies it to the server and plays a round. Only then is a change really
done — no session can verify that part.
```

**Each new claim, and what confirms it:**

| The rule says | Confirmed by |
|---|---|
| rule 1: what several features use is in `shared` | `shared/` holds `Dialogs`, `MessageIdFilter`, `PluginLog`, `PropertiesFile`, `Secrets`, `Text`; each is used from more than one folder |
| rule 2: `Bans`, `Teams`, `Leaderboard`; no `*Manager`, `*Helper`, `*Util` | the tree after 5b |
| rule 3: `/t` on a match server | `ExtinctionPlugin.registerClientCommands`, its last lines; `MatchChat.registerTeamChatCommand` |
| rule 3: the Discord wiring is set from the console | `commands/Console`: `discordstatus <url>`, `banlog <url>`, `chatlog hub <id>`, `discordcommands role <name>`; `docs/GAMEPLAY.md`, "Secrets file", last bullet, says why |
| rule 4: a field and its line in `load()` and `save()` | `Config`: the first twenty keys |
| rule 4: an older half, in groups | `Config.loadStrict`, `saveStrict`, the five private checkers, the four `compact...Settings()`, the three chat-mirror methods |
| rule 5: `install()` or `start()` | twelve calls of `install()` and six of `start()` in the plugin file. `start()`: `PlayerDb` (schema, shutdown hook), `BanLog` and `DiscordStatus` (the stored webhook), `VpnScan` (key and cache), `ChatLogReporter` (token and channels), `DiscordCommands` (token, connection) |
| rule 5: an event whose place matters is wired in the plugin | the six listeners at the end of `init()`, behind the update trigger: they must come after the join and leave lists |
| rule 5: introduced to each other there | the six setter calls at the end of `bootstrap()` |
| sizes: `check.sh` prints hints and never fails for them | `check.sh`: 1000 and 12, after the small-file hint has gone; only the version sets RED |
| changing code: the tests | the nine `tests/test-*.ps1` |

Two calls are named `installChatFilter()` (`ChatLogCapture`, `MatchChat`)
and two `load()` (`Config`, `AdminSync`), and `Referee.install`
registers nothing with the game. The rule names the two common words and
is not made longer for these; they are on the list of what is left as it
is.

### 6b - the rule changes in plain words, for the owner

The session shows him this list with the other texts, in German.

1. **Rule 1** says one thing more: what several features need lives in
   the folder `shared`. It was so already; the rule did not say it.
2. **Rule 3** names the two places where the code does not follow it,
   and that this is on purpose: a match server brings its own `/t`, and
   the Discord wiring is set at the console although it is set only
   once.
3. **Rule 4** said a new setting is "one new field". In truth it is a
   field and one line each for reading and for writing. And it now says
   that the map's settings and the chat mirror's channels are an older
   part of the file that works differently, and that a new setting does
   not copy it.
4. **Rule 5** said every part switches itself on in a method called
   `install()`. Some are called `start()`. It also says now what the
   plugin file does besides: it wires the events whose order matters,
   and it introduces the parts that need each other.
5. **Sizes:** one addition - a hint is a question, not an order. About
   eleven small files are each a topic of their own and stay;
   `./check.sh` goes on printing them. If he would rather not see them,
   that is a change to `check.sh` and his to ask for.
6. **Changing code:** after the build and `./check.sh`, the tests are
   run too.
7. **Who does what:** a small fix is made directly, the three roles are
   for everything beyond. "Review happens here, not on GitHub" is
   replaced: a change reaches `main` as a pull request, the Reviewer
   reads it, only the owner merges.

Rules 2 and 6 and the opening paragraph are unchanged.

### For the owner, before 6b

Four things the texts cannot settle. The session asks him; none of them
stops 6a.

1. **The credits.** The README of today names three owners of "Evict" -
   actualquak, Vini2309, Virogens - "equally, nobody is the boss". His
   order for the new README names three things and no credits, so the
   text above has none. `LICENSE` still names the three. Should a
   credits line stay in the README?
2. **`LICENSE` and contributions.** It says that copying and changing
   the code needs his written permission first. `CONTRIBUTING.md`
   invites forks and pull requests. The text above bridges it with one
   sentence ("A fork is for preparing a pull request to this
   repository"). Whether that is what he means, and whether `LICENSE`
   should say it, is his.
3. **`LICENSE` says "Evict is run by ..."** The project is Extinction
   and lives in an organization now. His text, his call; this step does
   not touch it.
4. **The size hints** for small files (rule change 5): leave
   `./check.sh` printing them, or not.

### 6b - order of work and what proves it

1. The Coder places the four texts: `README.md` and `CONTRIBUTING.md`
   whole, `CLAUDE.md` whole, the seven passages of `docs/CODE_RULES.md`.
   Stages the four files. Commits nothing.
2. The Reviewer checks the facts (below), so that the owner reads
   nothing that is wrong.
3. The session shows the owner: the before-and-after list of
   `CLAUDE.md`, `CONTRIBUTING.md` whole, the rule changes in plain
   words, the README, and the four questions. He says yes or names what
   to change.
4. What he changes, the Chef changes in this plan; the Coder places it;
   the Reviewer reads the changed sentences. The session commits only
   after his yes.

The session may show him the texts earlier, as soon as this plan is
signed. What the Reviewer or he changes afterwards is shown to him again
as the changed sentence, not as the whole file.

| Proof | Must say |
|---|---|
| `git diff --cached --stat HEAD` | `README.md`, `CLAUDE.md`, `CONTRIBUTING.md`, `docs/CODE_RULES.md` and no other file |
| the three whole texts against this plan, with the lines below this table | no difference, three times |
| `git diff --cached HEAD -- docs/CODE_RULES.md` | the seven passages and nothing else |
| the two tables "what confirms it" | the Reviewer goes to every place named and finds it so |
| every path, file and command the four files name | exists: `ls` for each path, `grep` in `src/` for each class and method, the console words in `commands/Console` |
| the old `CLAUDE.md` (`git show HEAD:CLAUDE.md`), sentence by sentence | each sentence is in the new file or in a row of the before-and-after list. A sentence in neither is a defect |
| the two links and the address | the Discord link and `extinction.servegame.com` are those of the owner's decisions, letter for letter |
| `restructure/verify.sh --quick` | `VERIFIED` - nothing a build is made of was touched |

Each whole text stands in this plan between a line of four backticks
with the word `markdown` and a line of four backticks alone. This cuts
one out and compares it with its file:

```text
text_of() { awk -v h="$1" 'index($0, h) == 1 {s = 1} s && /^````$/ {exit} f {print} s && /^````markdown$/ {f = 1}' restructure/PLAN.md; }
text_of '### 6b - `README.md`, the whole text'       | diff --strip-trailing-cr - README.md
text_of '### 6b - `CLAUDE.md`, the whole text'       | diff --strip-trailing-cr - CLAUDE.md
text_of '### 6b - `CONTRIBUTING.md`, the whole text' | diff --strip-trailing-cr - CONTRIBUTING.md
```

The Coder may place the texts the same way (`text_of ... > README.md`)
instead of typing them. Line ends are no matter: git stores each of
these files with Unix line ends whatever the working tree has.

**The wrong results that must be caught.** A sentence of the old
`CLAUDE.md` that went and is in no row (the last but one proof). A fact
written from memory instead of from the code (the two tables). A rule
changed in meaning beyond the seven passages (the diff). A link typed
wrong.

## Step 7 - The end

Twenty commits meet the real server. The owner's decisions fix the
frame: version 1.16.0; the jar is built here; **he plays it on the
server with a game account first**; only then the branch is pushed and a
pull request opened, its commits kept; only he merges.

| # | What | Who | A commit | What proves it |
|---|---|---|---|---|
| 7a | Version 1.16.0, and the last word of every check | Coder, Reviewer | yes | `VERIFIED` on the code before the version; after it one class file differs, in one text; the jar differs from the checked jar in two files; every check runs once more on the jar of 1.16.0 |
| 7b | The owner plays that jar on the server | the owner | no | his word |
| 7c | The restructure's tools leave the repository | Coder, Reviewer | yes | the tip builds, file for file, the jar he played; build, `./check.sh`, the nine tests |
| 7d | Push and pull request | the session | no | GitHub's build of the branch |

**Why this order.**

- **Every check speaks on the final code, twice.** Once before the
  version changes, with a plain `VERIFIED`; once after it, on the jar
  the owner gets. The version itself is a change no check could judge:
  the round proof compares with a jar that says 1.15.32 at start-up, so
  after the version it differs in that one line, and 7a shows that it is
  the only one.
- **The tools stay until his test has passed.** If the server shows
  something the checks could not see, the fix is made with every check
  still in the repository.
- **After his test only 7c follows,** and 7c touches nothing a jar is
  made of. That is not taken on trust: the jar built from the tip is
  compared with the jar he played, entry for entry.

**The jar comparison,** used in 7a and 7c. For each entry of a jar its
length, its checksum and its name:

```text
entries() { unzip -v "$1" | awk '$7 ~ /^[0-9a-f]{8}$/ {print $1, $7, $8}' | LC_ALL=C sort -k3; }
diff <(entries <one jar>) <(entries <the other>)
```

Tried on a jar of step 5: 495 entries, 242 of them under `Extinction/`
(227 classes and 15 folders), `plugin.json` among the rest. A jar file as
a whole is never the same twice - it carries the time it was built -, so
"the same jar" always means this comparison, and "the jar he played" is
one file that is kept, not built again.

### 7a - version 1.16.0

The tree is clean; the last commit is 6a (or 6b, if the owner has
answered).

**Order of work.**

1. `build/classes` and `build/libs` are deleted - not all of `build/`,
   which holds the old jars of the two-jar checks. `restructure/verify.sh`
   in full: `VERIFIED`, every line `ok`. This is the last run on the code
   as it was built and reviewed in steps 0 to 6. The jar is copied to
   `build/final/before-version.jar`.
2. Three edits, each inside one line:
   - `plugin.json`: `"version": "1.16.0"`.
   - `src/Extinction/ExtinctionPlugin.java`, the start-up line: `Code
     revision 1.15.32.` becomes `Code revision 1.16.0.` Nothing else of
     that line, nothing else of that file.
   - `restructure/inventory-before.txt`, the one line that holds that
     text: the same replacement, by hand. The list is **not** written
     anew from the code; its own diff is then this one line.
3. `build/classes` and `build/libs` are deleted again. `./gradlew jar`.
   `./check.sh`.
4. `restructure/code.sh HEAD`.
5. The jar comparison: `build/final/before-version.jar` against
   `build/libs/EvictMapGenerator.jar`.
6. `restructure/verify.sh` in full, once more.
7. The six transcripts of that run (below).
8. The jar is copied to `build/final/EvictMapGenerator.jar`, and
   `sha256sum build/final/EvictMapGenerator.jar` goes into the hand-in.
   **This file is the release.** It goes to the owner; nobody builds
   another for him, and nobody runs `./gradlew clean` until the branch is
   merged - `build/final/` must survive.
9. Stage `plugin.json`, `src/Extinction/ExtinctionPlugin.java`,
   `restructure/inventory-before.txt`.

If 6b is not committed yet, `CLAUDE.md` still says "Current version
**1.15.32**": the session changes the number in this commit, as it did
with the two names in 5b. `docs/GAMEPLAY.md` says "Since 1.15.32" of a
rule of `/info`; that is the rule's history and stays.

**What proves it.**

| Proof | Must say |
|---|---|
| `restructure/verify.sh`, before the edits | `VERIFIED` |
| `./check.sh` | `ok    1.16.0 in plugin.json and in the startup line`, `GREEN` |
| `restructure/code.sh HEAD` | `DIFFERENT: 1 of 227 classes` - `Extinction/ExtinctionPlugin.class`, and under it one `<` line and one `>` line, the text of the start-up line with the old number and with the new |
| the jar comparison | two entries differ, `Extinction/ExtinctionPlugin.class` and `plugin.json`, each one byte shorter - `1.16.0` is one character shorter than `1.15.32`; the other 493 are the same |
| `restructure/verify.sh`, after the edits | the build, the texts and numbers (`identical`: the list changed by the same word as the code), the nine tests, the real server, the settings file, the player database and the maps say `ok`. **The rounds say `FAIL`, and must:** the old jar of that check is the plugin before step 4e, which logs `Code revision 1.15.32.` when it starts. So the run ends `NOT VERIFIED: 1 check(s) failed`. Any other `FAIL` is a finding |
| the six transcripts | each the same on both jars once the old side's version is read as the new one - six times `same but for the version` |
| `git diff --cached --stat HEAD` | three files, one line each |

The real-server check after the edits is the one proof that `plugin.json`
still loads: `check.sh` reads the version with a pattern and would say
`GREEN` to a file with a comma missing, and no class file holds it. The
server check boots the jar as hub and as match server and stops when the
plugin's start-up line does not come.

The transcripts, with `$OUT` the folder `build/round/<...>` that the
last line but one of `build/verify/round.log` names behind `Outputs:`:

```text
(cd "$OUT/old" && find . -name round.txt | LC_ALL=C sort) | while read -r scene; do
    if diff <(sed 's/Code revision 1\.15\.32\./Code revision 1.16.0./' "$OUT/old/$scene") "$OUT/new/$scene" > /dev/null
    then echo "same but for the version: $scene"; else echo "DIFFERENT: $scene"; fi
done
```

**What the Reviewer does.** Reads the three changed lines. Runs
`./check.sh`, `restructure/code.sh HEAD`, the jar comparison,
`restructure/verify.sh` in full and the transcript loop himself. Then
compares `build/libs/EvictMapGenerator.jar` with
`build/final/EvictMapGenerator.jar` by the jar comparison: no entry
differs - the file that goes to the owner is the jar that was checked.

**The wrong results that must be caught.** The version in one place only
(`check.sh`: `RED`). A `plugin.json` that no longer loads (the server
check). A second line of code touched (`code.sh` shows more than one
pair; the jar comparison shows a third entry). The list of texts written
anew instead of changed by one word (its diff shows more than one line).
A round that differs in more than the version (the loop says
`DIFFERENT`). A jar handed over that is not the jar checked (the
Reviewer's last comparison; the checksum in the hand-in).

### 7b - the owner's test

**The session pushes nothing before the owner has said that his test on
the server passed. Not after the checks, not after the Reviewer, not
because GitHub would build it anyway.** Until then the restructure
exists on this machine and on his server and nowhere else.

The session gives him the file `build/final/EvictMapGenerator.jar` and
the list below, in German. He needs the server's console, Discord, the
game, and for part D a second player (a friend, or a second account on
another device). About an hour.

**Before he starts**

- Keep the jar that is on the server now (1.15.32). Going back is
  copying it over the new one and restarting. Nothing else is different
  between the two: the same settings file, the same player database, the
  same ban, lock, mute and warning files.
- Copy the new jar over the one in the server's `config/mods/`. Do not
  delete `duel-workers/`.
- **Restart at once** - `restart now`, or stop and start. Not a queued
  `restart`: until the hub restarts it runs the old plugin, but every
  match it starts already copies the new jar.
- If he or another admin keeps `js` lines of his own that name a class
  of the plugin, they need the new names - the thirteen of step 5, "For
  the owner" (`Packages.Extinction.round.TeamManager` is now
  `...round.Teams`, and so on).

**The list.** The items marked ★ matter most; if time is short, those.

*A. Start-up, at the console*

1. ★ The console prints `[EvictMapGenerator] Loaded. Code revision
   1.16.0.` and no red error and no stack trace before it.
2. The server hosts by itself as always and a round begins: a line
   `World loaded. Generating Evict terrain with seed ...` and then
   `Done. seed=...`.
3. Type `oregen`: a few lines of status, the first `autoGenerate: true`.
   Type `chatlog`: the checklist as he knows it - the token loaded, `hub`
   and every port as they were set up. Type `matchstatus`: the pool's
   settings.

*B. Alone on the hub*

4. ★ Join with the game account. He gets a team of his own and a start
   hex with a core and the start buildings; the map looks as always -
   hexes, walls, ore, water. In Discord, `#hub` says `<name> joined.`
5. A chat line, then `/help`, `/time`, `/info`, `/top`, `/history`: each
   answers as before, and the chat line and the commands appear in
   `#hub`.
6. At the console `oregen gen`, while he is connected. It throws the
   running round away, so now, while nobody else plays. The console
   prints `Done. seed=...` without an error; he is on a new map and has
   a team and a start hex again. If the picture looks wrong, reconnect
   once - that is normal for this command.
7. ★ Take a core: destroy a neighbouring Fallen core. The hex is his at
   once, the buildings in it are gone, and five seconds later a Core
   Shard of his stands there.
8. At the console `corecap 1`: no error, and his unit cap is higher by
   one per core. It is gone again with the restart at the end.
9. The status message in Discord shows one player and the round's
   running time, and its "Updated ... ago" keeps moving.

*C. A match, alone*

10. ★ `/play`, then Training. He is moved to a match server, reads
    `Training starts in 5` down to `GO!`, and has a hex. The Discord
    channel of that port gets a start entry; the status message shows
    the match.
11. `/restart` there: `New world in 3`, `2`, `1`, a new map, and the
    five-second start again.
12. ★ `/die`: the match ends, five seconds later he is back on the hub
    and gets a hex. The port's channel gets the end entry.

*D. With a second player*

13. ★ `/play`, then 1v1, pick the other player; they accept. Nowhere in
    the menus or the invitation do the words "Pure" or "Nerf" appear.
    Both are moved; the countdown; play a minute.
14. ★ One of the two types `/die`. The other wins; both are back on the
    hub five seconds later. `/history` shows the match for both, one win
    and one loss. The port's channel in Discord: start entry, their
    chat, end entry with winner, loser and duration. If they play Ranked
    as well: a line with the ELO change follows the end entry, and
    `/top` and the ladder in the status message have moved.
15. While one of them is in a match (Training will do), the other types
    `/spectate` on the hub: one button per match, with **two lines** -
    the names above, the mode below. A click: he watches the match. `/s`
    there, `Return to the lobby`: back on the hub.
16. At the same time, in the game's server list: the server counts the
    players on the hub and the players in matches together.
17. If they are three: `/play`, then Teams, Random Teams or FFA.
    Everybody picked gets an invitation to accept or decline; one
    decline cancels it for all; when all accept, the match starts.
18. On the hub he destroys the second player's only core. They are
    Fallen and are told so. They type `/invite`; he, the leader of his
    team, accepts with `/invite <number>`; they are on his team.
19. ★ A ban and an unban through Discord, on the second account. Its
    UUID: `playerinfo <name>` at the console. In Discord `/ban <uuid>
    <reason>`: only he sees the answer; the account is kicked and reads
    the ban screen with the appeal link; the hub's chat says `<name> was
    banned.`; the ban-log channel has the entry with his Discord name,
    the reason, the uuid and the address. Then `/unban <uuid>`: the
    answer, an `unbanned` entry in the ban log, and the account can join
    again.
20. If he has a fresh account and a VPN: join through the VPN. The
    account is locked - a red padlock in front of the name, it cannot
    chat or build, it reads the notice with the Discord invite - and the
    ban-log channel says `VPN check: <name> joined first time`. `/free`
    in the game, pick the account, confirm: it gets a team and a hex.
    Without a fresh account: `free` at the console lists the locked
    accounts, and `vpn test <an address>` prints what each service
    answered and posts a test line into the ban-log channel.

*E. The end of a round*

21. ★ At the console `round time 5395`. Within seconds the Extinction
    warnings and `Extinction has begun.`; the map is eaten from the
    outside in. Within ten to fifteen minutes the round ends - the chat
    says who won EXTINCTION -, a new map is generated and everyone
    connected gets a new hex. `#hub` in Discord: the round-end entry
    (who won, how long the round ran, how it was won) and `A new round
    has started (seed ...)`. The console: `Done. seed=...` and no error.

*F. The restart*

22. `restart now` at the console: a ten-second countdown on the screen
    and in the chat, the server exits, his start script brings it back.
    The status message in Discord goes to `Offline` and comes back. The
    console says `Loaded. Code revision 1.16.0.` again.

He answers with "passed", or with the number of the item and what he
saw.

**Where the list comes from.** It is what no check here could see: a
real client that joins and what it is sent (the round proof, step 4e,
"What it cannot see"); a real connection, the ban screen, a VPN verdict
that takes time; `/play` from the hub through to a match server and back
- the checks start a match server from a handshake file, never from a
hub -; Training, Ranked and Random Teams, `TrainingRestart`, `Restart`
and `DiscordStatus`, which no scene plays; the round-end report beyond
its one sentence; `oregen gen` with players connected, the one case in
which the scan inside the generation meets a player; anything that
happens in a tick - the update trigger, the count for the server list
(step 4f); and the code no scene reaches (step 5, "What no check sees").
The console words `oregen`, `corecap` and `chatlog` are the three whose
work step 4a moved.

### If his test finds something

- **First question: does 1.15.32 do the same?** He knows it, or he puts
  the old jar back and looks. If it does, it is an old fault and not the
  restructure's: it is written down for afterwards and does not stop the
  test.
- If it does not: a normal step, on the branch, before any push. The
  Chef plans it - what is wrong, in which file, and what will prove the
  fix -, a Coder builds it, a Reviewer judges it, the session commits it
  as a commit of its own. The tools are still there; that is why 7c
  comes after the test.
- For such a step the checks are read as after 7a: the rounds say `FAIL`
  for the version line, so the transcript loop of 7a is run, or the
  round proof is given the jar he played as its old side - `pwsh
  tests/round/compare.ps1 -Old build/final/EvictMapGenerator.jar` - and
  the fix's plan names the lines that are meant to differ.
- The version stays 1.16.0: nothing has been released. The new jar
  replaces `build/final/EvictMapGenerator.jar`, with its new checksum in
  the hand-in, and the owner plays again - the item that failed and the
  marked ones.

### 7c - the tools leave

Only after the owner's "passed". 6b must be committed. The head of this
plan says the folder is deleted before the merge; this is where.

**What is removed** - 37 files, with `git rm -r`:

| Path | Files | What it was |
|---|---|---|
| `restructure/` | 12 | this plan, `verify.sh`, `Inventory.java`, the three frozen lists, `smoke.ps1`, `maps.ps1`, `Rename.java` and `renames.txt`, `code.sh`, `long-comments.awk` |
| `tests/round/` | 8 | the round proof: `compare.ps1`, `drive.js`, six scenes |
| `tests/config-file/` | 12 | the settings-file check |
| `tests/data-file/` | 5 | the player-database check |

The places that looked a name up twice, for an old jar and a new one
(`drive.js`, `Drive.java`, `Probe.java`, `smoke.ps1`), are all inside
these folders and go with them. The nine tests that lie directly in
`tests/` stay; thinning them out is point 1 of the cleanup list.

**What is edited with it** - looked for in every tracked file: nothing
else names the folders. Not `check.sh`, not `build.gradle`, not the
workflow, not the nine tests, not a doc under `docs/`.

| File | Today | Becomes |
|---|---|---|
| `.gitattributes` | the comment "Shell scripts and the restructure comparison lists keep Unix line ends on every machine." and the line `restructure/*.txt text eol=lf` | the comment "Shell scripts keep Unix line ends on every machine."; the line goes. `*.sh text eol=lf` stays |
| `CLAUDE.md` | the paragraph "**A restructure is in progress on branch `restructure`.** Its plan, its state and its checks are in `restructure/PLAN.md`." | goes, with the empty line behind it |
| `.claude/agents/chef.md`, `coder.md`, `reviewer.md`, the line "Read first" | "... `CLAUDE.md`, `docs/CODE_RULES.md`, and while the restructure runs `restructure/PLAN.md`." | "Read first: `CLAUDE.md` and `docs/CODE_RULES.md`." |
| `chef.md` | "You write no Java. You write plan text in `restructure/PLAN.md` and nothing else." | "You write no Java and change no file of the project. Your plan is your report." |
| `coder.md` | "Never edit `docs/CODE_RULES.md`, `check.sh`, `.claude/`, or the files in `restructure/` other than what your step names." | "Never edit `docs/CODE_RULES.md`, `check.sh` or `.claude/` other than what your step names." |
| `coder.md`, "Before you report", points 1 and 2 | `restructure/verify.sh --quick` while working; `restructure/verify.sh` once at the end, it must end with `VERIFIED` ... | "1. `./gradlew jar` while working." and "2. At the end `./gradlew jar`, `./check.sh` - it must say `GREEN` - and every `tests/test-*.ps1`. If one fails and the plan expects exactly that, say which and why." Point 3 stays |
| `coder.md`, "Your report" | "The last lines of `restructure/verify.sh`, copied, not summarised." | "The last lines of `./check.sh` and the result of every test, copied, not summarised." |
| `reviewer.md`, point 3 | "Run `restructure/verify.sh` yourself and read its output. A difference it reports is a defect unless the plan says to expect exactly that." | "Run `./gradlew jar`, `./check.sh` and every `tests/test-*.ps1` yourself and read their output. A failure is a defect unless the plan says to expect exactly that." |
| `reviewer.md`, "Your report" | "Then the last lines of `restructure/verify.sh`, copied." | "Then the last lines of `./check.sh` and the result of every test, copied." |

This step names the three files under `.claude/`: the Coder places
these sentences and nothing else there. They change as far as a name is
gone and no further. That the roles were written for a restructure
("Behaviour never changes", "Move text unchanged") and will plan and
build features after it is a pass of its own, for the owner to order;
see "Afterwards".

**Order of work.**

1. The hash of the last commit that still holds this plan is noted: `git
   rev-parse HEAD`. It goes into the pull request's text.
2. `git rm -r restructure tests/round tests/config-file tests/data-file`;
   the edits of the table.
3. `build/classes` and `build/libs` are deleted - **not** `build/final/`.
   `./gradlew jar`. `./check.sh`.
4. The nine tests: `for t in tests/test-*.ps1; do pwsh -NoProfile -File
   "$t" > /dev/null 2>&1 && echo "ok    $t" || echo "FAIL  $t"; done`.
5. The jar comparison: `build/libs/EvictMapGenerator.jar` against
   `build/final/EvictMapGenerator.jar`.
6. Stage everything.

**What proves it.**

| Proof | Must say |
|---|---|
| `git diff --cached --stat HEAD` | 37 files deleted, five edited (`.gitattributes`, `CLAUDE.md`, the three role files); nothing under `src/`, not `plugin.json`, not `build.gradle`, not `check.sh`, not one of the nine tests |
| `./gradlew jar` | builds |
| `./check.sh` | the same lines as in 7a, `GREEN` |
| the nine tests | nine `ok` |
| the jar comparison | no entry differs: the tip builds the jar the owner played |
| `git grep -nI -e "restructure" -e "verify\.sh" -e "PLAN\.md" -e "tests/round" -e "tests/config-file" -e "tests/data-file" --cached` | nothing |
| `git ls-files \| sort -f \| uniq -di` | nothing: no two paths that differ only in capitals. GitHub builds on Linux, where that matters, and has never built this tree |

**The wrong results that must be caught.** A file removed that the build
or a test needs (the build; the nine tests). A reference left behind
(`git grep`). A jar that is no longer the one he played (the jar
comparison) - then something under `src/` or `plugin.json` moved, and
that is a defect whatever it is. `build/final/` swept away with the rest
(the comparison has no second side: stop and say so; the jar is still on
the server).

**What is left on the machine and not in the repository:** `build/` and
`.gradle/server-cache/` - old jars, transcripts, the downloaded server.
Both are ignored by git. `build/final/` is kept until the branch is
merged; the rest may go any time.

**What survives of this plan.** The file is in the history: `git show
<the hash of point 1>:restructure/PLAN.md`. The commits are kept, so the
hash stays valid on `main`. What is still open - "Open points" 3, 4, 5
and 7, "Left as it is, on purpose" of step 5, and "Cleanup the owner
raised" - goes into the pull request's text, below, so that it can be
read without git.

### 7d - push and pull request

**Only after the owner's "passed" and after 7c is committed.** See the
hard line at the head of 7b.

1. `git status` is clean; `git log --oneline main..restructure` shows
   one commit per step, and the fixes if there were any.
2. `git push -u origin restructure`.
3. GitHub builds the branch (the workflow runs on every push). It has
   never built this tree: it uses its own Gradle 8.7, Temurin 17, on
   Linux. The session waits for it - `gh run watch` - and reports. A red
   build is a normal fix step on the branch.
4. `gh pr create --base main --head restructure`, with the title and the
   text below.
5. The session tells the owner the pull request is open. **Only he
   merges** - with "Create a merge commit". Not "Squash", which would
   make one commit of twenty; not "Rebase", which would give every
   commit a new hash and break the one the text names.

The jar on the server stays where it is. The jar GitHub builds is the
same code built by another machine; it is not the file he played, and
nothing has to be copied again after the merge.

**Title:** `Restructure: one folder per feature, readable names, Pure and Nerf removed (1.16.0)`

**Text** - the session fills in the hash:

````markdown
The plugin as it was, built cleanly. One commit per step - please merge with a
merge commit, so they stay.

## What changes for a player or an admin

- **Pure matches and Nerf are gone**: the `Extinction | Pure` question in
  `/play`, `/maps` and the map vetoes, `/play nerf`. Everything else in `/play`
  is as it was.
- Nothing else. The same commands and answers, the same settings file, the same
  player database, the same files on the server, the same log lines, the same
  jar name. An admin's own `js` line that names a class of the plugin needs the
  new name.

## What changes for a contributor

- **The tree.** `src/Extinction/` holds `ExtinctionPlugin` and `Config`.
  Everything else is in a folder named after its feature: `bans`, `commands`,
  `discord` (with `chatlog`), `map`, `matches` (with `menus` and `worker`),
  `moderation`, `players`, `round`, `server`, `shared`, `vpn`. 101 files in 14
  folders.
- **The big files are cut along their topics**: `TeamManager`,
  `PlayerDataManager`, the two map generators and the plugin file. Small files
  that belonged together are joined. `ConsoleCommands` and `EvictSettings` are
  dissolved into `commands/Console` and `Config`.
- **Names say what the thing is today.** 13 files:

  | Was | Is |
  |---|---|
  | `EvictMapPlugin` | `ExtinctionPlugin` |
  | `TeamManager` | `round/Teams` |
  | `InviteManager` | `round/Invites` |
  | `HexGrid` | `round/Hexes` |
  | `EvictTerrainGenerator` | `map/MapGenerator` |
  | `ResourceGenerator` | `map/Resources` |
  | `EvictRuntimeState` | `map/Seeds` |
  | `WorkerFolder` | `matches/MatchFolder` |
  | `WorkerReports` | `matches/MatchReports` |
  | `Matchmaking` | `matches/menus/PlayMenu` |
  | `History` | `players/HistoryMenu` |
  | `DiscordModeration` | `discord/DiscordCommands` |
  | `DiscordGuildSetup` | `discord/chatlog/ChatLogSetup` |

  With the classes, fields and methods that follow them, 61 names in all
  (`duel...` is `match...` where any `/play` match is meant).
- **Comments are short** (`docs/CODE_RULES.md`, rule 6). A rule of the game
  that a comment had to drop stands in `docs/GAMEPLAY.md`.
- **Docs.** A short `README.md`, a new `CONTRIBUTING.md`, `CLAUDE.md` and
  `docs/CODE_RULES.md` brought up to the tree, `docs/GAMEPLAY.md` with the
  names of today.
- **Version 1.16.0.**

## How it was checked

Every step was compared with the plugin before it: every text and number in the
code, the nine tests, real servers booted as hub and as match server, the list
of commands, the map from fixed seeds, the settings file, the player database
and six scripted rounds. Then the owner played the jar of this branch on the
live server. The tools of those comparisons are removed in the last commit; they
and the plan with every decision are in the history:
`git show <hash>:restructure/PLAN.md`.

## Left as it is, on purpose

Seen on the way and not changed, because each is a change of its own:

- Two settings that nothing applies: `rules.unitBuildSpeedMultiplier` and
  `rules.bannedBlocks` (`docs/GAMEPLAY.md` now says so).
- `Config` reads and writes its file in two halves that treat a bad value
  differently (`docs/GAMEPLAY.md`, "Properties-only settings").
- Switching a port's chat mirror off (`chatlog <port> off`, `chatlog off`) may
  not survive a restart - read from the code, not tried.
- The clean-up of a leftover Nerf patch file in `MatchFolder` stays until the
  live server's match folders are known to be clean.
- 43 methods nobody calls, and a few doubles (`Invites.onlinePlayer` beside
  `Teams.onlinePlayer`; three members of `MatchHistory` beside `PlayerDb`'s).
- The `chatlog` entry in `commands/Console` does work that belongs in
  `discord/chatlog`; `Referee.install` registers nothing; `RoundEnd.matchServer`
  and `Elimination.inMatch` are two switches for one fact.
- The files under 100 lines that `./check.sh` hints at: each is a topic of its
  own.
- The nine tests are to be thinned out: keep what a player or an admin would
  notice.
- The workflow builds with its own Gradle and only on `push`; `./gradlew jar`
  and `pull_request:` are to come.
- The three role files in `.claude/agents/` are still written for moving code,
  not for building something new.

## Pull request #38

"Build checkpoints" was written against the old tree and has to be adapted to
this one. Not part of this pull request.
````

### Afterwards

Not planned here; each starts when the owner says so.

- **Pull request 38** ("Build checkpoints", from a fork, open): who
  adapts it to the new tree is decided after the merge.
- **The cleanup list** at the end of this plan, gone through with the
  owner: the tests, the workflow (`./gradlew jar`, `pull_request:`), the
  stale branches, `.claude/settings.json`, the clutter on his machine.
- **The open points** 3, 4, 5 and 7, and "Left as it is, on purpose" of
  step 5. All of them are in the pull request's text.
- **The role files** for work after a restructure.
- **A `.github` repository** for the organization's profile page.

## Target tree

Written by the Chef in step 1, brought up to date for step 1b and for the
plans of steps 4c to 4f. After step 1b: 115 files, 70 of them loose at the
top. At the end: 101 files in 14 folders, two files at the top.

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
      Referee           roster, the mode's rules for the round, joins and leaves, victory, surrender, no contest, result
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
    RoundTime           which round it is, whether it runs, the round clock and /time
    Attrition           units die far from an owned core and on a capture
    ExtinctionWave      the late-game wave that eats the map
    FullAssault         /fullassault
    Rules               the game rules set every round, and console corecap

  map/                  generating the hex map
    MapGenerator        one generation, pass by pass, and the sync to clients
    Layout              the hex grid, which hexes are filled, and wall, passage or open between neighbours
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

**4d the two generators.** Planned piece by piece in "Step 4d - the
generators"; that section wins where the outline below is shorter, and it
corrects the outline in the place marked.

| Old file | Topic | Goes to |
|---|---|---|
| `map/EvictTerrainGenerator` (1510) | the hex grid, which hexes are filled, what stands between two neighbours, the repair that keeps every hex reachable, where the hexes sit on a world | new `map/Layout` |
| | the layout turned into tiles: zones, wall templates, doorways | new `map/Walls` |
| | the run itself: size check, tiles written, cores placed, sync to clients | stays (`MapGenerator` in step 5) |
| | the hex list handed to the round | *Corrected:* `map/Layout`, not the run: its three methods read the layout's records piece by piece and move unchanged only there |
| `map/ResourceGenerator` (990) | water and tar patches | new `map/Liquids` |
| | ore fields and the per-hex guarantee | new `map/Ores` |
| | the order of the passes, the shared noise and patch growth, the count | stays (`Resources` in step 5) |

- Risky: **the random-number sequence.** One generator made from the seed
  is handed from the filled hexes to the edge types to the repair, and
  never leaves `Layout`; a second one runs through water, tar and the
  guarantee, with the six ores between. Two hash sets are walked while
  drawing - the filled hexes and the `Edge` records - so `Cell` and `Edge`
  must stay records with the same components in the same order.
- Found while planning: a record's hash comes from its components alone, so
  moving the records changes no order. Neither generator keeps anything
  from one generation to the next. No caller changes. The server check of
  one seed on a square world with all four wall chances at 25 would have
  missed a swap of width and height, of two wall chances, a slip in the
  hex list and in the counters: the map check of step 4d covers them.
  `tests/config-file/Probe.java` names the class that holds the four wall
  chances and follows them to `Layout`.

**4e `round/TeamManager` (2071) with `CoreCapture` (530) and `InviteManager` (478).**
Planned piece by piece in "Step 4e - TeamManager"; that section wins where
the outline below is shorter, and it corrects the outline in the places
marked.

| Topic in `TeamManager` | Goes to |
|---|---|
| who is on which team: join, reconnect, teammates, spectators and locked accounts, leader, team names, status lines; the start hex and the team number (with `TeamColors`) | stays (`Teams` in step 5) |
| the hex list, who owns a hex, which hex a core or a unit is in, nearest enemy core | `round/HexGrid` (`Hexes` in step 5). *Corrected:* also the most hexes each team has held |
| a team is out: by its last core, by surrender, by Extinction; who claims its players | new `round/Elimination` |
| victory, the early end, and from the plugin the hub's round-end report | `round/RoundEnd`. *Corrected:* the report is the plugin's and moves in 4f |
| the round clock and its pauses | `round/RoundTime`. *Corrected:* also the round number and whether a round is running: only an object that needs nobody can be handed to every owner |
| a Fallen player or a spectator joins a team | `round/InviteManager` (`Invites` in step 5) |
| the "this core change is ours, not a capture" switch | `round/CoreCapture`. *Corrected:* the plugin builds it, no longer `TeamManager` |

- *Corrected:* two commits, not one - first the two owners that need
  nobody (`HexGrid`, `RoundTime`), then the four that call each other in a
  circle.
- Found while planning: the circle cannot be built by constructors alone;
  five references are set once in `bootstrap()`, where `setInviteManager`
  stands today. `RoundTime.logStatus()` goes: console `round` makes its
  two calls. No test builds or reaches into any of these classes. A round
  can be played by script on a real server, so the cut gets a proof of
  its own (`tests/round/`).

- Risky: one object's state (about thirty maps, lists and flags) gets
  several owners that must all look at the same data. The team random
  generator: start hex first, then team number, from one generator. The
  order inside `beginRound`. The capture switch around claiming, surrender
  and Extinction. The order elimination, claimant, invites, chat message.
  The victory sentence written before the victory handler runs. The six
  match-server switches the plugin sets, some at start-up and some at
  `PlayEvent`. `CoreCapture`'s delayed steps, guarded by the round number.

**4f `EvictMapPlugin` (1025 lines after 4e), last.** Planned piece by
piece in "Step 4f - EvictMapPlugin"; that section wins where the outline
below is shorter, and it corrects the outline in the places marked. Before
it comes step 4f-0, a check and no code of the plugin.

| Leaves the plugin | Goes to |
|---|---|
| the match-server rules for teams, freeing a knocked-out team, the spectator's welcome | `matches/worker/Referee` |
| the scan that gives connected players a team | `round/TeamManager` (`Teams` in step 5). *Corrected:* its two "leave this one out" tests stay in the plugin and are handed over: each is a role test in front of a question to the lock or the referee |
| round victory on the hub and the round-end report | `round/RoundEnd`. *Corrected:* the switch "referee or hub" stays in the plugin, beside the one for a ban |
| the core-change detector (two tile events and their map) | `round/CoreCapture` |
| the player count the server list shows | `server/Metrics` |
| rebuilding the world indexes after generation | `map/EvictTerrainGenerator` (`MapGenerator` in step 5). *Corrected:* the call stays a line of the plugin's new-round list |

- Stays: the fields, `init` as the start-up order and the list of events,
  the two command registrations, the new-round list of `beginRound` calls,
  the hub-or-match-server switch for a ban, `guarded`. *Corrected:* also
  the switch for a victory and the two tests of the scan - every place
  where the role is decided stays where it is. About 710 lines.
- Found while planning: nothing a moved piece needs has to be built
  earlier or set in `bootstrap()` - it comes as an argument of the one
  call, or through the constructor as `this::seedBan` does today. Orders
  1 to 4 of the plan can be read off a booted server, so the server check
  gets an addition (step 4f-0); the order inside a tick cannot, and a text
  comparison prints it instead.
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
  in `WorkerFolder.launch`. (The one after `if (duelWorker) {` in the
  plugin's `PlayEvent` handler goes with step 4f.)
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
- **From the Reviewer of step 4b** (the Chef agrees with all of it):
  `Config` says in its comments how the two halves differ, not why they
  are not one - one write for all keys would change the file on disk after
  a bad value. That reason stands only in this plan, which is deleted: one
  comment line over the strict half, pointing at `docs/GAMEPLAY.md` (see
  step 6). The ore keys are put together from `OreKind`, so a search for
  `ore.copper.scale` finds nothing: the comment over `OreKind` gets the
  shape of the key, `ore.<kind>.<scale|threshold|octaves|falloff>`.
  `tests/config-file/cases/bad-first-half.properties` ends lines 7 and 8 in
  spaces on purpose; an editor that trims line ends empties the case and
  the check still passes. Until the folder goes, a step that shows this
  file as changed has a defect. `Probe.java` shows `rules.bannedBlocks`
  only through the summary line and the written file: enough.
- **From step 4d:** `Layout.startHexSlots` and `filledHexSlots` are handed
  the layout's own fields back as arguments; `neighbors` stands beside
  `neighbourSlots`; the class comments of `EvictTerrainGenerator` and
  `ResourceGenerator` describe what they held before the cut and are
  written anew with the new names; banners (`// ----`) and comment blocks
  moved as they were. Twins that are not joined in a step called "names":
  `Point` beside two `TilePoint`s, two `squaredDistance`, two
  `OUTER_RADIUS` lines, `growFloorPatch` beside `growOrePatch`. Unused:
  `first` and `last` in the thin-wall template; an ore's richness is
  multiplied by 0. Removing any of it touches generation code: a change of
  its own, checked by the map list, if the owner wants it.
  `restructure/maps.ps1` and its list go when `restructure/` goes.
- **From the Reviewer of step 4d** (the Chef agrees with all of it).
  *Comments that now mislead:* `EvictTerrainGenerator.java:24-28` ("owns
  geometry, wall templates, resources" - it owns none of them now);
  `Liquids.java:70-72` (the banner "Global noise generation" above the
  bounded water patches); `Ores.java:104-120` (`generateOreNoise`, the
  main pass, has no banner and reads as part of "Tiny fairness
  corrections"); `ResourceGenerator.java:31-37` ("Independent seed stream"
  above `DIRECTIONS_8`) and `:95-97` ("fallback patch growth" above helpers
  water and tar use too); `Layout.java:421` ("the normal 25/25/25/25
  probabilities" - they are settings). Neither old file starts with a
  sentence. *A tie-break that never runs:* in `Walls` no tile is ever
  claimed by two edges, for any seed, setting or world size - an edge
  claims only tiles within 2.81 of its wall line and within 39 of a
  centre, and two wall lines meet only at a corner 42.7 from each centre.
  So `ownerByTile.get(tile)` is always empty, the comparator decides
  nothing, and the sort of the edges only sets an order nobody walks; two
  jars with a wrong comparator built the same maps. Step 5 says so in one
  comment line; taking it out is a change of generation code, a step of
  its own if the owner wants it. *What the map list does not see,* for
  whoever changes these lines later: the order "resources, cores,
  darkness" in the run; `recomputeStaticDarkness()` left out; the richness
  lines of `ResourceGenerator`; `a` and `b` exchanged in both lines of a
  pair in `Walls`; several `tile == null` tests. In step 4d all of it was
  unchanged or token-checked text.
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
- **From step 4e:** comments that describe the old shape - the class
  comments of `TeamManager` (capture, elimination and victory are listed
  as its own), `CoreCapture` ("only asks TeamManager ...", "TeamManager
  calls back ..."), `HexGrid`, `HexSlot` and `HexGeometry`; line 201 of
  `ExtinctionWave` ("TeamManager skips extinct slots"); the comment over
  `filledHexSlots` in `map/Layout` (`{@code TeamManager.locationHexes}`).
  Names: `isRoundActiveForSystems`, `announceEliminationIfNeeded`, the
  `duel...` switches now on three classes, `startRound` beside
  `beginRound` in `RoundTime`, `RoundTime` itself for what is now the
  round's number, running flag and clock. Not names, and not done under
  that heading: a method on the owner for each write that comes from a
  neighbour file (`Teams`' player map, `Elimination`'s claims,
  `RoundTime`'s two flags, `CoreCapture`'s switch); the two methods of
  `HexGrid` nobody calls; `RoundEnd.duelWorker` beside
  `Elimination.duelMode`. Each changes round code and is checked by the
  round proof, so `tests/round/` should stay until they are done or
  dropped; it goes with `restructure/` at the latest.
- **From the Reviewer of step 4e-2** (line numbers of the commit of
  4e-2; the Chef checked each). *Comments that name what has left the
  file:* the class comment of `TeamManager` (lines 29-54) lists capture,
  elimination, victory and the round reset as implemented there - all
  four are elsewhere now. The class comment of `CoreCapture`, lines
  41-45: "This class only asks TeamManager for shared round/team state
  (slots, victory, elimination)" - the slots are `HexGrid`'s, victory is
  `RoundEnd`'s, elimination `Elimination`'s - and "TeamManager calls back
  for ..." - `placeCore` and `explodeCore` are called by `Elimination`
  now, only `clearBuildingsInHex` still by `TeamManager`. So line 318 of
  `CoreCapture` ("... and by TeamManager when a new personal team is
  dropped onto a Fallen hex") is still true and only follows the rename.
  `ExtinctionWave.java:209` ("TeamManager skips extinct slots when
  counting": `HexGrid` leaves them out of its counts,
  `RoundEnd.singleSurvivingOwnerTeamId` out of the victory check; the
  bullet above says line 201, it is 209). `HexGrid.java:351-354` ("Owned
  jointly by TeamManager (assignment, victory) ... instead of nested in
  TeamManager") and `:384` ("keeps this math out of TeamManager").
  `map/Layout.java:137` (`{@code TeamManager.locationHexes}`, a field of
  `HexGrid`). *No first sentence:* `TeamManager`, `CoreCapture`,
  `InviteManager`, `HexGrid` and `StartLoadout` begin with `package`.
  *Imports of the file's own folder, which do nothing:* `TeamManager`
  (`StartLoadout`, `HexGrid`); `RoundEnd`, `ExtinctionWave` and `Rules`
  (`TeamManager`); `ExtinctionWave` and `CoreCapture` (`HexGrid`);
  `CoreCapture` (`Attrition`). *A twin:* `InviteManager` has a private
  `onlinePlayer(String)` (line 515), word for word
  `TeamManager.onlinePlayer` (651); seen in 4e-2 and left alone. Making
  them one touches round code: not a name, and checked by the round proof
  if it is done.
- **For whoever compares two jars byte for byte** (Reviewer of 4e-2):
  `git checkout-index` writes CRLF on this machine - and so does `git
  archive`, the Chef found -, while some files of the working tree have
  LF (`round/CoreCapture.java`); the line ends change one name the
  compiler makes up for debugging in `CoreCapture.class` and nothing
  else. Gradle does not build again when only line ends changed:
  `./gradlew clean` first.
- **From step 4f.** *Names:* `assignConnectedPlayersAndRecordStats` (it
  notes first joins; "stats" is an older word),
  `scheduleConnectedPlayerAssignmentScan`, `freeEliminatedDuelTeam`,
  `prechanged`, `scanSpectator` and `scanLocked`, `handleRoundVictory` in
  `RoundEnd` beside `handleVictory` in the plugin and in `Referee`,
  `welcomeSpectator` beside `announceSpectator`. *Comments:* the line over
  `ADVERTISED_COUNT_REFRESH_MILLIS` in `Metrics` describes another poll;
  the paragraph over `refreshAdvertisedPlayerCount` is a "why" for
  `docs/GAMEPLAY.md` with a pointer; the plugin's first line ("Plugin
  lifecycle and direct event wiring"); the first line of `Referee`, which
  does not name the mode's rules; the comments in the plugin's field
  block, written when it held the code they describe. *Not names, and not
  done under that heading:* the victory switch inside `RoundEnd`, without
  `victoryHandler` and the plugin's method; the rebuild of the world
  indexes as the generator's last pass; one greeting for a spectator in
  place of two; `assignConnectedPlayers` with one argument, which nobody
  calls. The first changes round code and is checked by the round proof.
  The addition to the server check names parts and classes: a rename
  changes its lines in those names, and the plan of step 5 lists them.

**Collected for step 6 (docs).**

- **Handed in by step 5d - rules of the game that stood only in comments and that
  `docs/GAMEPLAY.md` lacks** (the Reviewer of 5d found the list complete):
  1. Start hexes are chosen with two whole hexes between two starts (grid distance
     3); a match FFA uses 2.
  2. A start hex protected by the map edge or a filled wall hex is preferred.
  3. Reconnecting during the same round returns the player to the same team.
  4. When no safe start hex is left, the player stays on Fallen and can still play
     there.
  5. A captured core comes as a Core Shard; the capture neither adds nor clears
     items, because a team's cores share one inventory.
  6. Fallen can win only after at least one personal start core was assigned.
  7. An unclaimed Fallen player may have requests open with several teams at once.
  8. A request disappears when its sender disconnects.
  9. A claim persists through reconnects for the current round.
  10. Every normal hex gets at least three tiles of each ore, counted within 32
      tiles of the hex center; a missing ore gets one patch of 3 to 5 tiles at the
      hex's best noise spot for that ore.
  11. A tile carries one ore; where two fields meet, the later one in the order
      copper, lead, coal, titanium, thorium, scrap takes the tile.
  Rules 7 to 9 belong under "Commands": `round/Invites.java` line 18 points there
  for the rules of `/invite`.
- **Pointers from comments that the spec must honour** (Reviewer of 5d): `Config.java`
  line 76 points at "Properties-only settings" for why the file has two halves;
  `matches/MatchFolder.java` line 49 points at "Matches" for the stale-jar rule;
  `matches/worker/StartGate.java` line 16 points at "Matches" for the camera at the
  map origin. None of the three is in the spec yet.
- **A text that is untrue, outside the docs:** the template string in
  `shared/Secrets.java` lines 41-42 says "the address of every join is looked up";
  since 1.15.16 only new and locked accounts are. It is a string that ends up in a
  file on the server, so changing it is a behaviour change and the owner's to order.

- **From the Reviewer of step 5b:** `docs/GAMEPLAY.md` lines 46, 60, 84, 93,
  98, 131, 165 and 190 still carry seven old class names. The row of step
  5's table "What depends on a name at run time" that says the plugin
  declares no exception class is wrong: it declares two, `CommandError`
  (`commands/Commands.java`) and the private `SetupException`
  (`discord/chatlog/ChatLogSetup.java`); no effect, only `getMessage()` is
  used. The two-name lookups in `tests/round/drive.js`,
  `tests/data-file/Drive.java` and `restructure/smoke.ps1` go when
  `restructure/` goes.

- **`README.md`, from the owner (2026-11-29):** short - what the plugin is, the
  Discord link `https://discord.gg/ytT9caGCjj` and the server address
  `extinction.servegame.com`. No setup rules, no command list.

- `docs/GAMEPLAY.md`, "Player data": its first sentence says what
  `MatchHistory` owns "(move-only, 1.15.25)". After step 4c it also records
  every result; the section names no other class and stays true.

- `docs/GAMEPLAY.md` names `TeamManager` for what step 4e moved (checked
  after 4e-2): line 46, the `/over` paragraph,
  `TeamManager.eligibleEarlyEndTeam()` - it is `RoundEnd`'s; line 93,
  Extinction, "How a round ends", `TeamManager.finishExtinction` - it is
  `RoundEnd`'s - and "`TeamManager` skips extinct slots": the ownership
  counts are `HexGrid`'s, the victory check that passes over extinct
  hexes is `RoundEnd`'s (`singleSurvivingOwnerTeamId`).
  `TeamManager.assignLocked` and `releaseLocked` (the lock, "At the door")
  stay true until the rename.
- `docs/GAMEPLAY.md` still names paths from before step 2:
  `src/Extinction/BannedWords.java` (line 143), `core/util/MessageIdFilter`
  (173 and 197), `core/io/EnvFile` and `core/io/Secrets` (180). It also
  names classes step 5 renames (`WorkerFolder`, `WorkerReports`,
  `DiscordGuildSetup`, ...): step 6 follows the names step 5 ends with.
- `docs/GAMEPLAY.md`, "Properties-only settings": after step 4b every key
  is a field of `Config`, the text says so for some of them only. It does
  not say what a bad value does - the default for that key in one half of
  the file, the end of the load in the other (step 4b, "Two halves") - nor
  why the two halves are not one: one write for all keys would change the
  file on disk after a bad value (open point 7). This plan is deleted
  before the merge; the paragraph is the only place the reason survives.
  Its line on `rules.unitBuildSpeedMultiplier` says the value applies;
  nothing reads it (open point 3).
- `docs/GAMEPLAY.md`, map generation: what makes a seed give the same map
  is written nowhere but in step 4d of this plan. One short paragraph: one
  random generator for the layout and a second for the resources, each made
  from the seed and drawn from in a fixed order; two hash sets whose order
  is part of the result, which is why `Cell` and `Edge` keep their
  components; the settings that change a map (walls, water, ores); and
  that another world size moves the grid across the noise - the same
  hexes and walls, other ore and water. The comment over the two records
  in `map/Layout` points there.
- `CLAUDE.md`, the owner's session, not the Coder: it says there is no
  system Java and names a bundled JDK 21; in fact a system JDK 17 is
  installed and the bundled one is 25. It names `WorkerFolder.refreshJars()`
  and `EvictMapPlugin`. The Pure sentence is open point 6.

From the plan of step 5 (2026-11-29). The owner asked for a full pass
over `docs/CODE_RULES.md` and `CLAUDE.md` in step 6, once the names are
final; these are the places where a rule and the tree after step 5 part:

- `CLAUDE.md` lines 9 and 56 get their two new names in the commit of 5b
  (`ExtinctionPlugin`, `MatchFolder.refreshJars()`); the rest of the file
  is step 6.
- `docs/GAMEPLAY.md` lines 46, 60, 84, 93, 98, 131, 165 and 190 name
  classes 5b renames: `TeamManager` (`Teams`; but see the bullet above
  for what is `RoundEnd`'s and `Hexes`' now), `Matchmaking` (`PlayMenu`),
  `WorkerFolder` and `WorkerReports` (`MatchFolder`, `MatchReports`),
  `HexGrid.HEX_RADIUS` (`Hexes.HEX_RADIUS`), `DiscordModeration`
  (`DiscordCommands`), `DiscordGuildSetup` (`ChatLogSetup`).
- Rule 1 and rule 2 of `docs/CODE_RULES.md` hold after 5b: two files at
  the top, 14 folders, no file called `*Manager`, `*Helper` or `*Util`;
  rule 2's example `Teams` exists from 5b on.
- Rule 3 against the tree: the `chatlog` entry of `commands/Console`
  does work that is not a command's text (its `setup` arm, the port
  range) and five methods stand under `register`; `matches/worker/MatchChat`
  registers `/t` itself on a match server; and "a value set once lives in
  the properties file, without a command" stands against console
  `discordstatus <url>`, `banlog <webhook-url>` and `chatlog hub <id>`.
- Rule 4 against the tree: "a new setting is one new field - no getter,
  no setter" holds for one half of `Config`. The other half has a
  checker per group (`setWallPercentages`, `setOreSettings`, ...), the
  four `compact...Settings()`, three chat-mirror methods, and its own
  read and write (open point 7).
- Rule 5 against the tree: a part is switched on by `install()` (twelve
  calls), by `start()` (`playerDb`, `banLog`, `discordStatus`, `vpnScan`,
  `chatLogReporter`, `discordCommands`), by `installChatFilter()`
  (`chatLogCapture`, `matchChat`) or by `load()` (`Config`, `adminSync`);
  `Referee.install` registers nothing with the game; and `bootstrap()`
  introduces six parts of the round to each other by setters, which the
  rule does not mention.
- Rule 6 holds after 5d but for the comments its hand-in lists. What 5d
  cut from a comment and `docs/GAMEPLAY.md` does not have is added below
  this line by the Chef at the sign-off of 5d.
- "Sizes worth a second look": after step 5 `check.sh` still hints at
  eleven files under 100 lines (`commands/Admin`, `discord/DiscordJson`,
  `map/Seeds`, `matches/MatchSlot`, `matches/worker/MatchChat`,
  `moderation/BannedWords`, `round/FullAssault`, `server/Js`,
  `server/Metrics`, `shared/PluginLog`, `shared/PropertiesFile`). Hints,
  not rules; whether the text of the rule should say what is done with
  them is the owner's.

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

## The owner's decisions for steps 6 and 7

Given on 2026-11-29. They bind the Chef's plans for those steps.

**Step 6, docs**

- The working conventions go into `CLAUDE.md`, so that every session and every
  contributor sees them: one commit per task, no `Co-Authored-By` line,
  everything outside the chat with the owner in English, and - from the merge
  of the restructure on - a change is a branch and a pull request, not a
  commit on `main`.
- The roles (Chef, Coder, Reviewer) are for everything beyond a small fix; a
  small fix is made directly.
- A short `CONTRIBUTING.md` for the people who contribute: fork, pull
  request, how to build, where the rules are. **The owner reads it before it
  is committed.** The same holds for the new `CLAUDE.md`: he gets a
  before/after list in plain words first.
- `CLAUDE.md`'s server notes are wrong where they say the owner types
  `config port <n>` and `host evict-map pvp`: on his server hosting happens by
  itself through a start-up command in the server's config, and the port is
  the default. Write what the code can confirm and no more.
- The `README.md` stays short: what it is, the Discord link
  `https://discord.gg/ytT9caGCjj`, the server address
  `extinction.servegame.com`. The repo is
  `https://github.com/Extinction-Community/Extinction`.
- A pass over `docs/CODE_RULES.md` against the tree as it is after step 5; he
  said many rules are outdated.

**Step 6b, the owner's answers of 2026-11-29 to "For the owner, before 6b"**

- Credits: none in `README.md`; the three owners are named in `LICENSE` only.
- `LICENSE` changes: using the plugin (running it on a server of one's own)
  needs his permission; reading, forking and changing the code to contribute
  does not. "Evict is run by ..." becomes "Extinction is run by ...". The new
  wording is agreed with him in the chat before it is placed.
- `CONTRIBUTING.md` is rewritten after the model of Fish-Community's file -
  "What kind of change do you want to make?", a small change through the
  GitHub website, a bigger change by fork and clone - but shorter and aimed at
  the pull request. The wording is agreed with him in the chat; the text in
  "6b - `CONTRIBUTING.md`, the whole text" above is superseded by it.
- The size hints: "then the check is wrong or the files are wrong". A hint
  nobody acts on is not acceptable to him. To settle before 6b is committed:
  either the hint for small files leaves `check.sh` and the rules, or the
  hinted files are joined to a neighbour.
- He wants a talk at the very end, after everything else: what is wrong with
  the code, what could be better, what should be new, what was planned or
  built badly. The material is in this plan (the open points, the old bugs
  left on purpose, the "cannot see" lists, the Reviewers' notes) and must be
  taken out of it before step 7c deletes `restructure/`.

**Who merges - changed by the owner on 2026-11-29, after 6b was committed:**
not he alone. The owners merge - the three the `LICENSE` names.
`CONTRIBUTING.md`, `CLAUDE.md` and `docs/CODE_RULES.md` say "only the owners
merge". Where this plan still says "only the owner merges" or "only he
merges" (step 7d, the pull request's text), read "the owners".

**Step 7, the end**

- The version becomes **1.16.0** (`plugin.json` and the start-up line).
- Order: the jar is built here (`./gradlew jar`); **the owner tests it on the
  server with a game account first**; only then the branch is pushed and a
  pull request is opened. Its commits are kept as they are, one per step, not
  squashed into one. GitHub builds it; only the owner merges into `main`.
- No rule on `main` for now.

**After the merge**

- Pull request 38 ("Build checkpoints"): who adapts it to the new tree is
  decided then.
- The cleanup list below: yes, gone through together with the owner then.
- A `.github` profile repo for the organization: yes, after everything else.

## Step 7b - what the owner's test said

2026-11-29, the jar `build/final/EvictMapGenerator.jar` (1.16.0, SHA-256
`0560aefd...6443`) on his **local** server, which has no Discord set up:

- Passed: start-up (`Loaded. Code revision 1.16.0.`, hosting by itself, a
  round generated); console `oregen`, `matchstatus`; joining, team and start
  hex, chat, `/help`, `/time`, `/info`, `/top`, `/history`; `oregen gen` with
  a player connected; the capture of a Fallen core; `corecap 1`; `/play`
  Training on a match server, `/restart` there, `/die` and the way back;
  `round time 5395` through the Extinction to the next round; `restart now`.
- Left out by him for now: the Fallen player's `/invite` into a team (two
  players).
- Not possible locally, still to be seen on the real server: everything in
  Discord - the chat mirror, the status message, the match channels' start
  and end entries, `/ban` and `/unban` with the ban log, the round-end entry.

The same jar on the **real** server (Linux, started 2026-11-29 19:39 UTC),
from the console log he sent: `Loaded. Code revision 1.16.0.` with no error;
the stored data is read as before (114 locked accounts, 27 remembered
addresses, the settings file, `config/evict-players.db`); `Discord ban log is
on`, `Discord status reporting is on (editing message ...)`, `Discord chat
log is on (11 channel(s))`, `Discord commands /ban, /unban, /free, /mute and
/unmute registered`, `Discord command bot connected`; the server hosts by
itself and a round is generated.

Then, played by him on the real server: the join line and chat in `#hub`, the
status message, a match's start and end entries, `/ban` and `/unban` through
Discord with the ban log, the round-end entry, the word filter - **all
passed**. Not tried: Discord `/unmute` and `/free`, a 1v1 between two players,
`/spectate`, `/invite` into a team.

**One finding, an old fault, not of the restructure:** Discord `/mute <uuid>`
answers `A valid player UUID is required.` for a real player. `Mutes.uuid()`
(`moderation/Mutes.java`) accepts only a value that decodes to 8 bytes; a
player's UUID on the server is 16 bytes (the game reads 16 in
`Packets.ConnectPacket.read` and encodes them, 24 characters ending in `==`).
The line is the same on `main`: it came with commit 1d899ee of 2026-10-19,
"Add persistent mutes, warnings and admin moderation info", which is version
1.15.32 - Discord `/mute` and `/unmute` have rejected every real UUID since
they exist. `tests/MutesTest.java` uses made-up UUIDs of 8 bytes
(`AAAAAAAAAAA=`), so the test passes. Muting in the game and at the console by
name is not affected (an online player and an already muted one are matched
before the check). By the rule of 7b an old fault does not stop the test. The
fix is one number and a test with a real-length UUID; it changes behaviour, so
it is not part of the restructure - a pull request of its own after the merge,
unless the owner wants it first.

## Collected for the owner's final talk

He asked for a talk at the very end: what is wrong with the code, what could
be better, what should be new, what was planned or built badly. Notes from
the Reviewers of steps 6a and 6b that no step acts on (the earlier ones are in
"Target tree", the open points, and each step's "Left as it is"):

- `docs/GAMEPLAY.md` as committed differs from the texts of "Step 6a" above in
  six sentences: the Reviewer of 6a found them saying more than the code does
  (true/false keys, Fallen's win, the ore guarantee, "no console command",
  the second half's groups, what a Fallen player may do). The file is right.
- A mistyped true/false value in the settings file (`ture`, `on`, empty)
  switches the word filter, the VPN scan or the VPN lock off, silently, and
  writes `false` back.
- `Config` still reads older key spellings the spec does not list: three for
  attrition, five for water. A bad value in an old `water.*` key ends the
  load of the second half even when the current key is present.
- The ore guarantee is an aim, not a promise: a repair patch can take another
  ore's tiles and nothing is counted again. No ore lies within 4 tiles of a
  hex center.
- `MatchFolder.refreshJars`: a failed copy is only logged and the old server
  jar stays; the comment there promises a refresh at the next spawn that the
  code does not make.
- Sandbox has no start gate, though the spec says all modes run one.
- A match server opens the hub's player database with an ordinary connection,
  not a read-only one; that it never writes rests on guards in the code.
- A pull request from a fork gets no build (`build.yml` runs on `push` only),
  and `CONTRIBUTING.md` now invites exactly such pull requests.
- Nothing says who raises the version or when; two pull requests that both
  raise it collide.
- `docs/CODE_RULES.md`, "Who does what", and `CLAUDE.md` speak of roles and
  "the session the owner talks to"; a human contributor, or another
  developer's session, cannot tell what binds them.
- The tests run on Windows only (`javac.exe`, `;` as class-path separator).
- The VPN prefetch listener is wired in the plugin file although it serves one
  feature (rule 5).
- The role files in `.claude/agents/` are written for a restructure
  ("Behaviour never changes", "Move text unchanged").
- Discord `/mute` and `/unmute` reject every real player UUID (8 bytes
  demanded, 16 real) - see "Step 7b - what the owner's test said". The test
  for it uses UUIDs no player has.
- The owner missed a console command during his test (2026-11-29): the match
  servers' address, first port, count and map. It was `evictduelserver [ip]
  [basePort] [maxWorkers] [map]` and went on 2026-09-19 (commit fbf021f,
  1.13.2), when the console commands were renamed and 29 became 16: with it
  went the commands for attrition, build speed, walls and water, all of them
  file-only settings since. This restructure did not remove it; `main` did not
  have it. Whether it comes back is his to decide after the merge.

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
6. **A home on GitHub, after the model of the Fish-Community organization.**
   Done by the owner on 2026-11-29: the repo is
   `https://github.com/Extinction-Community/Extinction` (moved from his
   personal account and renamed; the old addresses redirect; `origin` points
   at the new one). The plugin stays one repo. Several people write code now:
   after the restructure is merged, a change is a branch and a pull request,
   not a commit on `main`. Pull request 38 ("Build checkpoints", from a fork)
   is open and is adapted after the restructure. The workflow builds on
   `push` only; `pull_request:` has to be added (with point 2). Open, only if he asks: a
   `.github` repo for the organization's profile page (what Extinction is,
   Discord link, server address), a website repo later. No backend repo - the
   hub is the single database writer.
