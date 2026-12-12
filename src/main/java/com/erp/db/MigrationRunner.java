package com.erp.db;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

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

    static List<String> statements(String script) {
        List<String> result = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        char quote = 0;
        for (int i = 0; i < script.length(); i++) {
            char c = script.charAt(i);
            if (quote != 0) {
                current.append(c);
                if (c == quote) {
                    quote = 0;
                }
            } else if (c == '\'' || c == '"') {
                quote = c;
                current.append(c);
            } else if (c == '-' && i + 1 < script.length() && script.charAt(i + 1) == '-') {
                while (i < script.length() && script.charAt(i) != '\n') {
                    i++;
                }
                current.append('\n');
            } else if (c == ';') {
                addStatement(result, current);
            } else {
                current.append(c);
            }
        }
        addStatement(result, current);
        return List.copyOf(result);
    }

    private static void addStatement(List<String> result, StringBuilder current) {
        String sql = current.toString().trim();
        if (!sql.isEmpty()) {
            result.add(sql);
        }
        current.setLength(0);
    }
}
