package com.spacesaver.scanner;

import com.spacesaver.model.ScanError;

import java.util.List;

public record ScanStats(
        boolean cancelled,
        long filesScanned,
        long directoriesScanned,
        long bytesScanned,
        long skippedCount,
        long errorCount,
        List<ScanError> errorSamples) {
}