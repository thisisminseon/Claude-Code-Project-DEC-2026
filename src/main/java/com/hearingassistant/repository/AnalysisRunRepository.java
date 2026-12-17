package com.hearingassistant.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/** Tracks analysis runs (one run = one execution of the analyze command). */
public final class AnalysisRunRepository extends JdbcRepository {

    /** Format of SQLite's datetime('now', 'localtime'). */
    private static final DateTimeFormatter SQLITE_DATETIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /** Header information of a run, used for the question sheet. */
    public record RunHeader(long runId, String documentTitle, int versionNo, String generator, LocalDateTime startedAt) {
    }

    public AnalysisRunRepository(Connection connection) {
        super(connection);
    }

    /** Creates a run in RUNNING state and returns its id. */
    public long start(long documentVersionId, String generator) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO analysis_runs (document_version_id, generator) VALUES (?, ?)")) {
            ps.setLong(1, documentVersionId);
            ps.setString(2, generator);
            ps.executeUpdate();
        }
        return lastInsertId();
    }

    public void markSucceeded(long runId) throws SQLException {
        finish(runId, "SUCCEEDED", null);
    }

    public void markFailed(long runId, String errorMessage) throws SQLException {
        finish(runId, "FAILED", errorMessage);
    }

    private void finish(long runId, String status, String errorMessage) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("""
                UPDATE analysis_runs
                SET status = ?, error_message = ?, finished_at = datetime('now', 'localtime')
                WHERE id = ?""")) {
            ps.setString(1, status);
            ps.setString(2, errorMessage);
            ps.setLong(3, runId);
            ps.executeUpdate();
        }
    }

    public Optional<RunHeader> findHeader(long runId) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("""
                SELECT r.id, d.title, v.version_no, r.generator, r.started_at
                FROM analysis_runs r
                JOIN document_versions v ON v.id = r.document_version_id
                JOIN documents d         ON d.id = v.document_id
                WHERE r.id = ?""")) {
            ps.setLong(1, runId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return Optional.empty();
                }
                return Optional.of(new RunHeader(
                        rs.getLong("id"),
                        rs.getString("title"),
                        rs.getInt("version_no"),
                        rs.getString("generator"),
                        LocalDateTime.parse(rs.getString("started_at"), SQLITE_DATETIME)));
            }
        }
    }
}
