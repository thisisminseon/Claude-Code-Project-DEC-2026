package com.hearingassistant.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import com.hearingassistant.domain.AmbiguityRule;

/** Read access to the ambiguity detection rules. */
public final class RuleRepository extends JdbcRepository {

    private static final String SELECT_ENABLED = """
            SELECT r.id, r.code, r.category_code, c.name_ja AS category_name_ja, r.pattern,
                   r.priority_code, r.description_ja, r.question_template_ja,
                   r.option_a_ja, r.option_b_ja, r.background_ja, r.impact_ja
            FROM ambiguity_rules r
            JOIN rule_categories c ON c.code = r.category_code
            WHERE r.enabled = 1
            ORDER BY c.sort_order, r.sort_order, r.id
            """;

    public RuleRepository(Connection connection) {
        super(connection);
    }

    /** Returns enabled rules ordered by category, then by rule order. */
    public List<AmbiguityRule> findEnabled() throws SQLException {
        List<AmbiguityRule> rules = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(SELECT_ENABLED);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                rules.add(new AmbiguityRule(
                        rs.getLong("id"),
                        rs.getString("code"),
                        rs.getString("category_code"),
                        rs.getString("category_name_ja"),
                        rs.getString("pattern"),
                        rs.getString("priority_code"),
                        rs.getString("description_ja"),
                        rs.getString("question_template_ja"),
                        rs.getString("option_a_ja"),
                        rs.getString("option_b_ja"),
                        rs.getString("background_ja"),
                        rs.getString("impact_ja")));
            }
        }
        return rules;
    }
}
