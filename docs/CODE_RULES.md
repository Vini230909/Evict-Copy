# Code rules

How the code is shaped. Read it whole before touching code.

These are recommendations, judged by a reviewer — not limits enforced by a
script. One thing is hard: the plugin must build. Everything else is a
judgement about one question: *can a person who opens this folder for the
first time find where something happens, and read it?*

## The shape

1. **A folder is a feature.** `src/Extinction/` itself holds only the plugin
   file and `Config`. Everything else lives in a folder named after something
   a player or an admin would recognise — `bans`, `matches`, `round`,
   `discord`. A feature with parts of its own may have folders inside it.
   What several features use lives in `shared`.

2. **A file is a topic.** It is named after the thing it contains (`Bans`,
   `Teams`, `Leaderboard`), never after a role (`*Manager`, `*Helper`,
   `*Util`). Split a file when it holds two topics, not because it is long.
   Small helper types live in the file that uses them, not in a file of
   their own.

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

4. **One config.** Every setting is a field of `Config`, which reads and
   writes the properties file. A new setting is one new field and its line
   in `load()` and in `save()` — no getter, no setter, no command. The map's
   settings (walls, water, ores) and the chat mirror's channels are an older
   half of the same file, read, checked and written as groups. They stay as
   they are, and a new setting does not copy them.

5. **Start-up is one readable list.** The plugin file builds the features and
   switches them on, in order. A feature registers its own events, chat
   filters and packet handlers itself, in the method the plugin file calls
   for it: `install()`, or `start()` when it also reads what it stored or
   opens a connection. An event that belongs to no single feature, or whose
   place among the other listeners matters, is wired in the plugin file,
   with the call it makes. Features that need each other in a circle are
   introduced to each other there as well. No class whose job is to hold
   other classes, none that only forwards.

6. **Comments are short.** A file starts with one sentence saying what it
   contains. A comment inside code says what the thing is or *why* it is so,
   in a line or two — three at most. It does not tell the story of the bug
   that led there, explain how the game works inside, or repeat what the code
   says; the story of a fix belongs in the commit message. A rule of the game
   that needs a paragraph goes into `docs/GAMEPLAY.md`, and the comment
   points there.

## Sizes worth a second look

Not limits. `./check.sh` prints them as hints and never fails for them.

- A file over about 1000 lines probably holds two topics.
- A folder with more than about 12 files is probably two features, or has
  files that belong together.

## Changing code

- Behaviour stays unless a behaviour change was asked for: same commands and
  answers, same properties keys, same files on disk, same log lines, same
  order of chat filters and event handlers.
- Moving code is move-only. Moving and improving are two changes.
- New code goes where a reader would look for it first. If no folder fits,
  that is a question for the Chef, not a reason for a new file at the top.
- Build after every change: `./gradlew jar`. Then `./check.sh` and the tests
  (`tests/test-*.ps1`).

## Who does what

A small fix is made without the roles. Everything beyond that runs through
three roles (`.claude/agents/`), started one after another by the session the
owner talks to:

- **Chef** plans a step, decides where code lives, and signs the step off.
  Writes no code.
- **Coder** builds exactly one step and builds the jar.
- **Reviewer** sees only the result: behaviour unchanged, nothing lost, code
  readable. One pass per step.

A change reaches `main` as a pull request. The Reviewer reads it before the
owner merges it, and only the owner merges. GitHub builds the jar on every
push; the owner copies it to the server and plays a round. Only then is a
change really done — no session can verify that part.

This file and `check.sh` change only when the owner asks.
