// Applies the rename list of step 5b (restructure/renames.txt) to a tree, so that no name is changed by hand.
//
//   java restructure/Rename.java restructure/renames.txt <root> [--move]
//
// The list has three kinds of line, and '#' starts a remark:
//   file | <path today> | <path afterwards>        moved only with --move (a copy outside git; in the repository: git mv)
//   name | <where> | <old> | <new> | <yes or no>   the whole name in code - with yes also the whole word in comments -, never in a string
//   text | <one file> | <old text> | <new text>    inside the strings of that one file
// <where> is * for every file, or files by their path of today with commas between. The files are every .java file
// under <root>/src and directly in <root>/tests. A file is cut into code, literals and comments the way Inventory.java
// does. Prints how often each line replaced; when one replaced nothing, nothing is written and it ends with an error.
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public class Rename {
    private static final int CODE = 0, COMMENT = 1, LITERAL = 2;

    // One line of the list: its kind, the cells behind it, and where it replaced how often.
    private record Line(String kind, String[] cell, Pattern word, int[] hits, Set<String> files) {
        boolean reaches(String file) {
            return cell[0].equals("*") || Arrays.asList(cell[0].split("\\s*,\\s*")).contains(file);
        }
    }

    public static void main(String[] args) throws IOException {
        if (args.length < 2 || args.length > 2 && !args[2].equals("--move")) {
            System.out.println("java restructure/Rename.java restructure/renames.txt <root> [--move]");
            System.exit(2);
        }
        Path root = Paths.get(args[1]);
        boolean move = args.length > 2;

        List<Line> lines = new ArrayList<>();
        for (String text : Files.readAllLines(Paths.get(args[0]), StandardCharsets.ISO_8859_1)) {
            if (text.isBlank() || text.startsWith("#")) continue;
            String[] cell = text.trim().split("\\s*\\|\\s*");
            int cells = cell[0].equals("file") ? 3 : cell[0].equals("name") ? 5 : cell[0].equals("text") ? 4 : -1;
            if (cell.length != cells || cells == 5 && !cell[4].matches("yes|no")) {
                throw new IllegalArgumentException("Not a line of the list: " + text);
            }
            Pattern word = cell[0].equals("name") ? Pattern.compile("(?<![A-Za-z0-9_$])" + Pattern.quote(cell[2]) + "(?![A-Za-z0-9_$])") : null;
            lines.add(new Line(cell[0], Arrays.copyOfRange(cell, 1, cell.length), word, new int[3], new TreeSet<>()));
        }

        List<Path> files = new ArrayList<>();
        try (Stream<Path> walk = Files.walk(root.resolve("src"))) {
            walk.filter(path -> path.toString().endsWith(".java")).sorted().forEach(files::add);
        }
        try (Stream<Path> list = Files.list(root.resolve("tests"))) {
            list.filter(path -> path.toString().endsWith(".java")).sorted().forEach(files::add);
        }

        // One byte is one character here, so whatever is not replaced is written back exactly as it was read.
        Map<Path, byte[]> changed = new LinkedHashMap<>();
        int[] total = new int[6];   // by names: files and lines of src, files and lines of tests; by texts: files and lines
        for (Path path : files) {
            String file = root.relativize(path).toString().replace('\\', '/');
            String before = new String(Files.readAllBytes(path), StandardCharsets.ISO_8859_1);
            String named = apply(before, file, lines, "name");
            String after = apply(named, file, lines, "text");
            count(total, file.startsWith("src/") ? 0 : 2, before, named);
            count(total, 4, named, after);
            if (!after.equals(before)) changed.put(path, after.getBytes(StandardCharsets.ISO_8859_1));
        }

        boolean failed = false;
        int inCode = 0, inComments = 0, inTexts = 0;
        for (Line line : lines) {
            String[] cell = line.cell();
            int[] hits = line.hits();
            boolean nothing;
            if (line.kind().equals("file")) {
                nothing = move && !Files.isRegularFile(root.resolve(cell[0]));
                System.out.println("file  " + cell[0] + " -> " + cell[1] + (move ? nothing ? " - NO SUCH FILE" : "" : " - not moved, no --move"));
            } else if (line.kind().equals("name")) {
                nothing = hits[CODE] + hits[COMMENT] == 0;
                System.out.println("name  " + cell[1] + " -> " + cell[2] + ": " + hits[CODE] + " in code, " + hits[COMMENT]
                        + (cell[3].equals("yes") ? " in comments" : " in comments (not touched)") + "; files: " + line.files().size()
                        + (nothing ? " - NOTHING REPLACED" : ""));
            } else {
                nothing = hits[LITERAL] == 0;
                System.out.println("text  " + cell[1] + " -> " + cell[2] + ": " + hits[LITERAL] + " in strings" + (nothing ? " - NOTHING REPLACED" : ""));
            }
            failed |= nothing;
            inCode += hits[CODE];
            inComments += hits[COMMENT];
            inTexts += hits[LITERAL];
        }
        System.out.println("names: " + inCode + " in code and " + inComments + " in comments, in " + total[0] + " files of src ("
                + total[1] + " changed lines) and " + total[2] + " tests (" + total[3] + " lines)");
        System.out.println("texts: " + inTexts + " in strings; files: " + total[4] + ", changed lines: " + total[5]);

        if (failed) {
            System.out.println("ERROR: a line of the list replaced nothing or names no file. Nothing was written.");
            System.exit(1);
        }
        for (Map.Entry<Path, byte[]> entry : changed.entrySet()) Files.write(entry.getKey(), entry.getValue());
        if (move) {
            for (Line line : lines) {
                if (line.kind().equals("file")) Files.move(root.resolve(line.cell()[0]), root.resolve(line.cell()[1]));
            }
        }
        System.out.println(changed.size() + " files written" + (move ? ", the files of the list moved" : ""));
    }

    // Cuts a source into code, literals (strings, characters, text blocks) and comments and replaces in each piece.
    private static String apply(String source, String file, List<Line> lines, String kind) {
        StringBuilder out = new StringBuilder();
        int at = 0, code = 0, end = source.length();
        while (at < end) {
            char c = source.charAt(at);
            int close, piece;
            if (source.startsWith("//", at)) {
                int newline = source.indexOf('\n', at);
                close = newline < 0 ? end : newline;
                piece = COMMENT;
            } else if (source.startsWith("/*", at)) {
                int star = source.indexOf("*/", at + 2);
                close = star < 0 ? end : star + 2;
                piece = COMMENT;
            } else if (source.startsWith("\"\"\"", at)) {
                close = closeTextBlock(source, at + 3);
                piece = LITERAL;
            } else if (c == '"' || c == '\'') {
                close = closeQuote(source, at, c);
                piece = LITERAL;
            } else {
                at++;
                continue;
            }
            close = Math.min(close, end);
            out.append(replace(source.substring(code, at), CODE, file, lines, kind));
            out.append(replace(source.substring(at, close), piece, file, lines, kind));
            at = close;
            code = close;
        }
        return out.append(replace(source.substring(code), CODE, file, lines, kind)).toString();
    }

    private static String replace(String text, int piece, String file, List<Line> lines, String kind) {
        for (Line line : lines) {
            String[] cell = line.cell();
            if (!line.kind().equals(kind) || !line.reaches(file)) continue;
            boolean reached = kind.equals("text") ? piece == LITERAL : piece == CODE || piece == COMMENT && cell[3].equals("yes");
            if (!reached) continue;
            int count = 0;
            if (kind.equals("name")) {
                Matcher found = line.word().matcher(text);
                while (found.find()) count++;
                if (count > 0) text = found.replaceAll(Matcher.quoteReplacement(cell[2]));
            } else {
                for (int at = text.indexOf(cell[1]); at >= 0; at = text.indexOf(cell[1], at + cell[1].length())) count++;
                text = text.replace(cell[1], cell[2]);
            }
            if (count > 0) line.files().add(file);
            line.hits()[piece] += count;
        }
        return text;
    }

    // Adds a file and its changed lines to the totals when a pass changed it. No replacement adds or removes a line.
    private static void count(int[] total, int slot, String before, String after) {
        if (before.equals(after)) return;
        String[] old = before.split("\n", -1), now = after.split("\n", -1);
        total[slot]++;
        for (int index = 0; index < old.length; index++) {
            if (!old[index].equals(now[index])) total[slot + 1]++;
        }
    }

    private static int closeQuote(String source, int open, char quote) {
        int at = open + 1;
        while (at < source.length()) {
            char c = source.charAt(at);
            if (c == '\\') at += 2;
            else if (c == quote) return at + 1;
            else if (c == '\n') return at;
            else at++;
        }
        return source.length();
    }

    private static int closeTextBlock(String source, int from) {
        int at = from;
        while (at < source.length()) {
            if (source.charAt(at) == '\\') at += 2;
            else if (source.startsWith("\"\"\"", at)) return at + 3;
            else at++;
        }
        return source.length();
    }
}
