// An online player: found by name or UUID, how a name is shown, and what a UUID looks like.
package Extinction.players;

import arc.struct.Seq;
import mindustry.gen.Groups;
import mindustry.gen.Player;

import java.util.Locale;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Players {

    private Players() {
    }

    /** The online player with this UUID, or {@code null}. */
    public static Player byUuid(String uuid) {
        if (uuid == null) {
            return null;
        }
        return Groups.player.find(player -> player != null && uuid.equals(player.uuid()));
    }

    /** True when a player with this UUID is currently connected. */
    public static boolean isOnline(String uuid) {
        return byUuid(uuid) != null;
    }

    /**
     * True for a player UUID exactly as the server holds it: 16 bytes, written as 24 base64 characters ending in
     * "==". An id copied without its end, or with a wrong last character, is not one.
     */
    public static boolean isUuid(String value) {
        if (value == null) {
            return false;
        }
        try {
            byte[] bytes = java.util.Base64.getDecoder().decode(value);
            return bytes.length == 16 && java.util.Base64.getEncoder().encodeToString(bytes).equals(value);
        } catch (IllegalArgumentException malformed) {
            return false;
        }
    }

    /**
     * Online players whose plain name contains {@code query} (case-insensitive).
     * An exact match, if present, is returned on its own so callers can treat it
     * as unambiguous.
     */
    public static Seq<Player> matchingName(String query) {
        Seq<Player> matches = new Seq<>();
        if (query == null || query.isBlank()) {
            return matches;
        }

        String needle = query.toLowerCase(Locale.ROOT);
        Player exact = null;

        for (Player player : Groups.player) {
            String name = player.plainName();
            if (name == null) {
                continue;
            }
            String lower = name.toLowerCase(Locale.ROOT);
            if (lower.equals(needle)) {
                exact = player;
            } else if (lower.contains(needle)) {
                matches.add(player);
            }
        }

        if (exact != null) {
            return Seq.with(exact);
        }
        return matches;
    }

    /**
     * Resolves {@code query} to a single online player: an exact or unique
     * partial name match, otherwise {@code null} (no match or ambiguous).
     */
    public static Player resolveOnline(String query) {
        Seq<Player> matches = matchingName(query);
        return matches.size == 1 ? matches.first() : null;
    }

    // How a live player's name is shown in chat and menus: their own [#rrggbb] colour or white, and long rosters cut.
    public static final class PlayerNames {

        private static final Pattern HEX_COLOR_TAG =
                Pattern.compile("\\[#([0-9a-fA-F]{6})(?:[0-9a-fA-F]{2})?]");

        private PlayerNames() {
        }

        // Only a [#rrggbb] tag the player put in their own name is trusted; team colour and the menu swatch
        // are ignored, so a player without a coloured name never appears in an unrelated colour.
        public static String displayName(Player player) {
            if (player == null) {
                return "unknown";
            }

            String name = player.plainName();

            if (name == null || name.isBlank()) {
                name = "unnamed";
            }

            String color = explicitNameColor(player.name);

            return color == null
                    ? "[white]" + name + "[]"
                    : "[#" + color + "]" + name + "[]";
        }

        // Joins formatted names, showing at most maxShown and folding the rest into "+N more" so a big roster fits a menu.
        public static String joinShortened(
                List<String> names,
                String separator,
                int maxShown
        ) {
            if (names.size() <= maxShown) {
                return String.join(separator, names);
            }

            return String.join(separator, names.subList(0, maxShown))
                    + "[lightgray] (+" + (names.size() - maxShown) + " more)[]";
        }

        private static String explicitNameColor(String rawName) {
            if (rawName == null) {
                return null;
            }

            Matcher matcher = HEX_COLOR_TAG.matcher(rawName);

            return matcher.find()
                    ? matcher.group(1).toLowerCase(Locale.ROOT)
                    : null;
        }
    }
}
