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

GitHub builds it. It is read before it is merged, and only the owners merge.
One pull request is one change. Everything in English: code, comments, commit
messages.
