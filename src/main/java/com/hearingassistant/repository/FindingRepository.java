package com.hearingassistant.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

import com.hearingassistant.domain.Detection;

/** Stores detected ambiguous phrases. */
public final class FindingRepository extends JdbcRepository {

    public FindingRepository(Connection connection) {
        super(connection);
    }

    /** Inserts a finding and returns its id. */
    public long insert(long runId, Detection detection) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("""
                INSERT INTO findings (run_id, rule_id, line_no, column_no, matched_text, context_text)
                VALUES (?, ?, ?, ?, ?, ?)""")) {
            ps.setLong(1, runId);
            ps.setLong(2, detection.rule().id());
            ps.setInt(3, detection.lineNo());
            ps.setInt(4, detection.columnNo());
            ps.setString(5, detection.matchedText());
            ps.setString(6, detection.lineText());
            ps.executeUpdate();
        }
        return lastInsertId();
    }
}
