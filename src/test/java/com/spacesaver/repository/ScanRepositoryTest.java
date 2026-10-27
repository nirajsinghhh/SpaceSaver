package com.spacesaver.repository;

import com.spacesaver.model.ScanStatus;
import com.spacesaver.model.ScanSummary;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScanRepositoryTest {

    @TempDir
    Path tempDir;

    private static void insert(Connection connection, String root, String startedAt, long files, long bytes)
            throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO scans (root_path, started_at, finished_at, status, files_scanned, bytes_scanned) "
                        + "VALUES (?, ?, ?, 'COMPLETED', ?, ?)")) {
            ps.setString(1, root);
            ps.setString(2, startedAt);
            ps.setString(3, startedAt);
            ps.setLong(4, files);
            ps.setLong(5, bytes);
            ps.executeUpdate();
        }
    }

    @Test
    void returnsEmptyListWhenNoScansExist() {
        Database database = new Database(tempDir.resolve("empty.db"));
        database.initialize();
        assertTrue(new ScanRepository(database).findRecent(5).isEmpty());
    }

    @Test
    void returnsNewestScansFirstAndHonorsLimit() throws Exception {
        Database database = new Database(tempDir.resolve("scans.db"));
        database.initialize();
        try (Connection connection = database.openConnection()) {
            insert(connection, "C:\\one", "2026-01-01T10:00:00Z", 10, 100);
            insert(connection, "C:\\three", "2026-01-03T10:00:00Z", 30, 300);
            insert(connection, "C:\\two", "2026-01-02T10:00:00Z", 20, 200);
        }

        List<ScanSummary> recent = new ScanRepository(database).findRecent(2);

        assertEquals(2, recent.size());
        assertEquals("C:\\three", recent.get(0).rootPath());
        assertEquals("C:\\two", recent.get(1).rootPath());
        assertEquals(Instant.parse("2026-01-03T10:00:00Z"), recent.get(0).startedAt());
        assertEquals(ScanStatus.COMPLETED, recent.get(0).status());
        assertEquals(300, recent.get(0).bytesScanned());
    }

    @Test
    void rejectsNonPositiveLimit() {
        Database database = new Database(tempDir.resolve("limit.db"));
        database.initialize();
        assertThrows(IllegalArgumentException.class, () -> new ScanRepository(database).findRecent(0));
    }
}