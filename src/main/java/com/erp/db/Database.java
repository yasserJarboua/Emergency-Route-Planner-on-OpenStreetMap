package com.erp.db;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Opens the SQLite file and brings its schema up to date.
 *
 * SQLite is embedded: the whole database is one file and there is no server.
 * A desktop application with one user needs only one connection, shared by all DAOs.
 */
public final class Database implements AutoCloseable {

    private final Connection connection;

    /** Opens (and creates if needed) the database file. */
    public Database(Path file) {
        this("jdbc:sqlite:" + prepare(file));
    }

    /** A database that lives in memory and disappears when closed. For tests. */
    public static Database inMemory() {
        return new Database("jdbc:sqlite::memory:");
    }

    private Database(String url) {
        try {
            connection = DriverManager.getConnection(url);
            try (Statement st = connection.createStatement()) {
                // SQLite ignores foreign keys (and ON DELETE CASCADE) unless this is switched on.
                st.execute("PRAGMA foreign_keys = ON");
            }
            MigrationRunner.migrate(connection);
        } catch (SQLException e) {
            throw new DataAccessException("Cannot open the database " + url, e);
        }
    }

    private static Path prepare(Path file) {
        try {
            if (file.toAbsolutePath().getParent() != null) {
                Files.createDirectories(file.toAbsolutePath().getParent());
            }
        } catch (java.io.IOException e) {
            throw new DataAccessException("Cannot create the folder of " + file, e);
        }
        return file.toAbsolutePath();
    }

    public Connection connection() {
        return connection;
    }

    @Override
    public void close() {
        try {
            connection.close();
        } catch (SQLException e) {
            throw new DataAccessException("Cannot close the database", e);
        }
    }
}
