package com.spacesaver.service;

import com.spacesaver.model.ScanProgress;
import com.spacesaver.model.ScanResult;
import com.spacesaver.model.ScanStatus;
import com.spacesaver.repository.FileRepository;
import com.spacesaver.repository.ScanRepository;
import com.spacesaver.scanner.FileScanner;
import com.spacesaver.scanner.ScanStats;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class ScanService {

    private static final Logger LOG = Logger.getLogger(ScanService.class.getName());

    private final FileScanner scanner;
    private final ScanRepository scanRepository;
    private final FileRepository fileRepository;
    private final Clock clock;
    private final AtomicBoolean running = new AtomicBoolean(false);

    public ScanService(FileScanner scanner, ScanRepository scanRepository,
                       FileRepository fileRepository, Clock clock) {
        this.scanner = scanner;
        this.scanRepository = scanRepository;
        this.fileRepository = fileRepository;
        this.clock = clock;
    }

    public ScanResult runScan(Path root, ScanSession session) {
        Objects.requireNonNull(root, "root");
        Objects.requireNonNull(session, "session");
        if (!running.compareAndSet(false, true)) {
            throw new IllegalStateException("A scan is already running.");
        }
        try {
            return doScan(root, session);
        } finally {
            running.set(false);
        }
    }

    private ScanResult doScan(Path root, ScanSession session) {
        Path start = root.toAbsolutePath().normalize();
        if (!Files.isDirectory(start)) {
            throw new IllegalArgumentException("Not a folder: " + start);
        }

        Instant startedAt = clock.instant();
        long scanId = scanRepository.createScan(start.toString(), startedAt);
        LOG.info("Scan " + scanId + " started: " + start);

        ScanStats stats;
        try {
            stats = scanner.scan(start,
                    session::isCancelRequested,
                    batch -> fileRepository.insertBatch(scanId, batch),
                    session::publish);
        } catch (IOException | RuntimeException e) {
            LOG.log(Level.SEVERE, "Scan " + scanId + " failed", e);
            markFailed(scanId, session.progress());
            throw new ScanException("Scan failed: " + e.getMessage(), e);
        }

        ScanStatus status = stats.cancelled() ? ScanStatus.CANCELLED : ScanStatus.COMPLETED;
        if (status != ScanStatus.COMPLETED) {
            fileRepository.deleteForScan(scanId);
        }
        Instant finishedAt = clock.instant();
        scanRepository.finishScan(scanId, status, finishedAt, stats.filesScanned(),
                stats.bytesScanned(), stats.directoriesScanned(), stats.errorCount());
        LOG.info("Scan " + scanId + " " + status + ": " + stats.filesScanned() + " files, "
                + stats.directoriesScanned() + " folders, " + stats.errorCount() + " errors");

        return new ScanResult(scanId, status, stats.filesScanned(), stats.directoriesScanned(),
                stats.bytesScanned(), stats.skippedCount(), stats.errorCount(),
                stats.errorSamples(), Duration.between(startedAt, finishedAt));
    }

    private void markFailed(long scanId, ScanProgress last) {
        try {
            fileRepository.deleteForScan(scanId);
            scanRepository.finishScan(scanId, ScanStatus.FAILED, clock.instant(), last.filesScanned(),
                    last.bytesScanned(), last.directoriesScanned(), last.errorCount());
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Could not mark scan " + scanId + " as failed", e);
        }
    }
}