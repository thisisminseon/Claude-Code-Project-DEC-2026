package com.hearingassistant.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

import com.hearingassistant.domain.Priority;

/** Read access to the priority master table. */
public final class PriorityRepository extends JdbcRepository {

    public PriorityRepository(Connection connection) {
        super(connection);
    }

    /** Returns all priorities keyed by code, in display order. */
    public Map<String, Priority> findAll() throws SQLException {
        Map<String, Priority> priorities = new LinkedHashMap<>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT code, label_ja, short_ja, sort_order FROM priorities ORDER BY sort_order");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Priority p = new Priority(
                        rs.getString("code"), rs.getString("label_ja"),
                        rs.getString("short_ja"), rs.getInt("sort_order"));
                priorities.put(p.code(), p);
            }
        }
        return priorities;
    }
}
