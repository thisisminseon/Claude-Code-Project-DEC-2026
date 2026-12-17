package com.hearingassistant.cli;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.Callable;

import com.hearingassistant.db.Database;
import com.hearingassistant.db.MigrationRunner;
import com.hearingassistant.domain.DocumentVersion;
import com.hearingassistant.domain.QuestionSheet;
import com.hearingassistant.export.QuestionSheetWriter;
import com.hearingassistant.export.Tone;
import com.hearingassistant.generate.TemplateQuestionGenerator;
import com.hearingassistant.service.AnalysisService;

import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;
import picocli.CommandLine.Spec;

/** Analyses one document and writes the question sheet. */
@Command(name = "analyze", mixinStandardHelpOptions = true,
        description = "仕様書・業務メモを解析し、確認事項シート（Markdown）を出力します。")
public final class AnalyzeCommand implements Callable<Integer> {

    private static final DateTimeFormatter FILE_TIMESTAMP = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    @Mixin
    DbOptions db;

    @Parameters(index = "0", paramLabel = "<入力ファイル>",
            description = "解析する仕様書・業務メモのパス（例：input/sample_spec.md）")
    Path input;

    @Option(names = "--encoding", paramLabel = "<文字コード>", defaultValue = "UTF-8",
            description = "入力ファイルの文字コード（例：UTF-8、MS932）。既定：${DEFAULT-VALUE}")
    Charset encoding;

    @Option(names = "--tone", paramLabel = "<種類>", defaultValue = "BOTH",
            description = "出力する文面：chat（チャット用）／mail（メール用）／both（両方）。既定：both")
    Tone tone;

    @Option(names = "--out-dir", paramLabel = "<フォルダ>", defaultValue = "output",
            description = "確認事項シートの出力先フォルダ（既定：${DEFAULT-VALUE}）")
    Path outDir;

    @Spec
    CommandSpec spec;

    @Override
    public Integer call() throws IOException {
        PrintWriter out = spec.commandLine().getOut();
        try (Database database = db.open()) {
            // Keep the schema up to date so that "init" is optional for first-time users.
            new MigrationRunner(database).migrate();

            AnalysisService service = new AnalysisService(database, new TemplateQuestionGenerator());
            AnalysisService.AnalysisResult result = service.analyze(input, encoding);
            QuestionSheet sheet = service.loadSheet(result.runId());

            Files.createDirectories(outDir);
            // The run id keeps names unique even when two runs start within the same second.
            Path outFile = outDir.resolve("questions_" + FILE_TIMESTAMP.format(LocalDateTime.now())
                    + "_run" + result.runId() + ".md");
            Files.writeString(outFile, new QuestionSheetWriter().render(sheet, tone), StandardCharsets.UTF_8);

            DocumentVersion version = result.version();
            out.println("解析が完了しました。");
            out.println("  対象資料：" + version.title() + "（第" + version.versionNo() + "版"
                    + (version.createdNow() ? "" : "・前回から変更なし") + "）");
            out.println("  確認事項：" + QuestionSheetWriter.countSummary(sheet));
            out.println("  出力先　：" + outFile.toAbsolutePath().normalize());
            out.println("  解析ID　：" + result.runId());
        }
        return 0;
    }
}
