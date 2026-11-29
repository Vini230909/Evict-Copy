// Cuts the message ids some modified clients append to chat out of the console log, and only there.
package Extinction.shared;

import arc.util.Log;

// The message itself is never changed: those clients use the id among themselves. The log formatter is wrapped,
// not the log handler: only there the id still stands at the end of the argument (docs/GAMEPLAY.md, "Client
// message ids"). Every logged text argument is checked, names too: the test, two characters in one range, is that narrow.
public final class MessageIdFilter {

    /** The range {@code InvisibleCharCoder} draws the id from, inclusive. */
    private static final int FIRST_CHARACTER = 0x0F80;
    private static final int LAST_CHARACTER = 0x107F;

    /** How many characters one id is. */
    private static final int ID_LENGTH = 2;

    private static boolean installed;

    private MessageIdFilter() {
    }

    // Wraps the current log formatter. Called from the plugin's init: the server has installed its own formatter
    // by then (in the ServerControl constructor), so the one wrapped here is the real one and keeps formatting.
    public static void install() {
        if (installed) {
            return;
        }

        installed = true;

        Log.LogFormatter previous = Log.formatter;

        Log.formatter = (text, useColors, args) -> previous.format(
                text,
                useColors,
                stripArguments(args)
        );
    }

    // The message without its id at the end, or unchanged when it has none. Only the last two characters are
    // looked at, so a Tibetan or Burmese sentence keeps every character it had.
    public static String strip(String text) {
        if (text == null || text.length() < ID_LENGTH) {
            return text;
        }

        for (int index = text.length() - ID_LENGTH; index < text.length(); index++) {
            if (!isIdCharacter(text.charAt(index))) {
                return text;
            }
        }

        return text.substring(0, text.length() - ID_LENGTH);
    }

    private static boolean isIdCharacter(char character) {
        return character >= FIRST_CHARACTER && character <= LAST_CHARACTER;
    }

    /**
     * The log arguments with every string stripped. The array is only copied
     * once something actually changed - the arguments belong to the caller, and
     * {@link Log} hands the same shared empty array to every argument-less call.
     */
    private static Object[] stripArguments(Object[] args) {
        Object[] result = args;

        for (int index = 0; index < args.length; index++) {
            if (!(args[index] instanceof String value)) {
                continue;
            }

            String stripped = strip(value);

            if (!stripped.equals(value)) {
                if (result == args) {
                    result = args.clone();
                }

                result[index] = stripped;
            }
        }

        return result;
    }
}
