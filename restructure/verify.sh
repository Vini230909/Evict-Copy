#!/usr/bin/env bash
# One command for every role: build, then the checks that show a step changed nothing.
# Prints one line per check and ends with VERIFIED or NOT VERIFIED.
#
#   restructure/verify.sh           everything (about a quarter of an hour: it boots real servers many times)
#   restructure/verify.sh --quick   build and the text comparison only (for the Coder while working)

set -u
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-$(ls -d ~/.vscode/extensions/redhat.java-*/jre/* 2>/dev/null | head -1)}"
OUT=build/verify
BAD=0
ok()  { echo "  ok    $1"; }
bad() { echo "  FAIL  $1"; BAD=$((BAD + 1)); }
finish() {
    echo
    if [ "$BAD" -eq 0 ]; then echo "VERIFIED"; exit 0; else echo "NOT VERIFIED: $BAD check(s) failed"; exit 1; fi
}

echo "Build:"
mkdir -p "$OUT"
if ./gradlew jar --console=plain > "$OUT/build.log" 2>&1; then
    ok "jar built"
else
    bad "the build failed:"
    grep -E 'error:|warning: \[|FAILED|What went wrong' -A2 "$OUT/build.log" | head -60
    finish
fi

echo "Texts and numbers (every string and number in the code, before and now):"
"$JAVA_HOME/bin/java" restructure/Inventory.java src > "$OUT/inventory-now.txt"
if diff --strip-trailing-cr restructure/inventory-before.txt "$OUT/inventory-now.txt" > "$OUT/inventory.diff"; then
    ok "identical"
else
    bad "different - '<' was there before, '>' is there now (count, then the text):"
    head -40 "$OUT/inventory.diff"
fi

[ "${1:-}" = "--quick" ] && finish

echo "Tests:"
for script in tests/test-*.ps1; do
    if pwsh -NoProfile -File "$script" > "$OUT/$(basename "$script").log" 2>&1; then
        ok "$(basename "$script")"
    else
        bad "$(basename "$script") - see $OUT/$(basename "$script").log"
    fi
done

echo "Real server (boots the hub, lists every command, generates the map from a fixed seed):"
if pwsh -NoProfile -File restructure/smoke.ps1 -Out "$OUT/smoke-now.txt" > "$OUT/smoke.log" 2>&1; then
    if diff --strip-trailing-cr restructure/smoke-before.txt "$OUT/smoke-now.txt" > "$OUT/smoke.diff"; then
        ok "boots; same commands, same map, same start-up order"
    else
        bad "boots, but commands, map or start-up order differ - '<' before, '>' now:"
        head -40 "$OUT/smoke.diff" | cut -c1-220
    fi
else
    bad "the server did not come up cleanly - see $OUT/smoke.log"
    tail -15 "$OUT/smoke.log"
fi

echo "Settings file (the jar from before step 4b and the jar now read and write it alike, eleven cases):"
if pwsh -NoProfile -File tests/config-file/compare.ps1 > "$OUT/config-file.log" 2>&1; then
    ok "identical"
else
    bad "the two jars treat the settings file differently - see $OUT/config-file.log"
    tail -15 "$OUT/config-file.log"
fi

echo "Player database (the jar from before step 4c and the jar now keep it alike, four cases):"
if pwsh -NoProfile -File tests/data-file/compare.ps1 > "$OUT/data-file.log" 2>&1; then
    ok "identical"
else
    bad "the two jars treat the player database differently - see $OUT/data-file.log"
    tail -15 "$OUT/data-file.log"
fi

echo "Maps (36 maps from fixed seeds, six sets of settings, two world sizes, before and now):"
if pwsh -NoProfile -File restructure/maps.ps1 -Out "$OUT/maps-now.txt" > "$OUT/maps.log" 2>&1; then
    if diff --strip-trailing-cr restructure/maps-before.txt "$OUT/maps-now.txt" > "$OUT/maps.diff"; then
        ok "identical"
    else
        bad "a map differs - '<' before, '>' now:"
        head -20 "$OUT/maps.diff" | cut -c1-220
    fi
else
    bad "the map check did not run cleanly - see $OUT/maps.log"
    tail -15 "$OUT/maps.log" | cut -c1-220
fi

echo "Rounds (six scripted rounds on real servers - hub and match servers - the jar from before step 4e and the jar now):"
if pwsh -NoProfile -File tests/round/compare.ps1 > "$OUT/round.log" 2>&1; then
    ok "identical"
else
    bad "a round plays out differently - see $OUT/round.log"
    tail -15 "$OUT/round.log" | cut -c1-220
fi

finish
