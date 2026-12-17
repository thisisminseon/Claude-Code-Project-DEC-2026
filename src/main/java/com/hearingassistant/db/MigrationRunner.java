package com.hearingassistant.db;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Minimal schema migration runner (Flyway-style file naming, no extra dependency).
 *
 * <p>Rules:
 * <ul>
 *   <li>Scripts live in {@code src/main/resources/db/migration} and are named {@code V<n>__<description>.sql}.</li>
 *   <li>Register every new script in {@link #SCRIPTS}. Never edit a script that has already been applied.</li>
 *   <li>Each statement must end with ";" at the end of a line.</li>
 * </ul>
 */
public final class MigrationRunner {

    /** Migration scripts in the order they must be applied. */
    static final List<String> SCRIPTS = List.of(
            "V1__create_tables.sql",
            "V2__seed_master_data.sql");

    private static final String RESOURCE_DIR = "/db/migration/";
    private static final Pattern SCRIPT_NAME = Pattern.compile("^V(\\d+)__.+\\.sql$");

    private final Database database;

    public MigrationRunner(Database database) {
        this.database = database;
    }

    /**
     * Applies all pending migrations in a single transaction.
     *
     * @return names of the scripts applied by this call (empty when the schema is up to date)
     */
    public List<String> migrate() {
        return database.inTransaction(connection -> {
            createVersionTable(connection);
            Set<Integer> applied = appliedVersions(connection);
            List<String> newlyApplied = new ArrayList<>();
            for (String script : SCRIPTS) {
                int version = versionOf(script);
                if (applied.contains(version)) {
                    continue;
                }
                apply(connection, script, version);
                newlyApplied.add(script);
            }
            return newlyApplied;
        });
    }

    /** Returns the highest applied version, or 0 for an empty database. */
    public int currentVersion() {
        return database.inTransaction(connection -> {
            createVersionTable(connection);
            try (Statement st = connection.createStatement();
                 ResultSet rs = st.executeQuery("SELECT COALESCE(MAX(version), 0) FROM schema_version")) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        });
    }

    private static void createVersionTable(Connection connection) throws SQLException {
        try (Statement st = connection.createStatement()) {
            st.execute("""
                    CREATE TABLE IF NOT EXISTS schema_version (
                        version     INTEGER PRIMARY KEY,
                        script      TEXT    NOT NULL,
                        applied_at  TEXT    NOT NULL DEFAULT (datetime('now', 'localtime'))
                    )""");
        }
    }

    private static Set<Integer> appliedVersions(Connection connection) throws SQLException {
        Set<Integer> versions = new HashSet<>();
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT version FROM schema_version")) {
            while (rs.next()) {
                versions.add(rs.getInt(1));
            }
        }
        return versions;
    }

    private static void apply(Connection connection, String script, int version) throws SQLException {
        try (Statement st = connection.createStatement()) {
            for (String sql : splitStatements(readScript(script))) {
                st.execute(sql);
            }
        }
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO schema_version (version, script) VALUES (?, ?)")) {
            ps.setInt(1, version);
            ps.setString(2, script);
            ps.executeUpdate();
        }
    }

    static int versionOf(String script) {
        Matcher m = SCRIPT_NAME.matcher(script);
        if (!m.matches()) {
            throw new IllegalStateException("Invalid migration script name: " + script);
        }
        return Integer.parseInt(m.group(1));
    }

    private static String readScript(String script) {
        try (InputStream in = MigrationRunner.class.getResourceAsStream(RESOURCE_DIR + script)) {
            if (in == null) {
                throw new IllegalStateException("Migration script not found on classpath: " + script);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read migration script: " + script, e);
        }
    }

    /**
     * Splits a script into statements. Full-line "--" comments are dropped and a statement ends
     * at a line whose last character is ";". This keeps the splitter simple and predictable.
     */
    static List<String> splitStatements(String script) {
        List<String> statements = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String line : script.split("\\R")) {
            String trimmed = line.strip();
            if (trimmed.isEmpty() || trimmed.startsWith("--")) {
                continue;
            }
            current.append(line).append('\n');
            if (trimmed.endsWith(";")) {
                statements.add(current.toString().strip());
                current.setLength(0);
            }
        }
        if (!current.isEmpty() && !current.toString().isBlank()) {
            statements.add(current.toString().strip());
        }
        return statements;
    }
}
