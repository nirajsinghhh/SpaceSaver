package com.spacesaver.repository;

import com.spacesaver.model.ScanStatus;
import com.spacesaver.model.ScanSummary;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public final class ScanRepository {

    private final Database database;

    public ScanRepository(Database database) {
        this.database = database;
    }

    public List<ScanSummary> findRecent(int limit) {
        if (limit <= 0) {
            throw new IllegalArgumentException("limit must be positive");
        }
        String sql = "SELECT id, root_path, started_at, finished_at, status, files_scanned, bytes_scanned "
                + "FROM scans ORDER BY started_at DESC, id DESC LIMIT ?";
        try (Connection connection = database.openConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                List<ScanSummary> result = new ArrayList<>();
                while (rs.next()) {
                    String finished = rs.getString("finished_at");
                    result.add(new ScanSummary(
                            rs.getLong("id"),
                            rs.getString("root_path"),
                            Instant.parse(rs.getString("started_at")),
                            finished == null ? null : Instant.parse(finished),
                            ScanStatus.valueOf(rs.getString("status")),
                            rs.getLong("files_scanned"),
                            rs.getLong("bytes_scanned")));
                }
                return result;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Failed to load recent scans", e);
        }
    }
}