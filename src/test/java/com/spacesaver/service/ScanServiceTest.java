package com.spacesaver.service;

import com.spacesaver.model.ScanResult;
import com.spacesaver.model.ScanStatus;
import com.spacesaver.model.ScanSummary;
import com.spacesaver.repository.Database;
import com.spacesaver.repository.FileRepository;
import com.spacesaver.repository.ScanRepository;
import com.spacesaver.scanner.FileScanner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScanServiceTest {

    @TempDir
    Path tempDir;

    private ScanRepository scans;
    private FileRepository files;
    private ScanService service;
    private Path root;

    @BeforeEach
    void setUp() throws IOException {
        Database database = new Database(tempDir.resolve("db").resolve("test.db"));
        database.initialize();
        scans = new ScanRepository(database);
        files = new FileRepository(database);
        service = new ScanService(new FileScanner(2), scans, files, Clock.systemUTC());

        root = tempDir.resolve("data");
        Files.createDirectories(root.resolve("sub"));
        Files.write(root.resolve("a.bin"), new byte[100]);
        Files.write(root.resolve("sub").resolve("b.bin"), new byte[50]);
        Files.write(root.resolve("sub").resolve("c.txt"), new byte[7]);
    }

    @Test
    void completedScanIsPersisted() {
        ScanResult result = service.runScan(root, new ScanSession());

        assertEquals(ScanStatus.COMPLETED, result.status());
        assertEquals(3, result.filesScanned());
        assertEquals(2, result.directoriesScanned());
        assertEquals(157, result.bytesScanned());
        assertEquals(0, result.errorCount());
        assertEquals(3, files.countForScan(result.scanId()));

        ScanSummary stored = scans.findById(result.scanId()).orElseThrow();
        assertEquals(ScanStatus.COMPLETED, stored.status());
        assertEquals(3, stored.filesScanned());
        assertEquals(157, stored.bytesScanned());
        assertNotNull(stored.finishedAt());
    }

    @Test
    void cancelledScanDiscardsItsFiles() {
        ScanSession session = new ScanSession();
        session.cancel();

        ScanResult result = service.runScan(root, session);

        assertEquals(ScanStatus.CANCELLED, result.status());
        assertEquals(0, files.countForScan(result.scanId()));
        ScanSummary stored = scans.findById(result.scanId()).orElseThrow();
        assertEquals(ScanStatus.CANCELLED, stored.status());
        assertNotNull(stored.finishedAt());
    }

    @Test
    void invalidRootIsRejectedWithoutCreatingAScan() {
        assertThrows(IllegalArgumentException.class,
                () -> service.runScan(tempDir.resolve("missing"), new ScanSession()));
        assertTrue(scans.findRecent(5).isEmpty());
    }

    @Test
    void anotherScanCanRunAfterTheFirstFinishes() {
        service.runScan(root, new ScanSession());
        ScanResult second = service.runScan(root, new ScanSession());

        assertEquals(ScanStatus.COMPLETED, second.status());
        assertEquals(2, scans.findRecent(5).size());
    }
}