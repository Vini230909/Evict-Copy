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
  `main`; only the owner merges.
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
