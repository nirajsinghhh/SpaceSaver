package com.spacesaver.repository;

import com.spacesaver.model.FileRecord;
import com.spacesaver.model.ScanStatus;
import com.spacesaver.model.ScanSummary;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScanRepositoryWriteTest {

    private static final Instant T0 = Instant.parse("2026-02-01T10:00:00Z");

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

    @Test
    void createsRunningScanAndFinishesIt() {
        long id = scans.createScan("C:\\data", T0);

        ScanSummary running = scans.findById(id).orElseThrow();
        assertEquals(ScanStatus.RUNNING, running.status());
        assertNull(running.finishedAt());
        assertEquals("C:\\data", running.rootPath());

        scans.finishScan(id, ScanStatus.COMPLETED, T0.plusSeconds(5), 10, 2048, 3, 1);

        ScanSummary done = scans.findById(id).orElseThrow();
        assertEquals(ScanStatus.COMPLETED, done.status());
        assertEquals(10, done.filesScanned());
        assertEquals(2048, done.bytesScanned());
        assertEquals(T0.plusSeconds(5), done.finishedAt());
    }

    @Test
    void findByIdReturnsEmptyForUnknownId() {
        assertTrue(scans.findById(12345).isEmpty());
    }

    @Test
    void staleRunningScansAreFailedAndTheirFilesRemoved() {
        long stale = scans.createScan("C:\\stale", T0);
        long done = scans.createScan("C:\\done", T0.plusSeconds(1));
        scans.finishScan(done, ScanStatus.COMPLETED, T0.plusSeconds(2), 1, 1, 1, 0);
        FileRecord file = new FileRecord("C:\\x\\a.txt", "C:\\x", "txt", 1, T0);
        files.insertBatch(stale, List.of(file));
        files.insertBatch(done, List.of(file));

        int changed = scans.failStaleRunningScans(T0.plusSeconds(60));

        assertEquals(1, changed);
        assertEquals(ScanStatus.FAILED, scans.findById(stale).orElseThrow().status());
        assertEquals(ScanStatus.COMPLETED, scans.findById(done).orElseThrow().status());
        assertEquals(0, files.countForScan(stale));
        assertEquals(1, files.countForScan(done));
    }

    @Test
    void recentScansAreOrderedByStartTime() {
        long first = scans.createScan("C:\\first", T0);
        long second = scans.createScan("C:\\second", T0.plusMillis(1));   // differs only by milliseconds

        List<ScanSummary> recent = scans.findRecent(5);

        assertEquals(second, recent.get(0).id());
        assertEquals(first, recent.get(1).id());
    }
}