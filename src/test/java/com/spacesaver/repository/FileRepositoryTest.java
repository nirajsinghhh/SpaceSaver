package com.spacesaver.repository;

import com.spacesaver.model.FileRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FileRepositoryTest {

    @TempDir
    Path tempDir;

    private ScanRepository scans;
    private FileRepository files;

    @BeforeEach
    void setUp() {
        Database database = new Database(tempDir.resolve("test.db"));
        database.initialize();
        scans = new ScanRepository(database);
        files = new FileRepository(database);
    }

    private static FileRecord record(String name, long size) {
        return new FileRecord("C:\\data\\" + name, "C:\\data", "txt", size, Instant.parse("2026-01-01T00:00:00Z"));
    }

    @Test
    void insertsBatchAndCountsRows() {
        long scanId = scans.createScan("C:\\data", Instant.parse("2026-01-01T00:00:00Z"));
        files.insertBatch(scanId, List.of(record("a.txt", 1), record("b.txt", 2), record("c.txt", 3)));
        assertEquals(3, files.countForScan(scanId));
    }

    @Test
    void emptyBatchIsNoOp() {
        long scanId = scans.createScan("C:\\data", Instant.parse("2026-01-01T00:00:00Z"));
        files.insertBatch(scanId, List.of());
        assertEquals(0, files.countForScan(scanId));
    }

    @Test
    void deletesOnlyTheGivenScansFiles() {
        long first = scans.createScan("C:\\one", Instant.parse("2026-01-01T00:00:00Z"));
        long second = scans.createScan("C:\\two", Instant.parse("2026-01-02T00:00:00Z"));
        files.insertBatch(first, List.of(record("a.txt", 1), record("b.txt", 2)));
        files.insertBatch(second, List.of(record("c.txt", 3)));

        assertEquals(2, files.deleteForScan(first));

        assertEquals(0, files.countForScan(first));
        assertEquals(1, files.countForScan(second));
    }

    @Test
    void foreignKeyIsEnforcedForUnknownScan() {
        assertThrows(DatabaseException.class, () -> files.insertBatch(999, List.of(record("a.txt", 1))));
    }
}