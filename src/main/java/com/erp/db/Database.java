package com.erp.db;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public final class Database implements AutoCloseable {

    private static Database instance;

    private final Connection connection;
    private final Path file;

    private Database(String url, Path file) {
        this.file = file;
        try {
            connection = DriverManager.getConnection(url);
            try (Statement st = connection.createStatement()) {
                st.execute("PRAGMA foreign_keys = ON");
            }
            MigrationRunner.migrate(connection);
        } catch (SQLException e) {
            throw new DataAccessException("Cannot open the database " + url, e);
        }
    }

    public static synchronized Database open(Path file) {
        Path absolute = prepare(file);
        if (instance != null) {
            if (instance.file.equals(absolute)) {
                return instance;
            }
            throw new IllegalStateException("The database " + instance.file
                    + " is already open. Close it before opening " + absolute + ".");
        }
        instance = new Database("jdbc:sqlite:" + absolute, absolute);
        return instance;
    }

    public static synchronized Database instance() {
        if (instance == null) {
            throw new IllegalStateException("No database is open.");
        }
        return instance;
    }

    public static Database inMemory() {
        return new Database("jdbc:sqlite::memory:", null);
    }

    private static Path prepare(Path file) {
        Path absolute = file.toAbsolutePath().normalize();
        try {
            if (absolute.getParent() != null) {
                Files.createDirectories(absolute.getParent());
            }
        } catch (java.io.IOException e) {
            throw new DataAccessException("Cannot create the folder of " + file, e);
        }
        return absolute;
    }

    public Connection connection() {
        return connection;
    }

    @Override
    public void close() {
        synchronized (Database.class) {
            if (instance == this) {
                instance = null;
            }
        }
        try {
            connection.close();
        } catch (SQLException e) {
            throw new DataAccessException("Cannot close the database", e);
        }
    }
}
