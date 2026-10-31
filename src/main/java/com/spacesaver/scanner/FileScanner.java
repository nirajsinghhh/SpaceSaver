package com.spacesaver.scanner;

import com.spacesaver.model.FileRecord;
import com.spacesaver.model.ScanError;
import com.spacesaver.model.ScanProgress;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileVisitOption;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.NotDirectoryException;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public final class FileScanner {

    public static final int DEFAULT_BATCH_SIZE = 2_000;
    public static final int MAX_ERROR_SAMPLES = 200;
    private static final long PROGRESS_INTERVAL_NANOS = 100_000_000L; // 100 ms

    private final int batchSize;

    public FileScanner() {
        this(DEFAULT_BATCH_SIZE);
    }

    public FileScanner(int batchSize) {
        if (batchSize <= 0) {
            throw new IllegalArgumentException("batchSize must be positive");
        }
        this.batchSize = batchSize;
    }

    /**
     * @param root             directory to scan
     * @param cancelRequested  polled frequently; return true to stop as soon as possible
     * @param sink             receives immutable batches of files (called on the scanning thread)
     * @param progressListener receives throttled progress snapshots (called on the scanning thread)
     * @throws IOException if the root is not a readable directory
     */
    public ScanStats scan(Path root,
                          BooleanSupplier cancelRequested,
                          Consumer<List<FileRecord>> sink,
                          Consumer<ScanProgress> progressListener) throws IOException {
        Objects.requireNonNull(root, "root");
        Objects.requireNonNull(cancelRequested, "cancelRequested");
        Objects.requireNonNull(sink, "sink");
        Objects.requireNonNull(progressListener, "progressListener");

        Path start = root.toAbsolutePath().normalize();
        if (!Files.isDirectory(start)) {
            throw new NotDirectoryException(start.toString());
        }
        ScanVisitor visitor = new ScanVisitor(start, cancelRequested, sink, progressListener);
        // Empty option set = do NOT follow symbolic links.
        Files.walkFileTree(start, EnumSet.noneOf(FileVisitOption.class), Integer.MAX_VALUE, visitor);
        return visitor.finish();
    }

    static String extensionOf(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static String describe(IOException e) {
        if (e instanceof AccessDeniedException) {
            return "Access denied";
        }
        if (e instanceof NoSuchFileException) {
            return "File disappeared during scan";
        }
        return e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage());
    }

    private final class ScanVisitor extends SimpleFileVisitor<Path> {

        private final Path start;
        private final BooleanSupplier cancelRequested;
        private final Consumer<List<FileRecord>> sink;
        private final Consumer<ScanProgress> progressListener;
        private final List<FileRecord> batch = new ArrayList<>(batchSize);
        private final List<ScanError> errorSamples = new ArrayList<>();

        private long files;
        private long directories;
        private long bytes;
        private long skipped;
        private long errors;
        private boolean cancelled;
        private Path current;
        private long lastPublishNanos = System.nanoTime();

        ScanVisitor(Path start, BooleanSupplier cancelRequested,
                    Consumer<List<FileRecord>> sink, Consumer<ScanProgress> progressListener) {
            this.start = start;
            this.cancelRequested = cancelRequested;
            this.sink = sink;
            this.progressListener = progressListener;
        }

        @Override
        public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
            if (isCancelled()) {
                return FileVisitResult.TERMINATE;
            }
            // Windows junctions are reported as "other"; symlinked dirs as symbolic links.
            if (!dir.equals(start) && (attrs.isOther() || attrs.isSymbolicLink())) {
                skipped++;
                return FileVisitResult.SKIP_SUBTREE;
            }
            directories++;
            current = dir;
            maybePublish();
            return FileVisitResult.CONTINUE;
        }

        @Override
        public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
            if (isCancelled()) {
                return FileVisitResult.TERMINATE;
            }
            if (!attrs.isRegularFile()) {      // symlinks, reparse points, devices
                skipped++;
                return FileVisitResult.CONTINUE;
            }
            Path parent = file.getParent();
            Path name = file.getFileName();
            String fileName = name == null ? file.toString() : name.toString();
            batch.add(new FileRecord(
                    file.toString(),
                    parent == null ? "" : parent.toString(),
                    extensionOf(fileName),
                    attrs.size(),
                    attrs.lastModifiedTime().toInstant()));
            files++;
            bytes += attrs.size();
            current = file;
            if (batch.size() >= batchSize) {
                flush();
            }
            maybePublish();
            return FileVisitResult.CONTINUE;
        }

        @Override
        public FileVisitResult visitFileFailed(Path file, IOException exc) {
            recordError(file, exc);
            return FileVisitResult.CONTINUE;
        }

        @Override
        public FileVisitResult postVisitDirectory(Path dir, IOException exc) {
            if (exc != null) {
                recordError(dir, exc);
            }
            return FileVisitResult.CONTINUE;
        }

        ScanStats finish() {
            if (!cancelled) {
                flush();
            }
            progressListener.accept(snapshot());
            return new ScanStats(cancelled, files, directories, bytes, skipped, errors,
                    List.copyOf(errorSamples));
        }

        private boolean isCancelled() {
            if (!cancelled
                    && (cancelRequested.getAsBoolean() || Thread.currentThread().isInterrupted())) {
                cancelled = true;
            }
            return cancelled;
        }

        private void flush() {
            if (!batch.isEmpty()) {
                sink.accept(List.copyOf(batch));
                batch.clear();
            }
        }

        private void recordError(Path path, IOException exc) {
            errors++;
            if (errorSamples.size() < MAX_ERROR_SAMPLES) {
                errorSamples.add(new ScanError(path.toString(), describe(exc)));
            }
        }

        private void maybePublish() {
            long now = System.nanoTime();
            if (now - lastPublishNanos >= PROGRESS_INTERVAL_NANOS) {
                lastPublishNanos = now;
                progressListener.accept(snapshot());
            }
        }

        private ScanProgress snapshot() {
            return new ScanProgress(files, directories, bytes, errors,
                    current == null ? "" : current.toString());
        }
    }
}