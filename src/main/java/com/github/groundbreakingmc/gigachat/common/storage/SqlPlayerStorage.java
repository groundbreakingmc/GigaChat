package com.github.groundbreakingmc.gigachat.common.storage;

import com.github.groundbreakingmc.gigachat.common.player.IgnoreScope;
import com.github.groundbreakingmc.gigachat.common.player.PlayerFlag;
import com.github.groundbreakingmc.gigachat.common.player.PlayerSetting;
import com.github.groundbreakingmc.gigachat.common.player.PlayerStorage;
import com.github.groundbreakingmc.gigachat.common.player.StoredPlayer;
import com.github.groundbreakingmc.mylib.config.Config;
import com.github.groundbreakingmc.mylib.database.sql.Database;
import com.github.groundbreakingmc.mylib.database.sql.DatabaseType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.io.File;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Player data in an SQL database through MyLib's {@link Database}.
 *
 * <p>Loads and writes run on one thread of their own over one connection, in the order they were
 * asked for. That keeps a player's changes in order, and a player who rejoins reads their latest
 * changes. Storage is used only when a player joins or changes a setting, so one is enough.
 *
 * <p>Tables: {@code <prefix>players} holds one row per player with a column per
 * {@link PlayerFlag} and {@link PlayerSetting}; {@code <prefix>ignores} and
 * {@code <prefix>channel_spies} hold one row per entry. Columns of newer flags and settings are
 * added at startup, so an update needs no manual migration.
 */
public final class SqlPlayerStorage implements PlayerStorage {

    private static final long CLOSE_TIMEOUT_SECONDS = 10;

    private final Logger logger;
    private final Database database;
    private final ExecutorService executor;
    private final String loadIgnores;
    private final String loadPlayer;
    private final String loadSpies;
    private final String addIgnore;
    private final String removeIgnore;
    private final String addSpy;
    private final String removeSpy;
    private final Map<PlayerFlag, String> saveFlag = new EnumMap<>(PlayerFlag.class);
    private final Map<PlayerSetting, String> saveSetting = new EnumMap<>(PlayerSetting.class);

    private SqlPlayerStorage(Logger logger, Database database, String prefix) {
        this.logger = logger;
        this.database = database;
        this.executor = Executors.newSingleThreadExecutor(runnable -> {
            final Thread thread = new Thread(runnable, "GigaChat-Storage");
            thread.setDaemon(true);
            return thread;
        });

        final DatabaseType type = database.type();
        final String players = prefix + "players";
        final String ignores = prefix + "ignores";
        final String spies = prefix + "channel_spies";
        this.loadIgnores = "SELECT target, scope FROM " + ignores + " WHERE owner = ?";
        this.loadPlayer = "SELECT * FROM " + players + " WHERE uuid = ?";
        this.loadSpies = "SELECT channel FROM " + spies + " WHERE owner = ?";
        this.addIgnore = insertIgnore(type, ignores, "(owner, target, scope) VALUES (?, ?, ?)");
        this.removeIgnore = "DELETE FROM " + ignores + " WHERE owner = ? AND target = ? AND scope = ?";
        this.addSpy = insertIgnore(type, spies, "(owner, channel) VALUES (?, ?)");
        this.removeSpy = "DELETE FROM " + spies + " WHERE owner = ? AND channel = ?";
        for (final PlayerFlag flag : PlayerFlag.values()) {
            this.saveFlag.put(flag, upsert(type, players, flag.column()));
        }
        for (final PlayerSetting setting : PlayerSetting.values()) {
            this.saveSetting.put(setting, upsert(type, players, setting.column()));
        }
    }

    private static String insertIgnore(DatabaseType type, String table, String columnsAndValues) {
        return type.insertIgnorePrefix() + table + ' ' + columnsAndValues + type.insertIgnoreSuffix();
    }

    /** An upsert of one column keeps the others; SQLite's INSERT OR REPLACE would reset them. */
    private static String upsert(DatabaseType type, String table, String column) {
        final String update = switch (type) {
            case MYSQL, MARIADB -> type.upsertClause("") + column + " = VALUES(" + column + ")";
            default -> " ON CONFLICT (uuid) DO UPDATE SET " + column + " = excluded." + column;
        };
        return "INSERT INTO " + table + " (uuid, " + column + ") VALUES (?, ?)" + update;
    }

    /**
     * Connects to the database from {@code config.yml} and creates the tables if needed.
     * Blocks until connected.
     *
     * @param logger     where write errors go
     * @param config     {@code config.yml}
     * @param dataFolder the plugin folder, for the SQLite file
     * @return the storage
     * @throws com.github.groundbreakingmc.mylib.config.exception.ConfigException if a setting cannot be used
     * @throws SQLException                                                       if the database cannot be reached
     */
    public static @NotNull SqlPlayerStorage connect(@NotNull Logger logger, @NotNull Config config,
                                                    @NotNull File dataFolder) throws SQLException {
        final StorageSettings settings = StorageSettings.load(config, dataFolder);
        preloadDriver(settings.type());
        final Database database = settings.connect();
        try {
            final String prefix = settings.tablePrefix();
            database.createTables(
                    "CREATE TABLE IF NOT EXISTS " + prefix + "players (uuid CHAR(36) NOT NULL PRIMARY KEY)",
                    "CREATE TABLE IF NOT EXISTS " + prefix + "ignores ("
                            + "owner CHAR(36) NOT NULL, target CHAR(36) NOT NULL, scope VARCHAR(16) NOT NULL, "
                            + "PRIMARY KEY (owner, target, scope))",
                    "CREATE TABLE IF NOT EXISTS " + prefix + "channel_spies ("
                            + "owner CHAR(36) NOT NULL, channel VARCHAR(64) NOT NULL, PRIMARY KEY (owner, channel))"
            );
            addMissingColumns(database, prefix + "players");
            return new SqlPlayerStorage(logger, database, prefix);
        } catch (SQLException | RuntimeException e) {
            database.close();
            throw e;
        }
    }

    /** Adds a column for every flag and setting the table does not have yet. */
    private static void addMissingColumns(Database database, String table) throws SQLException {
        final Set<String> columns = new HashSet<>();
        try (final Connection connection = database.connection();
             final Statement statement = connection.createStatement();
             final ResultSet rows = statement.executeQuery("SELECT * FROM " + table + " WHERE 1 = 0")) {
            final ResultSetMetaData meta = rows.getMetaData();
            for (int i = 1; i <= meta.getColumnCount(); i++) {
                columns.add(meta.getColumnName(i).toLowerCase(Locale.ROOT));
            }
        }
        for (final PlayerFlag flag : PlayerFlag.values()) {
            if (!columns.contains(flag.column())) {
                database.executeUpdate("ALTER TABLE " + table + " ADD COLUMN " + flag.column()
                        + " BOOLEAN NOT NULL DEFAULT FALSE");
            }
        }
        for (final PlayerSetting setting : PlayerSetting.values()) {
            if (!columns.contains(setting.column())) {
                database.executeUpdate("ALTER TABLE " + table + " ADD COLUMN " + setting.column()
                        + " VARCHAR(" + PlayerSetting.MAX_LENGTH + ") NULL");
            }
        }
    }

    /**
     * Loads the JDBC driver class so it registers itself with {@link java.sql.DriverManager}, which
     * does not search plugin class loaders on its own. MariaDB and PostgreSQL drivers come from
     * {@code plugin.yml} libraries; SQLite and MySQL drivers ship with Paper.
     */
    private static void preloadDriver(DatabaseType type) {
        final String driver = switch (type) {
            case SQLITE -> "org.sqlite.JDBC";
            case MYSQL -> "com.mysql.cj.jdbc.Driver";
            case MARIADB -> "org.mariadb.jdbc.Driver";
            case POSTGRESQL -> "org.postgresql.Driver";
            case H2 -> "org.h2.Driver";
        };
        try {
            Class.forName(driver);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("The " + type + " driver is missing: " + driver, e);
        }
    }

    @Override
    public @NotNull CompletableFuture<StoredPlayer> load(@NotNull UUID playerId) {
        return CompletableFuture.supplyAsync(() -> this.read(playerId), this.executor);
    }

    private StoredPlayer read(UUID playerId) {
        try {
            final String id = playerId.toString();
            final Set<UUID> chat = new HashSet<>();
            final Set<UUID> privateMessages = new HashSet<>();
            this.database.query(this.loadIgnores, row -> {
                final UUID target = UUID.fromString(row.getString("target"));
                if (IgnoreScope.CHAT.key().equals(row.getString("scope"))) chat.add(target);
                else privateMessages.add(target);
                return null;
            }, id);

            final Set<PlayerFlag> flags = EnumSet.noneOf(PlayerFlag.class);
            final Map<PlayerSetting, String> settings = new EnumMap<>(PlayerSetting.class);
            this.database.query(this.loadPlayer, row -> {
                for (final PlayerFlag flag : PlayerFlag.values()) {
                    if (row.getBoolean(flag.column())) flags.add(flag);
                }
                for (final PlayerSetting setting : PlayerSetting.values()) {
                    final String value = row.getString(setting.column());
                    if (value != null) settings.put(setting, value);
                }
                return null;
            }, id);

            final Set<String> spies = new HashSet<>();
            this.database.query(this.loadSpies, row -> spies.add(row.getString("channel")), id);
            return new StoredPlayer(chat, privateMessages, flags, settings, spies);
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }

    @Override
    public void ignoreChanged(@NotNull UUID owner, @NotNull IgnoreScope scope, @NotNull UUID target, boolean ignored) {
        this.write(ignored ? this.addIgnore : this.removeIgnore, owner.toString(), target.toString(), scope.key());
    }

    @Override
    public void flagChanged(@NotNull UUID owner, @NotNull PlayerFlag flag, boolean enabled) {
        this.write(this.saveFlag.get(flag), owner.toString(), enabled);
    }

    @Override
    public void settingChanged(@NotNull UUID owner, @NotNull PlayerSetting setting, @Nullable String value) {
        this.write(this.saveSetting.get(setting), owner.toString(), value);
    }

    @Override
    public void spyChanged(@NotNull UUID owner, @NotNull String channel, boolean spying) {
        this.write(spying ? this.addSpy : this.removeSpy, owner.toString(), channel);
    }

    @Override
    public void close() {
        this.executor.shutdown();
        try {
            if (!this.executor.awaitTermination(CLOSE_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                this.logger.warning("Storage did not finish writing within " + CLOSE_TIMEOUT_SECONDS
                        + " s; the last changes may be lost");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        this.database.close();
    }

    private void write(String sql, Object... params) {
        try {
            this.executor.execute(() -> {
                try {
                    this.database.executeUpdate(sql, params);
                } catch (SQLException e) {
                    this.logger.log(Level.SEVERE, "Could not save player data", e);
                }
            });
        } catch (RejectedExecutionException e) {
            this.logger.warning("Player data changed after storage closed; the change is not saved");
        }
    }
}
