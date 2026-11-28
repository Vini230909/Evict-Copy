package Extinction.shared;

import arc.util.Strings;
import mindustry.gen.Call;
import mindustry.gen.Groups;
import mindustry.gen.Player;
import Extinction.players.Players.PlayerNames;

/**
 * Fluent builder for coloured chat strings.
 *
 * <p>A message is assembled from typed fragments, so a player is always rendered
 * with their own name colour and a colour tag can never be left unclosed. It
 * replaces hundreds of hand-concatenated
 * {@code "[scarlet]...[]" + name + "..."} strings scattered through the code.
 *
 * <pre>{@code
 * Text.of().scarlet("Warned ").player(target).scarlet(" - ").white(reason).sendTo(sender);
 * }</pre>
 *
 * <p>Every colour method wraps its fragment and closes the tag automatically;
 * {@link #add} appends raw markup untouched when you really need it.
 */
public final class Text {

    private final StringBuilder sb = new StringBuilder();

    private Text() {
    }

    public static Text of() {
        return new Text();
    }

    /** Starts a builder seeded with raw markup. */
    public static Text of(String raw) {
        return new Text().add(raw);
    }

    /** Appends raw markup with no colour wrapping. */
    public Text add(String raw) {
        sb.append(raw);
        return this;
    }

    /** Appends {@code value} wrapped in {@code tag} and a closing {@code []}. */
    public Text color(String tag, Object value) {
        sb.append(tag).append(value).append(Colors.RESET);
        return this;
    }

    public Text accent(Object value) {
        return color(Colors.ACCENT, value);
    }

    public Text white(Object value) {
        return color(Colors.WHITE, value);
    }

    public Text scarlet(Object value) {
        return color(Colors.SCARLET, value);
    }

    public Text gray(Object value) {
        return color(Colors.GRAY, value);
    }

    public Text lightGray(Object value) {
        return color(Colors.LIGHT_GRAY, value);
    }

    public Text green(Object value) {
        return color(Colors.GREEN, value);
    }

    public Text gold(Object value) {
        return color(Colors.GOLD, value);
    }

    public Text orange(Object value) {
        return color(Colors.ORANGE, value);
    }

    public Text cyan(Object value) {
        return color(Colors.CYAN, value);
    }

    /** Appends a player's colour-formatted display name. */
    public Text player(Player player) {
        sb.append(PlayerNames.displayName(player));
        return this;
    }

    /** Appends a number in the accent colour - the plugin's default for values. */
    public Text num(Object number) {
        return color(Colors.ACCENT, number);
    }

    /** Appends a fixed-precision float in the accent colour. */
    public Text num(float value, int decimals) {
        return num(Strings.fixed(value, decimals));
    }

    public String str() {
        return sb.toString();
    }

    @Override
    public String toString() {
        return str();
    }

    /** Sends the built message to one player (no-op if {@code player} is null). */
    public void sendTo(Player player) {
        if (player != null) {
            player.sendMessage(str());
        }
    }

    /** Broadcasts the built message to every connected player. */
    public void sendAll() {
        Call.sendMessage(str());
    }

    /** Sends the built message only to players matching {@code team} id. */
    public void sendToTeam(int teamId) {
        String message = str();
        Groups.player.each(
                player -> player != null && player.team().id == teamId,
                player -> player.sendMessage(message)
        );
    }

    /**
     * Named constants for Mindustry's colour markup tags, so a typo
     * ({@code [scralet]}) cannot silently ship a broken tag. Prefer {@link Text},
     * which uses these; reach for the raw constants only for the odd literal.
     */
    public static final class Colors {

        /** Resets to the surrounding/default colour. */
        public static final String RESET = "[]";

        /** The plugin's default emphasis colour for informational text. */
        public static final String ACCENT = "[accent]";
        /** Errors, warnings and destructive outcomes. */
        public static final String SCARLET = "[scarlet]";
        /** Neutral body text and player-typed values. */
        public static final String WHITE = "[white]";
        /** Secondary / de-emphasised text. */
        public static final String LIGHT_GRAY = "[lightgray]";
        public static final String GRAY = "[gray]";
        /** Positive outcomes and highlights. */
        public static final String GREEN = "[green]";
        public static final String GOLD = "[gold]";
        public static final String ORANGE = "[orange]";
        public static final String RED = "[red]";
        public static final String YELLOW = "[yellow]";
        public static final String CYAN = "[cyan]";
        public static final String CORAL = "[coral]";
        public static final String SKY = "[sky]";

        private Colors() {
        }

        /** Wraps {@code value} in an explicit {@code [#rrggbb]} colour tag. */
        public static String hex(String rrggbb) {
            return "[#" + rrggbb + "]";
        }
    }

    /**
     * Catalogue of reusable, standardised messages.
     *
     * <p>Anything worded the same way in more than one place lives here so the
     * phrasing (and colour) is edited once. Command handlers usually reach these
     * through {@code CommandContext} rather than directly.
     */
    public static final class Msg {

        private Msg() {
        }

        /** Standard "no such player" reply. */
        public static Text playerNotFound(String query) {
            return Text.of().scarlet("No online player matches ").white(query).scarlet(".");
        }

        /** Standard "this command is for team leaders" reply. */
        public static Text leaderOnly() {
            return Text.of().scarlet("Only the team leader can use this.");
        }

        /** Standard "you need a personal team first" reply. */
        public static Text needPersonalTeam() {
            return Text.of().scarlet("You need your own team to do that.");
        }

        /** Standard permission-denied reply. */
        public static Text noPermission() {
            return Text.of().scarlet("You don't have permission to use that.");
        }

        /** Standard "usage:" hint for a command. */
        public static Text usage(String usage) {
            return Text.of().lightGray("Usage: ").white(usage);
        }
    }
}
