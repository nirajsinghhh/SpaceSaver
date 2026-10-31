package com.spacesaver.repository;

import com.spacesaver.model.FileRecord;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

public final class FileRepository {

    private static final String INSERT_SQL =
            "INSERT INTO files (scan_id, path, parent_path, extension, size_bytes, modified_at) "
                    + "VALUES (?, ?, ?, ?, ?, ?)";

    private final Database database;

    public FileRepository(Database database) {
        this.database = database;
    }

    public void insertBatch(long scanId, List<FileRecord> batch) {
        if (batch.isEmpty()) {
            return;
        }
        try (Connection connection = database.openConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement ps = connection.prepareStatement(INSERT_SQL)) {
                for (FileRecord file : batch) {
                    ps.setLong(1, scanId);
                    ps.setString(2, file.path());
                    ps.setString(3, file.parentPath());
                    ps.setString(4, file.extension());
                    ps.setLong(5, file.sizeBytes());
                    ps.setString(6, file.modifiedAt().toString());
                    ps.addBatch();
                }
                ps.executeBatch();
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Failed to insert " + batch.size() + " files for scan " + scanId, e);
        }
    }

    public long countForScan(long scanId) {
        String sql = "SELECT COUNT(*) FROM files WHERE scan_id = ?";
        try (Connection connection = database.openConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, scanId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : 0;
            }
        } catch (SQLException e) {
            throw new DatabaseException("Failed to count files for scan " + scanId, e);
        }
    }

    public int deleteForScan(long scanId) {
        String sql = "DELETE FROM files WHERE scan_id = ?";
        try (Connection connection = database.openConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, scanId);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException("Failed to delete files for scan " + scanId, e);
        }
    }
}