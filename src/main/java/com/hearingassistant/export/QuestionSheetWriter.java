package com.hearingassistant.export;

import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

import com.hearingassistant.domain.QuestionSheet;
import com.hearingassistant.domain.QuestionSheet.Option;
import com.hearingassistant.domain.QuestionSheet.Row;

/**
 * Renders a question sheet as Markdown.
 *
 * <p>The chat and mail sections are wrapped in ```text blocks so that they can be copied
 * and pasted into Slack / Teams / e-mail as they are. Placeholders in 【】 (sender name,
 * recipient, deadline) are left for the user to fill in.
 */
public final class QuestionSheetWriter {

    private static final DateTimeFormatter DISPLAY_DATETIME = DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm");
    private static final String SEPARATOR = "━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━";
    private static final String INDENT = "　";

    public String render(QuestionSheet sheet, Tone tone) {
        StringBuilder md = new StringBuilder();
        appendHeader(md, sheet);
        if (sheet.rows().isEmpty()) {
            md.append("曖昧な表現は検出されませんでした。\n");
            return md.toString();
        }
        appendOverview(md, sheet);
        if (tone.includesChat()) {
            appendChat(md, sheet);
        }
        if (tone.includesMail()) {
            appendMail(md, sheet);
        }
        return md.toString();
    }

    // ------------------------------------------------------------------ header

    private static void appendHeader(StringBuilder md, QuestionSheet sheet) {
        md.append("# 確認事項一覧\n\n");
        md.append("| 項目 | 内容 |\n");
        md.append("|---|---|\n");
        md.append("| 対象資料 | ").append(escapeCell(sheet.documentTitle()))
                .append("（第").append(sheet.versionNo()).append("版） |\n");
        md.append("| 作成日時 | ").append(DISPLAY_DATETIME.format(sheet.generatedAt())).append(" |\n");
        md.append("| 確認事項 | ").append(countSummary(sheet)).append(" |\n");
        md.append("| 生成方式 | ").append(generatorLabel(sheet.generator())).append(" |\n");
        md.append("| 解析ID | ").append(sheet.runId()).append(" |\n\n");
        md.append("> ※ 本シートはツールが自動生成した下書きです。送付前に内容を確認し、【】内を書き換えてください。\n\n");
    }

    /** e.g. "18件（必須 7件／推奨 9件／確認 2件）". Rows are already sorted by priority. */
    public static String countSummary(QuestionSheet sheet) {
        Map<String, Long> counts = sheet.rows().stream().collect(Collectors.groupingBy(
                Row::priorityShortJa, LinkedHashMap::new, Collectors.counting()));
        String detail = counts.entrySet().stream()
                .map(e -> e.getKey() + " " + e.getValue() + "件")
                .collect(Collectors.joining("／"));
        return sheet.rows().size() + "件" + (detail.isEmpty() ? "" : "（" + detail + "）");
    }

    private static String generatorLabel(String generator) {
        return switch (generator) {
            case "TEMPLATE" -> "テンプレート（オフライン）";
            case "CLAUDE" -> "Claude API";
            default -> generator;
        };
    }

    // ---------------------------------------------------------------- overview

    private static void appendOverview(StringBuilder md, QuestionSheet sheet) {
        md.append("## 一覧（定例会・画面共有用）\n\n");
        md.append("| No. | 優先度 | 分類 | 行 | 該当表現 | 該当箇所 |\n");
        md.append("|---|---|---|---|---|---|\n");
        for (Row row : sheet.rows()) {
            md.append("| Q").append(row.questionNo())
                    .append(" | ").append(escapeCell(row.priorityLabelJa()))
                    .append(" | ").append(escapeCell(nullToDash(row.categoryNameJa())))
                    .append(" | ").append(row.lineNo() == null ? "-" : row.lineNo())
                    .append(" | ").append(escapeCell(nullToDash(row.matchedText())))
                    .append(" | ").append(escapeCell(nullToDash(row.contextText())))
                    .append(" |\n");
        }
        md.append('\n');
    }

    // -------------------------------------------------------------------- chat

    private static void appendChat(StringBuilder md, QuestionSheet sheet) {
        md.append("## チャット・Slack用（簡潔版）\n\n");
        md.append("```text\n");
        md.append("お世話になっております。【氏名】です。\n");
        md.append("「").append(sheet.documentTitle()).append("」について、実装前に確認させていただきたい点が")
                .append(sheet.rows().size()).append("件ございます。\n");
        md.append("お手すきの際に、A案・B案のいずれかでご回答いただけますと幸いです。\n");
        md.append("（どちらにも当てはまらない場合は、ご方針をお知らせください）\n");
        for (Row row : sheet.rows()) {
            md.append('\n');
            md.append("【Q").append(row.questionNo()).append("｜").append(row.priorityShortJa()).append("】")
                    .append(row.questionJa()).append('\n');
            appendOptions(md, row);
        }
        md.append('\n');
        md.append("よろしくお願いいたします。\n");
        md.append("```\n\n");
    }

    // -------------------------------------------------------------------- mail

    private static void appendMail(StringBuilder md, QuestionSheet sheet) {
        int total = sheet.rows().size();
        boolean hasMust = sheet.rows().stream().anyMatch(r -> "MUST".equals(r.priorityCode()));

        md.append("## メール・定例会用（丁寧版）\n\n");
        md.append("```text\n");
        md.append("件名：【ご確認のお願い】「").append(sheet.documentTitle()).append("」の仕様に関する確認事項（")
                .append(total).append("件）\n\n");
        md.append("【ご担当者様】\n\n");
        md.append("お世話になっております。【氏名】です。\n\n");
        md.append("「").append(sheet.documentTitle()).append("」の内容を拝見し、実装に入る前に認識を合わせておきたい点を\n");
        md.append("下記のとおり整理いたしました。\n");
        md.append("各項目にA案・B案を記載しておりますので、ご意向に近い方をお選びいただくか、\n");
        md.append("別のご方針がございましたらお知らせいただけますと幸いです。\n");
        if (hasMust) {
            md.append("\n特に【必須】の項目は開発の進行に影響するため、優先してご確認いただけますと助かります。\n");
        }
        md.append('\n');

        for (Row row : sheet.rows()) {
            md.append(SEPARATOR).append('\n');
            md.append("Q").append(row.questionNo()).append("【").append(row.priorityLabelJa()).append("】");
            if (row.categoryNameJa() != null) {
                md.append(row.categoryNameJa());
            }
            md.append('\n');
            if (row.lineNo() != null) {
                md.append("該当箇所（").append(row.lineNo()).append("行目）：").append(row.contextText()).append('\n');
            }
            md.append("ご確認事項：").append(row.questionJa()).append('\n');
            appendOptions(md, row);
            md.append("確認の背景：").append(row.backgroundJa()).append('\n');
            md.append("ご回答による影響：").append(row.impactJa()).append('\n');
        }
        md.append(SEPARATOR).append("\n\n");

        md.append("お忙しいところ恐れ入りますが、【回答期限】までにご回答いただけますと幸いです。\n");
        md.append("ご不明な点がございましたら、お気軽にお申し付けください。\n\n");
        md.append("引き続きどうぞよろしくお願いいたします。\n");
        md.append("```\n");
    }

    // ----------------------------------------------------------------- helpers

    private static void appendOptions(StringBuilder md, Row row) {
        for (Option option : row.options()) {
            md.append(INDENT).append(option.label()).append("案：").append(option.textJa()).append('\n');
        }
    }

    private static String nullToDash(String value) {
        return value == null || value.isBlank() ? "-" : value;
    }

    /** Escapes characters that would break a Markdown table cell. */
    private static String escapeCell(String value) {
        return value.replace("|", "\\|").replace("\r", " ").replace("\n", " ");
    }
}
