package com.spacesaver.scanner;

import com.spacesaver.model.FileRecord;
import com.spacesaver.model.ScanProgress;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class FileScannerTest {

    @TempDir
    Path tempDir;

    private static void write(Path file, int size) throws IOException {
        Files.createDirectories(file.getParent());
        Files.write(file, new byte[size]);
    }

    @Test
    void countsFilesDirectoriesAndBytes() throws IOException {
        Path root = tempDir.resolve("root");
        write(root.resolve("a.txt"), 5);
        write(root.resolve("sub").resolve("b.TXT"), 10);
        write(root.resolve("sub").resolve("deep").resolve("c"), 0);

        List<FileRecord> records = new ArrayList<>();
        ScanStats stats = new FileScanner().scan(root, () -> false, records::addAll, p -> { });

        assertFalse(stats.cancelled());
        assertEquals(3, stats.filesScanned());
        assertEquals(3, stats.directoriesScanned());
        assertEquals(15, stats.bytesScanned());
        assertEquals(0, stats.errorCount());
        assertEquals(0, stats.skippedCount());
        assertEquals(3, records.size());
        assertEquals(List.of("", "txt", "txt"),
                records.stream().map(FileRecord::extension).sorted().toList());
        String rootText = root.toAbsolutePath().normalize().toString();
        assertTrue(records.stream().anyMatch(r -> r.path().endsWith("a.txt") && r.parentPath().equals(rootText)));
    }

    @Test
    void flushesInBatchesOfTheConfiguredSize() throws IOException {
        Path root = tempDir.resolve("root");
        for (int i = 0; i < 5; i++) {
            write(root.resolve("f" + i + ".dat"), 1);
        }
        List<Integer> batchSizes = new ArrayList<>();

        new FileScanner(2).scan(root, () -> false, batch -> batchSizes.add(batch.size()), p -> { });

        assertEquals(List.of(2, 2, 1), batchSizes);
    }

    @Test
    void stopsWhenCancelled() throws IOException {
        Path root = tempDir.resolve("root");
        for (int i = 0; i < 10; i++) {
            write(root.resolve("f" + i + ".dat"), 1);
        }
        AtomicBoolean cancel = new AtomicBoolean(false);

        ScanStats stats = new FileScanner(1).scan(root, cancel::get,
                batch -> cancel.set(true), p -> { });

        assertTrue(stats.cancelled());
        assertTrue(stats.filesScanned() < 10);
    }

    @Test
    void publishesFinalProgress() throws IOException {
        Path root = tempDir.resolve("root");
        write(root.resolve("a.bin"), 4);
        write(root.resolve("b.bin"), 6);
        List<ScanProgress> published = new ArrayList<>();

        new FileScanner().scan(root, () -> false, batch -> { }, published::add);

        ScanProgress last = published.get(published.size() - 1);
        assertEquals(2, last.filesScanned());
        assertEquals(10, last.bytesScanned());
    }

    @Test
    void rejectsMissingRoot() {
        assertThrows(IOException.class, () -> new FileScanner()
                .scan(tempDir.resolve("missing"), () -> false, b -> { }, p -> { }));
    }

    @Test
    void doesNotFollowSymbolicLinks() throws IOException {
        Path root = tempDir.resolve("root");
        Path outside = tempDir.resolve("outside");
        write(root.resolve("a.txt"), 1);
        write(outside.resolve("x.bin"), 100);
        try {
            Files.createSymbolicLink(root.resolve("link"), outside);
        } catch (UnsupportedOperationException | IOException e) {
            assumeTrue(false, "Symbolic links are not available here: " + e);
        }

        ScanStats stats = new FileScanner().scan(root, () -> false, b -> { }, p -> { });

        assertEquals(1, stats.filesScanned());
        assertEquals(1, stats.skippedCount());
    }

    @Test
    void extractsLowerCaseExtensions() {
        assertEquals("txt", FileScanner.extensionOf("a.TXT"));
        assertEquals("gz", FileScanner.extensionOf("archive.tar.gz"));
        assertEquals("", FileScanner.extensionOf("noext"));
        assertEquals("", FileScanner.extensionOf("trailing."));
        assertEquals("gitignore", FileScanner.extensionOf(".gitignore"));
    }
}