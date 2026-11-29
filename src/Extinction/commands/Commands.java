// How a command is declared, checked and run: the builder, the argument types, the permissions, and the bridge onto the game's command handler.
package Extinction.commands;

import arc.func.Cons;
import arc.util.CommandHandler;
import arc.util.Strings;
import mindustry.gen.Player;
import Extinction.shared.Text.Msg;
import Extinction.shared.PluginLog;
import Extinction.shared.Text;
import Extinction.players.Players;
import Extinction.shared.Text.Colors;

import java.util.ArrayList;
import java.util.List;
import java.util.Arrays;
import java.util.function.Consumer;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Predicate;

// The commands declared with command(name), and their installation into the game's client or console handler.
// Permission, argument parsing and CommandError are handled here once, not in every command.
public final class Commands {

    final List<Command> commands = new ArrayList<>();

    /** Begins a fluent command declaration that auto-registers on {@code run(...)}. */
    public Command.Builder command(String name) {
        return new Command.Builder(name, this);
    }

    public List<Command> all() {
        return commands;
    }

    /** Registers every client-facing command with a client {@link CommandHandler}. */
    public void installClient(CommandHandler handler) {
        for (Command command : commands) {
            if (!command.client) {
                continue;
            }
            CommandHandler.CommandRunner<Player> runner =
                    (args, player) -> execute(command, args, player);
            handler.<Player>register(command.name, command.params(), command.description, runner);
            for (String alias : command.aliases) {
                handler.<Player>register(alias, command.params(), command.description, runner);
            }
        }
    }

    /** Registers every console command with the server {@link CommandHandler}. */
    public void installConsole(CommandHandler handler) {
        for (Command command : commands) {
            if (!command.console) {
                continue;
            }
            Cons<String[]> runner = args -> execute(command, args, null);
            handler.register(command.name, command.params(), command.description, runner);
            for (String alias : command.aliases) {
                handler.register(alias, command.params(), command.description, runner);
            }
        }
    }

    private void execute(Command command, String[] args, Player sender) {
        CommandContext context = new CommandContext(sender, args);

        if (!command.perm.allows(sender)) {
            context.reply(Msg.noPermission());
            return;
        }

        try {
            parseArgs(command, args, context);
            command.handler.accept(context);
        } catch (CommandError error) {
            context.reply(error.display());
        } catch (Exception exception) {
            PluginLog.err("Command /@ failed: @", command.name, exception);
            context.error("Something went wrong running that command.");
        }
    }

    private void parseArgs(Command command, String[] args, CommandContext context) {
        for (int i = 0; i < command.args.size(); i++) {
            Arg arg = command.args.get(i);
            if (i >= args.length) {
                if (arg.optional) {
                    continue;
                }
                throw new CommandError("[scarlet]Missing argument: [white]" + arg.name);
            }
            context.put(arg.name, arg.type.parse(args[i], context));
        }
    }
}

// One declared argument of a command, from a spec "name:type" - "target:player", "reason:text?".
// A trailing ? makes it optional; without a type it is a string.
final class Arg {

    final String name;
    final ArgType<?> type;
    final boolean optional;

    private Arg(String name, ArgType<?> type, boolean optional) {
        this.name = name;
        this.type = type;
        this.optional = optional;
    }

    boolean greedy() {
        return type.greedy();
    }

    static Arg parse(String spec) {
        String trimmed = spec.trim();
        boolean optional = false;

        int colon = trimmed.indexOf(':');
        String name = colon >= 0 ? trimmed.substring(0, colon) : trimmed;
        String typeId = colon >= 0 ? trimmed.substring(colon + 1) : "string";

        if (typeId.endsWith("?")) {
            optional = true;
            typeId = typeId.substring(0, typeId.length() - 1);
        }

        return new Arg(name, ArgType.byId(typeId), optional);
    }

    /** Renders the Mindustry params token: {@code <name>}, {@code [name]}, {@code [name...]}. */
    String token() {
        String inner = greedy() ? name + "..." : name;
        return optional ? "[" + inner + "]" : "<" + inner + ">";
    }
}

// The type of an argument: turns the typed token into a value, or throws a CommandError that tells the sender
// what is wrong with it - so "no such player" is said here once, not in every command.
final class ArgType<T> {

    @FunctionalInterface
    public interface Parser<T> {
        T parse(String raw, CommandContext context);
    }

    public static final ArgType<String> STRING = new ArgType<>("string", false, (raw, ctx) -> raw);

    /** Greedy: consumes the rest of the line as a single string. */
    public static final ArgType<String> TEXT = new ArgType<>("text", true, (raw, ctx) -> raw);

    public static final ArgType<Integer> INT = new ArgType<>("int", false, (raw, ctx) -> {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            throw new CommandError(Text.of().white(raw).scarlet(" is not a whole number."));
        }
    });

    public static final ArgType<Long> LONG = new ArgType<>("long", false, (raw, ctx) -> {
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            throw new CommandError(Text.of().white(raw).scarlet(" is not a whole number."));
        }
    });

    public static final ArgType<Float> FLOAT = new ArgType<>("float", false, (raw, ctx) -> {
        try {
            return Float.parseFloat(raw.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new CommandError(Text.of().white(raw).scarlet(" is not a number."));
        }
    });

    public static final ArgType<Boolean> BOOL = new ArgType<>("bool", false, (raw, ctx) -> {
        String v = raw.trim().toLowerCase();
        if (v.equals("on") || v.equals("true") || v.equals("yes") || v.equals("1")) {
            return Boolean.TRUE;
        }
        if (v.equals("off") || v.equals("false") || v.equals("no") || v.equals("0")) {
            return Boolean.FALSE;
        }
        throw new CommandError(Text.of().white(raw).scarlet(" is not on/off."));
    });

    /** An online player, resolved by exact or unique partial name. */
    public static final ArgType<Player> PLAYER = new ArgType<>("player", false, (raw, ctx) -> {
        Player player = Players.resolveOnline(raw);
        if (player == null) {
            throw new CommandError(
                    Text.of().scarlet("No single online player matches ").white(raw).scarlet(".")
            );
        }
        return player;
    });

    private final String id;
    private final boolean greedy;
    private final Parser<T> parser;

    private ArgType(String id, boolean greedy, Parser<T> parser) {
        this.id = id;
        this.greedy = greedy;
        this.parser = parser;
    }

    public T parse(String raw, CommandContext context) {
        return parser.parse(raw, context);
    }

    public String id() {
        return id;
    }

    /** A greedy type swallows the remaining line as one token. */
    public boolean greedy() {
        return greedy;
    }

    static ArgType<?> byId(String id) {
        switch (id.toLowerCase()) {
            case "string": return STRING;
            case "text": return TEXT;
            case "int": return INT;
            case "long": return LONG;
            case "float": return FLOAT;
            case "bool":
            case "boolean": return BOOL;
            case "player": return PLAYER;
            default:
                throw new IllegalArgumentException("Unknown command arg type: " + id);
        }
    }
}

// One command as data: name, aliases, typed arguments, permission, where it registers (client, console or
// both) and the handler.
final class Command {

    final String name;
    final List<String> aliases;
    final String description;
    final List<Arg> args;
    final Perm perm;
    final Consumer<CommandContext> handler;
    final boolean client;
    final boolean console;

    private Command(Builder builder) {
        this.name = builder.name;
        this.aliases = List.copyOf(builder.aliases);
        this.description = builder.description;
        this.args = List.copyOf(builder.args);
        this.perm = builder.perm;
        this.handler = builder.handler;
        this.client = builder.client;
        this.console = builder.console;
    }

    /** The Mindustry params string, e.g. {@code "<target> [reason...]"}. */
    String params() {
        StringBuilder builder = new StringBuilder();
        for (Arg arg : args) {
            if (builder.length() > 0) {
                builder.append(' ');
            }
            builder.append(arg.token());
        }
        return builder.toString();
    }

    public static Builder builder(String name) {
        return new Builder(name, null);
    }

    /** Mutable builder; {@link #run} finalises the command (and registers it if attached to a {@link Commands}). */
    public static final class Builder {

        private final Commands registry;
        private final String name;
        private final List<String> aliases = new ArrayList<>();
        private final List<Arg> args = new ArrayList<>();
        private String description = "";
        private Perm perm = Perm.EVERYONE;
        private Consumer<CommandContext> handler = ctx -> { };
        private boolean client;
        private boolean console;

        Builder(String name, Commands registry) {
            this.name = name;
            this.registry = registry;
        }

        public Builder aliases(String... names) {
            aliases.addAll(Arrays.asList(names));
            return this;
        }

        public Builder description(String description) {
            this.description = description;
            return this;
        }

        public Builder args(String... specs) {
            for (String spec : specs) {
                args.add(Arg.parse(spec));
            }
            return this;
        }

        public Builder perm(Perm perm) {
            this.perm = perm;
            return this;
        }

        public Builder client() {
            this.client = true;
            return this;
        }

        public Builder console() {
            this.console = true;
            return this;
        }

        public Builder both() {
            this.client = true;
            this.console = true;
            return this;
        }

        /** Sets the handler, builds the command, and registers it if attached. */
        public Command run(Consumer<CommandContext> handler) {
            this.handler = handler;
            if (!client && !console) {
                client = true;
            }
            Command command = new Command(this);
            if (registry != null) {
                registry.commands.add(command);
            }
            return command;
        }
    }
}

// What a handler is given: the sender, the parsed arguments by name, and the replies. A reply goes to the
// player's chat or, for the console, into the log with its colour tags stripped.
final class CommandContext {

    private final Player sender;
    private final String[] raw;
    private final Map<String, Object> values = new HashMap<>();

    CommandContext(Player sender, String[] raw) {
        this.sender = sender;
        this.raw = raw;
    }

    void put(String name, Object value) {
        values.put(name, value);
    }

    /** The player who ran the command, or {@code null} for the server console. */
    public Player sender() {
        return sender;
    }

    public boolean isConsole() {
        return sender == null;
    }

    public String[] raw() {
        return raw;
    }

    public boolean has(String name) {
        return values.get(name) != null;
    }

    public Object get(String name) {
        return values.get(name);
    }

    public Player player(String name) {
        return (Player) values.get(name);
    }

    public String str(String name) {
        Object value = values.get(name);
        return value == null ? null : value.toString();
    }

    public String str(String name, String fallback) {
        String value = str(name);
        return value == null ? fallback : value;
    }

    public int getInt(String name, int fallback) {
        Object value = values.get(name);
        return value instanceof Integer ? (Integer) value : fallback;
    }

    public long getLong(String name, long fallback) {
        Object value = values.get(name);
        return value instanceof Long ? (Long) value : fallback;
    }

    public float getFloat(String name, float fallback) {
        Object value = values.get(name);
        return value instanceof Float ? (Float) value : fallback;
    }

    public boolean getBool(String name, boolean fallback) {
        Object value = values.get(name);
        return value instanceof Boolean ? (Boolean) value : fallback;
    }

    // --- output ---------------------------------------------------------

    /** Sends a raw (already-coloured) message to the sender or the console. */
    public void reply(String message) {
        if (sender != null) {
            sender.sendMessage(message);
        } else {
            PluginLog.info(Strings.stripColors(message));
        }
    }

    public void reply(Text text) {
        reply(text.str());
    }

    public void success(String message) {
        reply(Colors.GREEN + message + Colors.RESET);
    }

    public void error(String message) {
        reply(Colors.SCARLET + message + Colors.RESET);
    }

    /** Aborts the command, showing {@code message} to the sender. */
    public void fail(String message) {
        throw new CommandError(Colors.SCARLET + message + Colors.RESET);
    }

    public void fail(Text text) {
        throw new CommandError(text);
    }
}

// Thrown by a handler or an argument parser to abort a command; Commands catches it and shows its message
// to whoever ran the command.
final class CommandError extends RuntimeException {

    private final String display;

    public CommandError(String display) {
        super(display);
        this.display = display;
    }

    public CommandError(Text text) {
        this(text.str());
    }

    /** The already-coloured message to show the sender. */
    public String display() {
        return display;
    }
}

// Who may run a command. Checked once in Commands, not in every handler; the console (a null sender)
// always passes.
final class Perm {

    /** Anyone may run it. */
    public static final Perm EVERYONE = new Perm("everyone", player -> true);

    /** Only server admins (and the console). */
    public static final Perm ADMIN = new Perm("admins", player -> player != null && player.admin);

    private final String description;
    private final Predicate<Player> clientTest;

    private Perm(String description, Predicate<Player> clientTest) {
        this.description = description;
        this.clientTest = clientTest;
    }

    /** A custom requirement over the sending player. */
    public static Perm require(String description, Predicate<Player> test) {
        return new Perm(description, test);
    }

    /** True when {@code sender} may run the command ({@code null} = console). */
    public boolean allows(Player sender) {
        return sender == null || clientTest.test(sender);
    }

    public String description() {
        return description;
    }
}
