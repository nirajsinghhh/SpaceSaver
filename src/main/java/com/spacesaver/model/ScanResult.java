package com.spacesaver.model;

import java.time.Duration;
import java.util.List;

public record ScanResult(
        long scanId,
        ScanStatus status,
        long filesScanned,
        long directoriesScanned,
        long bytesScanned,
        long skippedCount,
        long errorCount,
        List<ScanError> errorSamples,
        Duration duration) {
}