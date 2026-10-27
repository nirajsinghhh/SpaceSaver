package com.spacesaver.repository;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MigrationLoaderTest {

    @Test
    void loadsInitialMigrationFromClasspath() {
        List<Migration> migrations = MigrationLoader.loadFromClasspath();
        assertFalse(migrations.isEmpty());
        assertEquals(1, migrations.get(0).version());
        assertTrue(migrations.get(0).statements().stream().anyMatch(s -> s.contains("CREATE TABLE scans")));
    }

    @Test
    void parsesVersionAndDescriptionFromFileName() {
        Migration migration = MigrationLoader.parse("V002__add_files_table.sql", "SELECT 1;");
        assertEquals(2, migration.version());
        assertEquals("add files table", migration.description());
    }

    @Test
    void rejectsInvalidFileName() {
        assertThrows(DatabaseException.class, () -> MigrationLoader.parse("init.sql", "SELECT 1;"));
    }

    @Test
    void statementsIgnoreCommentsAndBlankParts() {
        Migration migration = new Migration(1, "x", "-- comment\nCREATE TABLE a (id INTEGER);\n\nCREATE TABLE b (id INTEGER);\n");
        assertEquals(2, migration.statements().size());
    }
}