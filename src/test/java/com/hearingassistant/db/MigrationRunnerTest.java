package com.hearingassistant.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;

import org.junit.jupiter.api.Test;

class MigrationRunnerTest {

    @Test
    void appliesAllScriptsOnceAndIsIdempotent() {
        try (Database db = Database.inMemory()) {
            MigrationRunner runner = new MigrationRunner(db);

            assertEquals(MigrationRunner.SCRIPTS, runner.migrate());
            assertTrue(runner.migrate().isEmpty(), "second run must apply nothing");
            assertEquals(2, runner.currentVersion());
        }
    }

    @Test
    void seedsMasterData() {
        try (Database db = Database.inMemory()) {
            new MigrationRunner(db).migrate();

            assertEquals(3, count(db, "priorities"));
            assertEquals(7, count(db, "rule_categories"));
            assertTrue(count(db, "ambiguity_rules") >= 15);
        }
    }

    @Test
    void enforcesForeignKeys() {
        try (Database db = Database.inMemory()) {
            new MigrationRunner(db).migrate();

            // document_version_id 999 does not exist, so the insert must be rejected.
            assertThrows(DataAccessException.class, () -> db.inTransaction(conn -> {
                try (Statement st = conn.createStatement()) {
                    return st.executeUpdate(
                            "INSERT INTO analysis_runs (document_version_id, generator) VALUES (999, 'TEMPLATE')");
                }
            }));
        }
    }

    @Test
    void splitsStatementsAtLineEndSemicolons() {
        String script = """
                -- comment line
                CREATE TABLE a (id INTEGER);

                INSERT INTO a VALUES
                    (1);
                """;
        assertEquals(List.of("CREATE TABLE a (id INTEGER);", "INSERT INTO a VALUES\n    (1);"),
                MigrationRunner.splitStatements(script));
    }

    private static int count(Database db, String table) {
        return db.inTransaction(conn -> {
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM " + table)) {
                rs.next();
                return rs.getInt(1);
            }
        });
    }
}
