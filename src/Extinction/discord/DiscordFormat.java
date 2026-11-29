// Player names and other server text made safe for a Discord message.
package Extinction.discord;

import arc.util.Strings;

import Extinction.shared.MessageIdFilter;

// Everything a player chose or typed goes through playerName or playerText: put in raw, a name breaks the
// layout or fakes formatting. Mentions are not filtered here: the payload's allowed_mentions switches them
// off (see DiscordStatus), which no clever name gets past.
public final class DiscordFormat {

    /** Longest player name rendered before it is cut short. */
    private static final int MAX_NAME_LENGTH = 24;

    /** Longest quoted line of chat rendered before it is cut short. */
    private static final int MAX_TEXT_LENGTH = 300;

    /** Characters Discord reads as markdown, escaped with a backslash. */
    private static final String MARKDOWN_SPECIALS = "\\*_~`|";

    private DiscordFormat() {
    }

    // A player's name, safe for a Discord message and still recognisable as the name they chose.
    public static String playerName(String raw) {
        String cleaned = sanitize(raw, MAX_NAME_LENGTH);

        return cleaned.isEmpty() ? "(unnamed)" : cleaned;
    }

    /**
     * A line the player typed - a chat message quoted in the ban log - cleaned
     * the same way a name is, only with room to read the whole sentence.
     */
    public static String playerText(String raw) {
        String cleaned = sanitize(raw, MAX_TEXT_LENGTH);

        return cleaned.isEmpty() ? "(empty)" : cleaned;
    }

    // Colour tags out, control characters out, whitespace collapsed, a client's message id out, cut to length,
    // escaped last. The cut comes before the escaping: after it, it could land between a backslash and the
    // character it escapes, and the backslash would escape whatever followed instead.
    private static String sanitize(String raw, int maxLength) {
        if (raw == null) {
            return "";
        }

        String cleaned = Strings.stripColors(raw);
        cleaned = stripControlCharacters(cleaned);
        cleaned = cleaned.replaceAll("\\s+", " ").trim();
        cleaned = MessageIdFilter.strip(cleaned);

        if (cleaned.isEmpty()) {
            return "";
        }

        if (cleaned.length() > maxLength) {
            cleaned = cleaned.substring(0, maxLength) + "…";
        }

        return escapeMarkdown(cleaned);
    }

    /**
     * Backslash-escapes Discord's markdown characters so the text renders
     * literally. Used for names and for the admin-set server name.
     */
    public static String escapeMarkdown(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }

        StringBuilder escaped = new StringBuilder(text.length() + 8);

        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);

            if (MARKDOWN_SPECIALS.indexOf(character) >= 0) {
                escaped.append('\\');
            }

            escaped.append(character);
        }

        return escaped.toString();
    }

    /**
     * Replaces control characters (newlines above all) with spaces. A name
     * carrying a line break would otherwise split one message line into two and
     * wreck the alignment of everything after it.
     */
    private static String stripControlCharacters(String text) {
        StringBuilder result = new StringBuilder(text.length());

        for (int index = 0; index < text.length(); index++) {
            char character = text.charAt(index);
            result.append(Character.isISOControl(character) ? ' ' : character);
        }

        return result.toString();
    }

    /** Seconds as {@code H:MM:SS}, or {@code MM:SS} below an hour. */
    public static String duration(long totalSeconds) {
        long seconds = Math.max(0L, totalSeconds);
        long hours = seconds / 3600L;
        long minutes = (seconds % 3600L) / 60L;
        long remainder = seconds % 60L;

        if (hours > 0L) {
            return String.format("%02d:%02d:%02d", hours, minutes, remainder);
        }

        return String.format("%02d:%02d", minutes, remainder);
    }

    // A Discord relative timestamp, <t:1753290000:R>: every client shows it as "3 minutes ago" and keeps
    // counting on its own, so one edit every 30 seconds reads as live and a stuck server shows by the number.
    public static String relativeTimestamp(long epochSeconds) {
        return "<t:" + epochSeconds + ":R>";
    }

    /** Cuts text to a hard character budget, marking it when something is lost. */
    public static String truncate(String text, int maxLength) {
        if (text == null) {
            return "";
        }

        if (text.length() <= maxLength) {
            return text;
        }

        return text.substring(0, Math.max(0, maxLength - 1)) + "…";
    }
}
