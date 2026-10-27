package com.spacesaver.ui;

public enum Screen {
    DASHBOARD("Dashboard", "Overview of your drives and recent scans.", 1),
    SCANNER("Storage Scanner", "Scan drives and folders to analyze disk usage.", 2),
    LARGE_FILES("Large Files", "Find the largest files and folders using the most space.", 3),
    DUPLICATES("Duplicate Finder", "Find identical files, verified by SHA-256 content hashing.", 4),
    CLEANUP("Cleanup", "Review selected files and move them to the Recycle Bin.", 5),
    HISTORY("Scan History", "Track how your storage usage changes over time.", 6),
    SETTINGS("Settings", "Application and storage configuration.", 1);

    private final String title;
    private final String description;
    private final int milestone;

    Screen(String title, String description, int milestone) {
        this.title = title;
        this.description = description;
        this.milestone = milestone;
    }

    public String title() {
        return title;
    }

    public String description() {
        return description;
    }

    public int milestone() {
        return milestone;
    }
}