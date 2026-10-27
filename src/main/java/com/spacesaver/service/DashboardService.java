package com.spacesaver.service;

import com.spacesaver.model.DriveInfo;
import com.spacesaver.model.ScanSummary;
import com.spacesaver.repository.ScanRepository;

import java.util.List;

public final class DashboardService {

    public record Snapshot(List<DriveInfo> drives, List<ScanSummary> recentScans) {
    }

    private static final int RECENT_SCAN_LIMIT = 5;

    private final DriveService driveService;
    private final ScanRepository scanRepository;

    public DashboardService(DriveService driveService, ScanRepository scanRepository) {
        this.driveService = driveService;
        this.scanRepository = scanRepository;
    }

    public Snapshot load() {
        return new Snapshot(driveService.listDrives(), scanRepository.findRecent(RECENT_SCAN_LIMIT));
    }
}