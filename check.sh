#!/usr/bin/env bash
# Looks the code over against docs/CODE_RULES.md.
#
# RED only for what breaks a deploy: the version in plugin.json and the server's startup line must match.
# Everything else is a hint - a size worth a second look, never a failure.

set -u
cd "$(dirname "$0")"

ROOT=src/Extinction
BIG=1000      # a file this long probably holds two topics
SMALL=100     # a file this short is probably part of its neighbour
FULL=12       # a folder this full is probably two features
RED=0

echo "Version:"
version=$(grep -oE '"version"[[:space:]]*:[[:space:]]*"[^"]+"' plugin.json | grep -oE '[0-9]+(\.[0-9]+)+')
if grep -rq "Code revision $version\." "$ROOT"; then
    echo "  ok    $version in plugin.json and in the startup line"
else
    echo "  RED   plugin.json says $version, the startup line in the plugin says something else"
    RED=1
fi

echo "Hints (worth a second look, not errors):"
HINTS=0
hint() { echo "  hint  $1"; HINTS=$((HINTS + 1)); }

while read -r file; do
    count=$(wc -l < "$file" | tr -d '[:space:]')
    [ "$count" -gt "$BIG" ] && hint "$file has $count lines - two topics?"
    [ "$count" -lt "$SMALL" ] && hint "$file has $count lines - part of a neighbour?"
done < <(find "$ROOT" -name '*.java' | sort)

while read -r dir; do
    count=$(find "$dir" -maxdepth 1 -name '*.java' | wc -l | tr -d '[:space:]')
    if [ "$dir" = "$ROOT" ]; then
        [ "$count" -gt 2 ] && hint "$dir holds $count files - only the plugin file and Config belong at the top"
    else
        [ "$count" -gt "$FULL" ] && hint "$dir holds $count files - two features, or files that belong together?"
    fi
done < <(find "$ROOT" -type d | sort)

[ "$HINTS" -eq 0 ] && echo "  none"

echo
echo "Files: $(find "$ROOT" -name '*.java' | wc -l | tr -d '[:space:]') in $(find "$ROOT" -mindepth 1 -type d | wc -l | tr -d '[:space:]') folders. Hints: $HINTS."
if [ "$RED" -eq 0 ]; then echo "GREEN"; exit 0; else echo "RED"; exit 1; fi
