package com.spacesaver.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class MigrationRunner {

    private MigrationRunner() {
    }

    public static int migrate(Connection connection, List<Migration> migrations) throws SQLException {
        Set<Integer> seen = new HashSet<>();
        for (Migration m : migrations) {
            if (!seen.add(m.version())) {
                throw new IllegalArgumentException("Duplicate migration version: " + m.version());
            }
        }

        connection.setAutoCommit(true);
        try (Statement st = connection.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS schema_migrations ("
                    + "version INTEGER PRIMARY KEY, "
                    + "description TEXT NOT NULL, "
                    + "applied_at TEXT NOT NULL)");
        }

        int current = currentVersion(connection);
        int latest = migrations.stream().mapToInt(Migration::version).max().orElse(0);
        if (current > latest) {
            throw new DatabaseException("Database schema version " + current
                    + " is newer than this application supports (" + latest + "). "
                    + "Please install a newer version of SpaceSaver.");
        }

        List<Migration> pending = migrations.stream()
                .filter(m -> m.version() > current)
                .sorted(Comparator.comparingInt(Migration::version))
                .toList();
        for (Migration migration : pending) {
            apply(connection, migration);
        }
        return currentVersion(connection);
    }

    public static int currentVersion(Connection connection) throws SQLException {
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(version), 0) FROM schema_migrations")) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }

    private static void apply(Connection connection, Migration migration) throws SQLException {
        connection.setAutoCommit(false);
        try {
            try (Statement st = connection.createStatement()) {
                for (String sql : migration.statements()) {
                    st.execute(sql);
                }
            }
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO schema_migrations (version, description, applied_at) VALUES (?, ?, ?)")) {
                ps.setInt(1, migration.version());
                ps.setString(2, migration.description());
                ps.setString(3, Instant.now().toString());
                ps.executeUpdate();
            }
            connection.commit();
        } catch (SQLException | RuntimeException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(true);
        }
    }
}