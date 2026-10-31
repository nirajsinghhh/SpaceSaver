package com.spacesaver.model;

public record ScanProgress(
        long filesScanned,
        long directoriesScanned,
        long bytesScanned,
        long errorCount,
        String currentPath) {

    public static final ScanProgress EMPTY = new ScanProgress(0, 0, 0, 0, "");
}