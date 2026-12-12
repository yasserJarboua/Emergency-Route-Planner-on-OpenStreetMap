package com.erp.db;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

public final class Database implements AutoCloseable {

    private final Connection connection;

    public Database(Path file) {
        this("jdbc:sqlite:" + prepare(file));
    }

    public static Database inMemory() {
        return new Database("jdbc:sqlite::memory:");
    }

    private Database(String url) {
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
