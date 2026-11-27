package com.github.groundbreakingmc.gigachat.common.storage;

import com.github.groundbreakingmc.gigachat.common.config.ConfigException;
import com.github.groundbreakingmc.mylib.config.Config;
import com.github.groundbreakingmc.mylib.database.sql.Database;
import com.github.groundbreakingmc.mylib.database.sql.DatabaseType;
import org.jetbrains.annotations.NotNull;

import java.io.File;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The {@code storage} section of {@code config.yml}. Read once at startup: switching the database
 * needs a restart.
 *
 * @param type        the database
 * @param file        the SQLite file
 * @param host        the server of a network database
 * @param port        its port, or {@code 0} for the database's default
 * @param database    the database name on that server
 * @param username    the login
 * @param password    the password
 * @param tablePrefix prepended to every table name
 */
record StorageSettings(DatabaseType type, File file, String host, int port, String database,
                       String username, String password, String tablePrefix) {

    private static final String FILE = "config.yml";
    private static final Pattern TABLE_PREFIX = Pattern.compile("[A-Za-z0-9_]*");

    static StorageSettings load(Config config, File dataFolder) {
        final String rawType = config.strOr("storage.type", "sqlite");
        final DatabaseType type = switch (rawType.toLowerCase(Locale.ROOT)) {
            case "sqlite" -> DatabaseType.SQLITE;
            case "mysql" -> DatabaseType.MYSQL;
            case "mariadb" -> DatabaseType.MARIADB;
            case "postgresql" -> DatabaseType.POSTGRESQL;
            default -> throw new ConfigException(FILE, "storage.type",
                    "must be sqlite, mysql, mariadb or postgresql, got '" + rawType + "'");
        };

        final String tablePrefix = config.strOr("storage.table-prefix", "gigachat_");
        // Table names cannot be passed as SQL parameters, so the prefix goes into the queries as text.
        if (!TABLE_PREFIX.matcher(tablePrefix).matches()) {
            throw new ConfigException(FILE, "storage.table-prefix", "may contain only letters, digits and _");
        }

        return new StorageSettings(
                type,
                new File(dataFolder, config.strOr("storage.file", "data.db")),
                config.strOr("storage.host", "localhost"),
                config.intOr("storage.port", 0),
                config.strOr("storage.database", "gigachat"),
                config.strOr("storage.username", "root"),
                config.strOr("storage.password", ""),
                tablePrefix
        );
    }

    /** Opens the connection or pool. */
    @NotNull Database connect() {
        final Database.Builder builder = Database.builder();
        if (this.type == DatabaseType.SQLITE) {
            return builder.sqlite(this.file).build();
        }
        final int port = this.port > 0 ? this.port : this.type.defaultPort();
        switch (this.type) {
            case MYSQL -> builder.mysql(this.host, port, this.database);
            case MARIADB -> builder.mariadb(this.host, port, this.database);
            case POSTGRESQL -> builder.postgresql(this.host, port, this.database);
            default -> throw new IllegalStateException("Unexpected database " + this.type);
        }
        return builder.credentials(this.username, this.password)
                // Every query runs on the storage thread, one at a time.
                .poolSize(1, 1)
                .build();
    }
}
