#!/usr/bin/env bash
# Compares the compiled code of a commit with the compiled code of the working tree: the proof for a step that
# changes names or comments and nothing a server does. Not a part of verify.sh, because what it must say differs
# from one such step to the next.
#
#   restructure/code.sh [commit]             the class files, byte for byte   (commit: HEAD when left out)
#   restructure/code.sh [commit] --renamed   instruction for instruction, the old side read through restructure/renames.txt
#
# Both sides are compiled with -g:none: no line numbers, no variable names and no file name in a class, so a class
# changes only when its code does. Every line end is made LF first: git writes CRLF into an export on this machine
# while half of the working tree has LF. Exit code 1 when the code differs, 2 when the comparison could not be made.

set -u -o pipefail
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-$(ls -d ~/.vscode/extensions/redhat.java-*/jre/* 2>/dev/null | head -1)}"
COMMIT=HEAD
RENAMED=0
for argument in "$@"; do
    if [ "$argument" = "--renamed" ]; then RENAMED=1; else COMMIT="$argument"; fi
done

# What the plugin is compiled against: the two jars build.gradle names, from the Gradle cache.
CACHE="${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2/files-2.1"
MINDUSTRY=$(find "$CACHE/Anuken/Mindustry/v157.4" -name '*.jar' | head -1)
SQLITE=$(find "$CACHE/org.xerial/sqlite-jdbc/3.46.1.0" -name '*.jar' | head -1)
if [ -z "$MINDUSTRY" ] || [ -z "$SQLITE" ]; then echo "The Mindustry or the sqlite jar is not in the Gradle cache: build once with ./gradlew jar."; exit 2; fi
SEPARATOR=:
if command -v cygpath > /dev/null; then
    # Windows: the compiler takes paths in its own form, with ';' between two.
    MINDUSTRY=$(cygpath -m "$MINDUSTRY"); SQLITE=$(cygpath -m "$SQLITE"); SEPARATOR=';'
fi

OUT=build/code
rm -rf "$OUT"
mkdir -p "$OUT/old" "$OUT/new/src" "$OUT/empty"
git archive "$COMMIT" src | tar -x -C "$OUT/old" || { echo "Could not read src/ of commit $COMMIT."; exit 2; }
cp -r src/. "$OUT/new/src"

# One side: every line end of its src/ made LF, then compiled into its classes/. $2 says whose code it is.
compile() {
    find "$1/src" -name '*.java' | LC_ALL=C sort > "$1/sources.txt"
    xargs -d '\n' sed -i 's/\r$//' < "$1/sources.txt"
    if [ "$(xargs -d '\n' cat < "$1/sources.txt" | tr -cd '\r' | wc -c)" -ne 0 ]; then echo "$2: a line end is still CRLF."; exit 2; fi
    mkdir -p "$1/classes"
    if ! "$JAVA_HOME/bin/javac" -g:none -encoding UTF-8 --release 17 -sourcepath "$OUT/empty" \
            -classpath "$MINDUSTRY$SEPARATOR$SQLITE" -d "$1/classes" "@$1/sources.txt" > "$1/javac.log" 2>&1; then
        echo "$2 does not compile:"
        head -40 "$1/javac.log"
        exit 2
    fi
    (cd "$1/classes" && find . -name '*.class' | sed 's|^\./||' | LC_ALL=C sort) > "$1/classes.txt"
}
compile "$OUT/old" "The code of $COMMIT"
compile "$OUT/new" "The code of the working tree"

if [ "$RENAMED" -eq 0 ]; then
    # Byte for byte: a checksum for every class file, and the names whose line is not on both sides.
    for side in old new; do
        (cd "$OUT/$side/classes" && xargs -d '\n' sha1sum < ../classes.txt | sed 's/ [ *]/ /') > "$OUT/$side/sums.txt"
    done
    TOTAL=$(sort -u "$OUT/old/classes.txt" "$OUT/new/classes.txt" | wc -l | tr -d '[:space:]')
    sort "$OUT/old/sums.txt" "$OUT/new/sums.txt" | uniq -u | cut -d' ' -f2- | LC_ALL=C sort -u > "$OUT/different.txt"
    if [ ! -s "$OUT/different.txt" ]; then
        echo "same code: $TOTAL of $TOTAL classes"
        exit 0
    fi
    echo "DIFFERENT: $(wc -l < "$OUT/different.txt" | tr -d '[:space:]') of $TOTAL classes"
    while read -r class; do
        echo
        if [ ! -f "$OUT/old/classes/$class" ]; then echo "$class: only in the working tree"; continue; fi
        if [ ! -f "$OUT/new/classes/$class" ]; then echo "$class: only in $COMMIT"; continue; fi
        echo "$class: '<' $COMMIT, '>' the working tree"
        if diff <("$JAVA_HOME/bin/javap" -c -p "$OUT/old/classes/$class") <("$JAVA_HOME/bin/javap" -c -p "$OUT/new/classes/$class"); then
            echo "  javap -c -p shows no difference: the bytes differ in what it does not print (javap -v does)"
        fi
    done < "$OUT/different.txt"
    exit 1
fi

# Instruction for instruction: javap -c -p of every class of one side into its code.txt, the classes in the order
# of their names. With a list, every name line of it is applied first, as a whole word - not behind "// String ",
# where javap shows a text, and a line with a file list only in the classes of those files.
listing() {
    (cd "$1/classes" && xargs -d '\n' "$JAVA_HOME/bin/javap" -c -p < ../classes.txt) > "$1/javap.txt" 2> "$1/javap.log"
    perl - "$1/javap.txt" "$(wc -l < "$1/classes.txt")" "$2" <<'PERL' > "$1/code.txt" || exit 2
my ($javap, $expected, $list) = @ARGV;
my @names;
if ($list ne "") {
    open(my $lines, "<", $list) or die "No list $list\n";
    while (my $line = <$lines>) {
        $line =~ s/\s+$//;
        my @cell = split /\s*\|\s*/, $line;
        next unless @cell == 5 && $cell[0] eq "name";
        my $classes;    # stays undefined for *: everywhere
        if ($cell[1] ne "*") {
            for my $file (split /\s*,\s*/, $cell[1]) {
                $file =~ s{^src/}{};
                $file =~ s{\.java$}{};
                $file =~ tr{/}{.};
                $classes->{$file} = 1;
            }
        }
        push @names, [$cell[2], $cell[3], $classes];
    }
}

my (%code, @class, $file);
open(my $lines, "<", $javap) or die "No $javap\n";
while (my $line = <$lines>) {
    $line =~ s/\r?\n$//;
    if (!@class) {
        # The file a class comes from: its name up to the first $.
        ($file) = $line =~ /\b(?:class|interface) ([^\s<]+)/ or die "Not the first line of a class: $line\n";
        $file =~ s/\$.*//;
    }
    my ($head, $text) = $line =~ m{^(.*?)(// String .*)?$};
    for my $name (@names) {
        my ($old, $new, $classes) = @$name;
        next if $classes && !$classes->{$file};
        $head =~ s/(?<![A-Za-z0-9_])\Q$old\E(?![A-Za-z0-9_])/$new/g;
    }
    push @class, $head . ($text // "");
    if ($line eq "}") {
        my ($name) = $class[0] =~ /\b(?:class|interface) ([^\s<]+)/;
        die "Two classes $name\n" if exists $code{$name};
        $code{$name} = join("\n", @class) . "\n";
        @class = ();
    }
}
die "javap printed " . keys(%code) . " classes of $expected - see javap.log beside $javap\n" if @class || keys(%code) != $expected;
print $code{$_} for sort keys %code;
PERL
}
listing "$OUT/old" restructure/renames.txt
listing "$OUT/new" ""

if diff "$OUT/old/code.txt" "$OUT/new/code.txt" > "$OUT/code.diff"; then
    echo "same code, read through the list: $(wc -l < "$OUT/new/code.txt" | tr -d '[:space:]') lines"
    exit 0
fi
echo "DIFFERENT, read through the list: $(grep -c '^[<>]' "$OUT/code.diff") lines - '<' $COMMIT, '>' the working tree (all of it: $OUT/code.diff)"
head -200 "$OUT/code.diff" | cut -c1-220
exit 1
