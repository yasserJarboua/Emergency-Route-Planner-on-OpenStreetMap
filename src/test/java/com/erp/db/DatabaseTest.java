package com.erp.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.ResultSet;
import java.sql.Statement;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class DatabaseTest {

    @Test
    void openingTheSameFileAgainGivesTheSameInstance(@TempDir Path folder) {
        Path file = folder.resolve("erp.db");
        try (Database first = Database.open(file)) {
            assertSame(first, Database.open(file));
            assertSame(first, Database.open(folder.resolve(".").resolve("erp.db")));
            assertSame(first, Database.instance());
        }
    }

    @Test
    void aSecondFileCannotBeOpenedWhileTheFirstIsOpen(@TempDir Path folder) {
        try (Database ignored = Database.open(folder.resolve("first.db"))) {
            IllegalStateException refused = assertThrows(IllegalStateException.class,
                    () -> Database.open(folder.resolve("second.db")));
            assertTrue(refused.getMessage().contains("first.db"), refused.getMessage());
        }
    }

    @Test
    void closingReleasesTheInstanceSoTheFileCanBeOpenedAgain(@TempDir Path folder) throws Exception {
        Path file = folder.resolve("erp.db");
        Database first = Database.open(file);
        try (Statement st = first.connection().createStatement()) {
            st.execute("INSERT INTO areas(name, min_lat, min_lon, max_lat, max_lon, downloaded_at) "
                    + "VALUES ('kept', 0, 0, 1, 1, '2026-12-13T08:00:00Z')");
        }
        first.close();
        assertThrows(IllegalStateException.class, Database::instance);

        try (Database second = Database.open(file);
             Statement st = second.connection().createStatement();
             ResultSet rows = st.executeQuery("SELECT name FROM areas")) {
            assertNotSame(first, second);
            assertTrue(rows.next());
            assertEquals("kept", rows.getString(1));
        }
    }

    @Test
    void anotherFileCanBeOpenedOnceTheFirstIsClosed(@TempDir Path folder) {
        Database.open(folder.resolve("first.db")).close();
        try (Database second = Database.open(folder.resolve("second.db"))) {
            assertSame(second, Database.instance());
        }
    }

    @Test
    void inMemoryDatabasesForTestsAreSeparateFromTheSharedOne(@TempDir Path folder) {
        try (Database shared = Database.open(folder.resolve("erp.db"));
             Database scratch = Database.inMemory()) {
            assertNotSame(shared, scratch);
            assertSame(shared, Database.instance());
        }
        assertThrows(IllegalStateException.class, Database::instance);
    }
}
