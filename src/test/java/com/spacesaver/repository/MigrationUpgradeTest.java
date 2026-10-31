package com.spacesaver.repository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MigrationUpgradeTest {

    @TempDir
    Path tempDir;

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
    void upgradesAVersionOneDatabaseAndKeepsExistingData() throws Exception {
        Database database = new Database(tempDir.resolve("upgrade.db"));
        List<Migration> all = MigrationLoader.loadFromClasspath();

        try (Connection connection = database.openConnection()) {
            // Simulate a user who still has the Milestone 1 schema.
            assertEquals(1, MigrationRunner.migrate(connection, all.subList(0, 1)));
            try (Statement st = connection.createStatement()) {
                st.executeUpdate("INSERT INTO scans (root_path, started_at, status) "
                        + "VALUES ('C:\\old', '2026-01-01T00:00:00Z', 'COMPLETED')");
            }

            int latest = all.get(all.size() - 1).version();
            assertEquals(latest, MigrationRunner.migrate(connection, all));

            assertTrue(tableExists(connection, "files"));
            try (Statement st = connection.createStatement();
                 ResultSet rs = st.executeQuery(
                         "SELECT root_path, directories_scanned, error_count FROM scans")) {
                assertTrue(rs.next());
                assertEquals("C:\\old", rs.getString("root_path"));
                assertEquals(0, rs.getInt("directories_scanned"));
                assertEquals(0, rs.getInt("error_count"));
            }
        }
    }
}