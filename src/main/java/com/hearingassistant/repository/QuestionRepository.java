package com.hearingassistant.repository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.hearingassistant.domain.QuestionDraft;
import com.hearingassistant.domain.QuestionSheet;

/** Stores drafted questions with their options and reads them back for the sheet. */
public final class QuestionRepository extends JdbcRepository {

    public QuestionRepository(Connection connection) {
        super(connection);
    }

    /**
     * Inserts a question and its options (labelled A, B, C ...).
     *
     * @param findingId  related finding, or null for a question not tied to a phrase
     * @param questionNo number shown on the sheet (Q1, Q2 ...)
     * @return the question id
     */
    public long insert(long runId, Long findingId, int questionNo, QuestionDraft draft) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("""
                INSERT INTO questions (run_id, finding_id, question_no, priority_code, question_ja, background_ja, impact_ja)
                VALUES (?, ?, ?, ?, ?, ?, ?)""")) {
            ps.setLong(1, runId);
            if (findingId == null) {
                ps.setNull(2, Types.INTEGER);
            } else {
                ps.setLong(2, findingId);
            }
            ps.setInt(3, questionNo);
            ps.setString(4, draft.priorityCode());
            ps.setString(5, draft.questionJa());
            ps.setString(6, draft.backgroundJa());
            ps.setString(7, draft.impactJa());
            ps.executeUpdate();
        }
        long questionId = lastInsertId();

        try (PreparedStatement ps = connection.prepareStatement("""
                INSERT INTO question_options (question_id, label, option_ja, sort_order)
                VALUES (?, ?, ?, ?)""")) {
            List<String> options = draft.optionsJa();
            for (int i = 0; i < options.size(); i++) {
                ps.setLong(1, questionId);
                ps.setString(2, optionLabel(i));
                ps.setString(3, options.get(i));
                ps.setInt(4, i + 1);
                ps.addBatch();
            }
            ps.executeBatch();
        }
        return questionId;
    }

    /** Loads the rows of the question sheet for a run, ordered by question number. */
    public List<QuestionSheet.Row> findSheetRows(long runId) throws SQLException {
        Map<Long, List<QuestionSheet.Option>> options = findOptionsByQuestion(runId);
        List<QuestionSheet.Row> rows = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT * FROM v_question_sheet WHERE run_id = ? ORDER BY question_no")) {
            ps.setLong(1, runId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new QuestionSheet.Row(
                            rs.getInt("question_no"),
                            rs.getString("priority_code"),
                            rs.getString("priority_label_ja"),
                            rs.getString("priority_short_ja"),
                            rs.getString("category_name_ja"),
                            getNullableInt(rs, "line_no"),
                            rs.getString("matched_text"),
                            rs.getString("context_text"),
                            rs.getString("question_ja"),
                            options.getOrDefault(rs.getLong("question_id"), List.of()),
                            rs.getString("background_ja"),
                            rs.getString("impact_ja")));
                }
            }
        }
        return rows;
    }

    private Map<Long, List<QuestionSheet.Option>> findOptionsByQuestion(long runId) throws SQLException {
        Map<Long, List<QuestionSheet.Option>> result = new HashMap<>();
        try (PreparedStatement ps = connection.prepareStatement("""
                SELECT o.question_id, o.label, o.option_ja
                FROM question_options o
                JOIN questions q ON q.id = o.question_id
                WHERE q.run_id = ?
                ORDER BY o.question_id, o.sort_order""")) {
            ps.setLong(1, runId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.computeIfAbsent(rs.getLong("question_id"), k -> new ArrayList<>())
                            .add(new QuestionSheet.Option(rs.getString("label"), rs.getString("option_ja")));
                }
            }
        }
        return result;
    }

    /** 0 -> "A", 1 -> "B", ... */
    static String optionLabel(int index) {
        if (index < 0 || index >= 26) {
            throw new IllegalArgumentException("Option index out of range: " + index);
        }
        return String.valueOf((char) ('A' + index));
    }
}
