package com.spacesaver.repository;

import com.spacesaver.model.ScanStatus;
import com.spacesaver.model.ScanSummary;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class ScanRepository {

    private static final DateTimeFormatter TIMESTAMP =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC);

    private static final String SELECT_SCANS =
            "SELECT id, root_path, started_at, finished_at, status, files_scanned, bytes_scanned FROM scans";

    private final Database database;

    public ScanRepository(Database database) {
        this.database = database;
    }

    static String format(Instant instant) {
        return TIMESTAMP.format(instant);
    }

    public List<ScanSummary> findRecent(int limit) {
        if (limit <= 0) {
            throw new IllegalArgumentException("limit must be positive");
        }
        String sql = SELECT_SCANS + " ORDER BY started_at DESC, id DESC LIMIT ?";
        try (Connection connection = database.openConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                List<ScanSummary> result = new ArrayList<>();
                while (rs.next()) {
                    result.add(map(rs));
                }
                return result;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Failed to load recent scans", e);
        }
    }

    public Optional<ScanSummary> findById(long id) {
        String sql = SELECT_SCANS + " WHERE id = ?";
        try (Connection connection = database.openConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseException("Failed to load scan " + id, e);
        }
    }

    public long createScan(String rootPath, Instant startedAt) {
        String sql = "INSERT INTO scans (root_path, started_at, status) VALUES (?, ?, 'RUNNING')";
        try (Connection connection = database.openConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, rootPath);
            ps.setString(2, format(startedAt));
            ps.executeUpdate();
            try (Statement st = connection.createStatement();
                 ResultSet rs = st.executeQuery("SELECT last_insert_rowid()")) {
                if (!rs.next()) {
                    throw new DatabaseException("Could not read generated scan id");
                }
                return rs.getLong(1);
            }
        } catch (SQLException e) {
            throw new DatabaseException("Failed to create scan for " + rootPath, e);
        }
    }

    public void finishScan(long id, ScanStatus status, Instant finishedAt, long filesScanned,
                           long bytesScanned, long directoriesScanned, long errorCount) {
        String sql = "UPDATE scans SET status = ?, finished_at = ?, files_scanned = ?, "
                + "bytes_scanned = ?, directories_scanned = ?, error_count = ? WHERE id = ?";
        try (Connection connection = database.openConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setString(2, format(finishedAt));
            ps.setLong(3, filesScanned);
            ps.setLong(4, bytesScanned);
            ps.setLong(5, directoriesScanned);
            ps.setLong(6, errorCount);
            ps.setLong(7, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Failed to finish scan " + id, e);
        }
    }

    public int failStaleRunningScans(Instant now) {
        String deleteFiles = "DELETE FROM files WHERE scan_id IN (SELECT id FROM scans WHERE status = 'RUNNING')";
        String markFailed = "UPDATE scans SET status = 'FAILED', finished_at = ? WHERE status = 'RUNNING'";
        try (Connection connection = database.openConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement delete = connection.prepareStatement(deleteFiles);
                 PreparedStatement update = connection.prepareStatement(markFailed)) {
                delete.executeUpdate();
                update.setString(1, format(now));
                int count = update.executeUpdate();
                connection.commit();
                return count;
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Failed to clean up interrupted scans", e);
        }
    }

    private static ScanSummary map(ResultSet rs) throws SQLException {
        String finished = rs.getString("finished_at");
        return new ScanSummary(
                rs.getLong("id"),
                rs.getString("root_path"),
                Instant.parse(rs.getString("started_at")),
                finished == null ? null : Instant.parse(finished),
                ScanStatus.valueOf(rs.getString("status")),
                rs.getLong("files_scanned"),
                rs.getLong("bytes_scanned"));
    }
}