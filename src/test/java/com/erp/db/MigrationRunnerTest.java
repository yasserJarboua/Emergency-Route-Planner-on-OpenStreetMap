package com.erp.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class MigrationRunnerTest {

    private static List<String> column(Database db, String sql) throws SQLException {
        List<String> values = new ArrayList<>();
        try (Statement st = db.connection().createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                values.add(rs.getString(1));
            }
        }
        return values;
    }

    @Test
    void createsEveryTable() throws SQLException {
        try (Database db = Database.inMemory()) {
            List<String> tables = column(db, "SELECT name FROM sqlite_master WHERE type = 'table'");
            for (String expected : List.of("areas", "nodes", "edges", "stations", "hospitals", "places",
                    "incidents", "dispatch_decisions", "scenarios", "scenario_closures", "scenario_slowdowns")) {
                assertTrue(tables.contains(expected), "missing table " + expected);
            }
        }
    }

    @Test
    void recordsEachScriptInOrder() throws SQLException {
        try (Database db = Database.inMemory()) {
            assertEquals(MigrationRunner.SCRIPTS, column(db, "SELECT script FROM schema_version ORDER BY script"));
        }
    }

    @Test
    void openingTheSameFileTwiceAppliesEachScriptOnce() throws Exception {
        Path file = Files.createTempDirectory("erp-db").resolve("erp.db");
        try (Database first = Database.open(file)) {
            first.connection().createStatement().execute("INSERT INTO areas(name, min_lat, min_lon, max_lat, "
                    + "max_lon, downloaded_at) VALUES ('kept', 0, 0, 1, 1, '2026-11-16T08:00:00Z')");
        }
        try (Database second = Database.open(file)) {
            assertEquals(List.of("kept"), column(second, "SELECT name FROM areas"));
            assertEquals(MigrationRunner.SCRIPTS.size(), column(second, "SELECT script FROM schema_version").size());
        }
    }

    @Test
    void scriptIsCutIntoStatementsAndCommentsAreRemoved() {
        List<String> statements = MigrationRunner.statements(
                "-- a comment\nCREATE TABLE a (x INTEGER); -- trailing\n\nCREATE TABLE b (y TEXT);\n");
        assertEquals(List.of("CREATE TABLE a (x INTEGER)", "CREATE TABLE b (y TEXT)"), statements);
    }

    @Test
    void semicolonsAndDashesInsideQuotesAreKept() {
        List<String> statements = MigrationRunner.statements(
                "INSERT INTO t VALUES ('a;b', 'it''s -- not a comment'); -- real comment\n"
                        + "CREATE TABLE \"x;y\" (z TEXT);");
        assertEquals(List.of("INSERT INTO t VALUES ('a;b', 'it''s -- not a comment')",
                "CREATE TABLE \"x;y\" (z TEXT)"), statements);
    }
}
