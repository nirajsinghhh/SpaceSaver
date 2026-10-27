package com.spacesaver.model;

public record DriveInfo(String root, long totalBytes, long freeBytes) {

    public DriveInfo {
        if (totalBytes <= 0) {
            throw new IllegalArgumentException("totalBytes must be positive");
        }
        freeBytes = Math.max(0, Math.min(freeBytes, totalBytes));
    }

    public long usedBytes() {
        return totalBytes - freeBytes;
    }

    public double usedFraction() {
        return (double) usedBytes() / totalBytes;
    }
}