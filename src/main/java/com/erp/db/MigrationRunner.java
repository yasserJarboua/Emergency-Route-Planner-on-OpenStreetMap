package com.erp.db;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

/**
 * Applies the numbered SQL scripts of src/main/resources/db/migration, in order,
 * each one only once.
 *
 * The table schema_version remembers which scripts have run. To change the schema,
 * never edit an old script: add a new one and add its name to SCRIPTS.
 */
public final class MigrationRunner {

    static final List<String> SCRIPTS = List.of(
            "V001__areas_nodes_edges.sql",
            "V002__stations_hospitals.sql",
            "V003__incidents_decisions.sql",
            "V004__scenarios.sql");

    private MigrationRunner() {}

    public static void migrate(Connection c) throws SQLException {
        try (Statement st = c.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS schema_version ("
                    + "script TEXT PRIMARY KEY, applied_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP)");
        }
        for (String script : SCRIPTS) {
            if (alreadyApplied(c, script)) {
                continue;
            }
            // One transaction per script: it is applied completely or not at all.
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                for (String sql : statements(read(script))) {
                    st.execute(sql);
                }
                try (PreparedStatement ps = c.prepareStatement("INSERT INTO schema_version(script) VALUES (?)")) {
                    ps.setString(1, script);
                    ps.executeUpdate();
                }
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw new SQLException("Migration " + script + " failed: " + e.getMessage(), e);
            } finally {
                c.setAutoCommit(true);
            }
        }
    }

    private static boolean alreadyApplied(Connection c, String script) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM schema_version WHERE script = ?")) {
            ps.setString(1, script);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private static String read(String script) throws SQLException {
        try (InputStream in = MigrationRunner.class.getResourceAsStream("/db/migration/" + script)) {
            if (in == null) {
                throw new SQLException("Migration script not found: " + script);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new SQLException("Cannot read migration script " + script, e);
        }
    }

    /** Removes "--" comments and cuts the script at each semicolon. */
    static List<String> statements(String script) {
        StringBuilder withoutComments = new StringBuilder();
        for (String line : script.split("\n")) {
            int comment = line.indexOf("--");
            withoutComments.append(comment >= 0 ? line.substring(0, comment) : line).append('\n');
        }
        return java.util.Arrays.stream(withoutComments.toString().split(";"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
    }
}
