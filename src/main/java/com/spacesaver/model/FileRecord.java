package com.spacesaver.model;

import java.time.Instant;

public record FileRecord(
        String path,
        String parentPath,
        String extension,
        long sizeBytes,
        Instant modifiedAt) {
}