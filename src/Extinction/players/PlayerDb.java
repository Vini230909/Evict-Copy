// The player database config/evict-players.db: the file, its one writer thread, and the tables players and player_names.
package Extinction.players;

import arc.Core;
import arc.util.Log;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

// Every read and write is a job on the one thread, run in the order it was queued; each job opens its own
// connection and closes it. Only the files of this folder can queue one.
public final class PlayerDb {

    // One job of the writer thread.
    interface Job { void run() throws Exception; }

    private static final File DATABASE_FILE =
            new File("config/evict-players.db");
    private static final int DEFAULT_ELO = Extinction.players.Leaderboard.Elo.STARTING_ELO;

    /**
     * Database every read goes to. Defaults to this server's own DB. A duel
     * worker points this at the hub DB (the worker's own DB is empty - it never
     * writes one), so /info, /top and /history on a match server show
     * the same numbers as the hub instead of blank profiles.
     */
    private volatile File readDatabaseFile = DATABASE_FILE;

    /**
     * True on a duel worker: the hub is the single DB writer, so the worker
     * keeps its session bookkeeping in memory, reports it to the hub through
     * status.properties and never opens a database for writing.
     */
    private volatile boolean readOnly;

    // What still has to be written when the server stops: Playtime hands in its open sessions.
    private volatile Runnable lastWrites = () -> {
    };

    private final ExecutorService databaseExecutor =
            Executors.newSingleThreadExecutor(task -> {
                Thread thread = new Thread(task, "EvictPlayerDataWriter");
                thread.setDaemon(true);
                return thread;
            });

    public void start() {
        if (!readOnly) {
            enqueue(this::createSchema);
        }

        Runtime.getRuntime().addShutdownHook(
                new Thread(this::shutdown, "EvictPlayerDataShutdown")
        );
    }

    void beforeShutdown(Runnable lastWrites) {
        this.lastWrites = lastWrites;
    }

    // The last writes first, then everything still queued; after five seconds the rest is dropped.
    private void shutdown() {
        lastWrites.run();

        databaseExecutor.shutdown();

        try {
            if (!databaseExecutor.awaitTermination(5L, TimeUnit.SECONDS)) {
                databaseExecutor.shutdownNow();
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            databaseExecutor.shutdownNow();
        }
    }

    void enqueue(Job job) {
        databaseExecutor.execute(() -> {
            try {
                job.run();
            } catch (Exception exception) {
                Log.err(
                        "[EvictMapGenerator] Player data write failed.",
                        exception
                );
            }
        });
    }

    <T> void deliver(Consumer<T> callback, T value) {
        if (Core.app == null) {
            callback.accept(value);
            return;
        }

        Core.app.post(() -> callback.accept(value));
    }

    private void createSchema() throws SQLException {
        File parent = DATABASE_FILE.getParentFile();

        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new SQLException(
                    "Could not create data directory: " + parent.getPath()
            );
        }

        try (
                Connection connection = connect();
                Statement statement = connection.createStatement()
        ) {
            statement.executeUpdate(
                    // Old databases may additionally carry legacy
                    // ffa_playtime_ms / ffa_played / ffa_won /
                    // ranked_playtime_ms columns from removed features; they
                    // are simply ignored.
                    "CREATE TABLE IF NOT EXISTS players ("
                            + "uuid TEXT PRIMARY KEY,"
                            + "last_name TEXT NOT NULL,"
                            + "first_seen_ms INTEGER NOT NULL,"
                            + "last_seen_ms INTEGER NOT NULL,"
                            + "total_playtime_ms INTEGER NOT NULL DEFAULT 0,"
                            + "ranked_wins INTEGER NOT NULL DEFAULT 0,"
                            + "ranked_losses INTEGER NOT NULL DEFAULT 0,"
                            + "ranked_matches_played INTEGER NOT NULL DEFAULT 0,"
                            + "normal_wins INTEGER NOT NULL DEFAULT 0,"
                            + "normal_losses INTEGER NOT NULL DEFAULT 0,"
                            + "normal_matches_played INTEGER NOT NULL DEFAULT 0,"
                            + "elo INTEGER NOT NULL DEFAULT " + DEFAULT_ELO + ","
                            + "peak_elo INTEGER NOT NULL DEFAULT " + DEFAULT_ELO
                            + ")"
            );

            // Databases created by older plugin versions predate some of the
            // columns above; CREATE TABLE IF NOT EXISTS never adds them, so
            // ranked writes and /info reads would fail silently on upgraded
            // servers. ALTER fails harmlessly where a column already exists.
            addColumnIfMissing(
                    statement, "players",
                    "ranked_wins INTEGER NOT NULL DEFAULT 0"
            );
            addColumnIfMissing(
                    statement, "players",
                    "ranked_losses INTEGER NOT NULL DEFAULT 0"
            );
            addColumnIfMissing(
                    statement, "players",
                    "ranked_matches_played INTEGER NOT NULL DEFAULT 0"
            );
            addColumnIfMissing(
                    statement, "players",
                    "normal_wins INTEGER NOT NULL DEFAULT 0"
            );
            addColumnIfMissing(
                    statement, "players",
                    "normal_losses INTEGER NOT NULL DEFAULT 0"
            );
            addColumnIfMissing(
                    statement, "players",
                    "normal_matches_played INTEGER NOT NULL DEFAULT 0"
            );
            addColumnIfMissing(
                    statement, "players",
                    "elo INTEGER NOT NULL DEFAULT " + DEFAULT_ELO
            );
            addColumnIfMissing(
                    statement, "players",
                    "peak_elo INTEGER NOT NULL DEFAULT " + DEFAULT_ELO
            );

            statement.executeUpdate(
                    "CREATE TABLE IF NOT EXISTS player_names ("
                            + "uuid TEXT NOT NULL,"
                            + "name TEXT NOT NULL,"
                            + "first_seen_ms INTEGER NOT NULL,"
                            + "last_seen_ms INTEGER NOT NULL,"
                            + "PRIMARY KEY(uuid, name)"
                            + ")"
            );

            Extinction.players.MatchHistory.createSchema(statement);
        }

        Log.info(
                "[EvictMapGenerator] Player data storage ready: @",
                DATABASE_FILE.getPath()
        );

        MatchHistory.repairStatsIfNeeded(this);
    }

    /**
     * Adds a column to a table, ignoring the "duplicate column name" error on
     * databases that already have it. SQLite has no ADD COLUMN IF NOT EXISTS.
     */
    private static void addColumnIfMissing(
            Statement statement,
            String table,
            String columnDefinition
    ) {
        try {
            statement.executeUpdate(
                    "ALTER TABLE " + table + " ADD COLUMN " + columnDefinition
            );
        } catch (SQLException ignored) {
            // Column already exists.
        }
    }

    /**
     * Duel-worker setup: read everything from the hub's database and never
     * write. Must be called before {@link #start()}, which would otherwise
     * create a throwaway local database. The worker's own playtime is handed
     * back to the hub through {@link Playtime#sessionPlaytimeSnapshot()}.
     */
    public void useHubDatabase(File file) {
        if (file != null) {
            readDatabaseFile = file;
            readOnly = true;
        }
    }

    // True on a match server: the hub is the only writer.
    boolean readOnly() {
        return readOnly;
    }

    Connection connect() throws SQLException {
        return connect(readOnly ? readDatabaseFile : DATABASE_FILE);
    }

    // For a write a match server must never make: null there.
    Connection connectForWrite() throws SQLException {
        return readOnly ? null : connect();
    }

    private Connection connect(File file) throws SQLException {
        ensureSqliteDriver();

        Connection connection = DriverManager.getConnection(
                "jdbc:sqlite:" + file.getPath()
        );

        // Workers read the hub's live database while the hub writes it. A short
        // wait turns the occasional SQLITE_BUSY into a slightly slower /info
        // instead of a failed one.
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA busy_timeout = 3000");
        }

        return connection;
    }

    private void ensureSqliteDriver() throws SQLException {
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException exception) {
            throw new SQLException("SQLite JDBC driver is missing.", exception);
        }
    }
}
