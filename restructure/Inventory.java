// Lists every string, character and number literal in the source tree, sorted, with a count each.
// Moving code changes none of them, so the list before a step and the list after it must be equal.
//
//   java restructure/Inventory.java src > restructure/inventory-now.txt
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class Inventory {
    public static void main(String[] args) throws IOException {
        Path root = Paths.get(args.length > 0 ? args[0] : "src");
        List<Path> files;
        try (Stream<Path> walk = Files.walk(root)) {
            files = walk.filter(path -> path.toString().endsWith(".java")).sorted().collect(Collectors.toList());
        }
        Map<String, Integer> bag = new TreeMap<>();
        for (Path file : files) scan(Files.readString(file, StandardCharsets.UTF_8), bag);

        StringBuilder out = new StringBuilder();
        bag.forEach((literal, count) -> out.append(count).append('\t').append(literal).append('\n'));
        System.out.write(out.toString().getBytes(StandardCharsets.UTF_8));
        System.out.flush();
    }

    private static void scan(String source, Map<String, Integer> bag) {
        int at = 0;
        int end = source.length();
        while (at < end) {
            char c = source.charAt(at);
            if (source.startsWith("//", at)) {
                int newline = source.indexOf('\n', at);
                at = newline < 0 ? end : newline;
            } else if (source.startsWith("/*", at)) {
                int close = source.indexOf("*/", at + 2);
                at = close < 0 ? end : close + 2;
            } else if (source.startsWith("\"\"\"", at)) {
                int close = closeTextBlock(source, at + 3);
                add(bag, source.substring(at, close));
                at = close;
            } else if (c == '"' || c == '\'') {
                int close = closeQuote(source, at, c);
                add(bag, source.substring(at, close));
                at = close;
            } else if (Character.isJavaIdentifierStart(c)) {
                at++;
                while (at < end && Character.isJavaIdentifierPart(source.charAt(at))) at++;
            } else if (Character.isDigit(c)) {
                int close = closeNumber(source, at);
                add(bag, source.substring(at, close));
                at = close;
            } else {
                at++;
            }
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

    private static int closeNumber(String source, int open) {
        boolean hex = source.startsWith("0x", open) || source.startsWith("0X", open);
        int at = open;
        while (at < source.length()) {
            char c = source.charAt(at);
            boolean digitNext = at + 1 < source.length() && Character.isDigit(source.charAt(at + 1));
            char before = at > open ? source.charAt(at - 1) : ' ';
            if (Character.isLetterOrDigit(c) || c == '_') at++;
            else if (c == '.' && digitNext) at++;
            else if ((c == '+' || c == '-') && !hex && (before == 'e' || before == 'E') && digitNext) at++;
            else break;
        }
        return at;
    }

    private static void add(Map<String, Integer> bag, String literal) {
        String oneLine = literal.replace("\r", "").replace("\n", "\\n");
        bag.merge(oneLine, 1, Integer::sum);
    }
}
