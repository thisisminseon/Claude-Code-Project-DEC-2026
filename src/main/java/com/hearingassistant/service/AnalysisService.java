package com.hearingassistant.service;

import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import com.hearingassistant.AppException;
import com.hearingassistant.db.Database;
import com.hearingassistant.detect.AmbiguityDetector;
import com.hearingassistant.domain.AmbiguityRule;
import com.hearingassistant.domain.Detection;
import com.hearingassistant.domain.DocumentVersion;
import com.hearingassistant.domain.Priority;
import com.hearingassistant.domain.QuestionDraft;
import com.hearingassistant.domain.QuestionSheet;
import com.hearingassistant.generate.QuestionGenerator;
import com.hearingassistant.repository.AnalysisRunRepository;
import com.hearingassistant.repository.DocumentRepository;
import com.hearingassistant.repository.FindingRepository;
import com.hearingassistant.repository.PriorityRepository;
import com.hearingassistant.repository.QuestionRepository;
import com.hearingassistant.repository.RuleRepository;

/**
 * Orchestrates one analysis: import → detect → draft questions → store.
 *
 * <p>The work is split into three steps so that a failure in question generation
 * (e.g. a Claude API error) is still recorded as a FAILED run:
 * <ol>
 *   <li>Transaction 1: register the document version and open a RUNNING run.</li>
 *   <li>No transaction: detection and question drafting (may call external services).</li>
 *   <li>Transaction 2: store findings and questions, then mark the run SUCCEEDED.</li>
 * </ol>
 */
public final class AnalysisService {

    private static final char BOM = '﻿';

    private final Database database;
    private final QuestionGenerator generator;

    public AnalysisService(Database database, QuestionGenerator generator) {
        this.database = database;
        this.generator = generator;
    }

    /** Result summary of {@link #analyze(Path, Charset)}. */
    public record AnalysisResult(long runId, DocumentVersion version, int questionCount) {
    }

    private record RunContext(long runId, DocumentVersion version, List<AmbiguityRule> rules,
                              Map<String, Priority> priorities) {
    }

    public AnalysisResult analyze(Path source, Charset encoding) {
        String content = readSource(source, encoding);

        // Step 1
        RunContext ctx = database.inTransaction(conn -> {
            DocumentVersion version = new DocumentRepository(conn).saveVersion(source, content, encoding);
            long runId = new AnalysisRunRepository(conn).start(version.id(), generator.name());
            return new RunContext(runId, version,
                    new RuleRepository(conn).findEnabled(),
                    new PriorityRepository(conn).findAll());
        });

        try {
            // Step 2
            List<Detection> detections = new AmbiguityDetector(ctx.rules()).detect(content);
            List<QuestionDraft> drafts = generator.generate(content, detections);
            if (drafts.size() != detections.size()) {
                throw new IllegalStateException("Generator returned %d drafts for %d detections"
                        .formatted(drafts.size(), detections.size()));
            }
            List<Integer> order = sheetOrder(detections, drafts, ctx.priorities());

            // Step 3
            database.inTransaction(conn -> {
                FindingRepository findings = new FindingRepository(conn);
                QuestionRepository questions = new QuestionRepository(conn);
                int questionNo = 1;
                for (int index : order) {
                    long findingId = findings.insert(ctx.runId(), detections.get(index));
                    questions.insert(ctx.runId(), findingId, questionNo++, drafts.get(index));
                }
                new AnalysisRunRepository(conn).markSucceeded(ctx.runId());
                return null;
            });
            return new AnalysisResult(ctx.runId(), ctx.version(), detections.size());
        } catch (RuntimeException e) {
            database.inTransaction(conn -> {
                new AnalysisRunRepository(conn).markFailed(ctx.runId(), String.valueOf(e.getMessage()));
                return null;
            });
            throw e;
        }
    }

    /** Loads the stored result of a run as a question sheet. */
    public QuestionSheet loadSheet(long runId) {
        return database.inTransaction(conn -> {
            AnalysisRunRepository.RunHeader header = new AnalysisRunRepository(conn).findHeader(runId)
                    .orElseThrow(() -> new AppException("解析ID「" + runId + "」が見つかりません。"));
            List<QuestionSheet.Row> rows = new QuestionRepository(conn).findSheetRows(runId);
            return new QuestionSheet(runId, header.documentTitle(), header.versionNo(),
                    header.generator(), header.startedAt(), rows);
        });
    }

    /**
     * Sheet order: priority first (必須 → 推奨 → 確認), then position in the document.
     * The resulting index becomes the question number the client will answer with.
     */
    private static List<Integer> sheetOrder(List<Detection> detections, List<QuestionDraft> drafts,
                                            Map<String, Priority> priorities) {
        for (QuestionDraft draft : drafts) {
            if (!priorities.containsKey(draft.priorityCode())) {
                throw new AppException("未定義の優先度コードです：" + draft.priorityCode());
            }
        }
        return IntStream.range(0, detections.size()).boxed()
                .sorted(Comparator
                        .comparingInt((Integer i) -> priorities.get(drafts.get(i).priorityCode()).sortOrder())
                        .thenComparingInt(i -> detections.get(i).lineNo())
                        .thenComparingInt(i -> detections.get(i).columnNo()))
                .toList();
    }

    private static String readSource(Path source, Charset encoding) {
        try {
            String content = Files.readString(source, encoding);
            return !content.isEmpty() && content.charAt(0) == BOM ? content.substring(1) : content;
        } catch (NoSuchFileException e) {
            throw new AppException("入力ファイルが見つかりません：" + source, e);
        } catch (CharacterCodingException e) {
            throw new AppException("入力ファイルを文字コード「" + encoding.name() + "」として読み込めませんでした。"
                    + "Shift_JISで保存されたファイルの場合は「--encoding MS932」を指定してください。", e);
        } catch (IOException e) {
            throw new AppException("入力ファイルを読み込めませんでした：" + source, e);
        }
    }
}
