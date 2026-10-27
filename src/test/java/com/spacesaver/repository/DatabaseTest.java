package com.spacesaver.repository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DatabaseTest {

    @TempDir
    Path tempDir;

    private static int latestVersion() {
        return MigrationLoader.loadFromClasspath().stream().mapToInt(Migration::version).max().orElseThrow();
    }

    private static boolean tableExists(Connection connection, String name) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = ?")) {
            ps.setString(1, name);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    @Test
    void initializeCreatesDatabaseFileAndSchema() throws Exception {
        Database database = new Database(tempDir.resolve("nested").resolve("test.db"));

        int version = database.initialize();

        assertEquals(latestVersion(), version);
        assertTrue(Files.exists(database.file()));
        try (Connection connection = database.openConnection()) {
            assertTrue(tableExists(connection, "scans"));
            assertTrue(tableExists(connection, "app_settings"));
            assertTrue(tableExists(connection, "schema_migrations"));
        }
    }

    @Test
    void initializeIsIdempotent() throws Exception {
        Database database = new Database(tempDir.resolve("test.db"));
        int first = database.initialize();
        int second = database.initialize();
        assertEquals(first, second);

        try (Connection connection = database.openConnection();
             Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM schema_migrations")) {
            assertTrue(rs.next());
            assertEquals(MigrationLoader.loadFromClasspath().size(), rs.getInt(1));
        }
    }

    @Test
    void failedMigrationIsRolledBack() throws Exception {
        Database database = new Database(tempDir.resolve("rollback.db"));
        List<Migration> migrations = List.of(
                new Migration(1, "ok", "CREATE TABLE a (id INTEGER);"),
                new Migration(2, "bad", "CREATE TABLE b (id INTEGER); CREATE TABLE a (id INTEGER);"));

        try (Connection connection = database.openConnection()) {
            assertThrows(SQLException.class, () -> MigrationRunner.migrate(connection, migrations));
            assertEquals(1, MigrationRunner.currentVersion(connection));
            assertTrue(tableExists(connection, "a"));
            assertFalse(tableExists(connection, "b"));
        }
    }

    @Test
    void rejectsDatabaseNewerThanApplication() throws Exception {
        Database database = new Database(tempDir.resolve("newer.db"));
        try (Connection connection = database.openConnection()) {
            MigrationRunner.migrate(connection, List.of(new Migration(1, "ok", "CREATE TABLE a (id INTEGER);")));
            assertThrows(DatabaseException.class, () -> MigrationRunner.migrate(connection, List.of()));
        }
    }
}