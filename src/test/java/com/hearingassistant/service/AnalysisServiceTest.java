package com.hearingassistant.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.hearingassistant.AppException;
import com.hearingassistant.db.Database;
import com.hearingassistant.db.MigrationRunner;
import com.hearingassistant.domain.QuestionSheet;
import com.hearingassistant.export.QuestionSheetWriter;
import com.hearingassistant.export.Tone;
import com.hearingassistant.generate.TemplateQuestionGenerator;

class AnalysisServiceTest {

    private static final String SPEC = """
            # テスト仕様書
            - 文言は、現場の作業者にもわかりやすく表示する。
            - 入力された実績は、適宜集計する。
            - 夜勤帯の運用については別途検討とする。
            """;

    @TempDir
    Path tempDir;

    private Database db;
    private AnalysisService service;

    @BeforeEach
    void setUp() {
        db = Database.inMemory();
        new MigrationRunner(db).migrate();
        service = new AnalysisService(db, new TemplateQuestionGenerator());
    }

    @AfterEach
    void tearDown() {
        db.close();
    }

    @Test
    void storesQuestionsSortedByPriority() throws IOException {
        Path file = write("spec.md", SPEC);

        AnalysisService.AnalysisResult result = service.analyze(file, StandardCharsets.UTF_8);
        QuestionSheet sheet = service.loadSheet(result.runId());

        assertEquals(3, result.questionCount());
        // MUST questions (適宜, 別途検討) come before the CHECK question (わかりやすく).
        assertEquals(List.of("MUST", "MUST", "CHECK"),
                sheet.rows().stream().map(QuestionSheet.Row::priorityCode).toList());
        assertEquals(List.of(1, 2, 3),
                sheet.rows().stream().map(QuestionSheet.Row::questionNo).toList());
        sheet.rows().forEach(row -> assertEquals(2, row.options().size()));
    }

    @Test
    void reusesVersionWhenContentIsUnchanged() throws IOException {
        Path file = write("spec.md", SPEC);

        AnalysisService.AnalysisResult first = service.analyze(file, StandardCharsets.UTF_8);
        AnalysisService.AnalysisResult second = service.analyze(file, StandardCharsets.UTF_8);
        Files.writeString(file, SPEC + "- 追加の行。\n");
        AnalysisService.AnalysisResult third = service.analyze(file, StandardCharsets.UTF_8);

        assertTrue(first.version().createdNow());
        assertFalse(second.version().createdNow());
        assertEquals(first.version().id(), second.version().id());
        assertEquals(2, third.version().versionNo());
    }

    @Test
    void readsShiftJisWhenRequested() throws IOException {
        Charset sjis = Charset.forName("MS932");
        Path file = tempDir.resolve("memo.txt");
        Files.writeString(file, "画面は既存同様とする。\n", sjis);

        assertEquals(1, service.analyze(file, sjis).questionCount());
        assertThrows(AppException.class, () -> service.analyze(file, StandardCharsets.UTF_8));
    }

    @Test
    void rendersJapaneseSheet() throws IOException {
        Path file = write("spec.md", SPEC);
        QuestionSheet sheet = service.loadSheet(service.analyze(file, StandardCharsets.UTF_8).runId());

        String md = new QuestionSheetWriter().render(sheet, Tone.BOTH);

        assertTrue(md.contains("# 確認事項一覧"));
        assertTrue(md.contains("3件（必須 2件／確認 1件）"));
        assertTrue(md.contains("【Q1｜必須】"));
        assertTrue(md.contains("A案："));
        assertTrue(md.contains("件名：【ご確認のお願い】"));
    }

    private Path write(String name, String content) throws IOException {
        Path file = tempDir.resolve(name);
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return file;
    }
}
