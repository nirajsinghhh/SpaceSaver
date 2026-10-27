package com.spacesaver.model;

import java.time.Instant;

public record ScanSummary(
        long id,
        String rootPath,
        Instant startedAt,
        Instant finishedAt,
        ScanStatus status,
        long filesScanned,
        long bytesScanned) {
}