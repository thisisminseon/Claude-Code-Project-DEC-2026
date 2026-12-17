package com.hearingassistant.detect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.hearingassistant.db.Database;
import com.hearingassistant.db.MigrationRunner;
import com.hearingassistant.domain.AmbiguityRule;
import com.hearingassistant.domain.Detection;
import com.hearingassistant.repository.RuleRepository;

/** Runs the detector against the real seeded rules. */
class AmbiguityDetectorTest {

    private static AmbiguityDetector detector;

    @BeforeAll
    static void loadRules() {
        try (Database db = Database.inMemory()) {
            new MigrationRunner(db).migrate();
            List<AmbiguityRule> rules = db.inTransaction(conn -> new RuleRepository(conn).findEnabled());
            detector = new AmbiguityDetector(rules);
        }
    }

    @Test
    void detectsTypicalPhrasesWithPosition() {
        List<Detection> result = detector.detect("""
                # 見出し
                - 数量が計画値と異なる場合は、適宜アラートを表示する。""");

        assertEquals(1, result.size());
        Detection d = result.get(0);
        assertEquals("TEKIGI", d.rule().code());
        assertEquals(2, d.lineNo());
        assertEquals("- 数量が計画値と異なる場合は、".length() + 1, d.columnNo());
        assertEquals("数量が計画値と異なる場合は、適宜アラートを表示する。", d.lineText());
    }

    @Test
    void detectsReferenceToExistingSpec() {
        assertEquals(List.of("KIZON_DOUYOU"), codes("画面レイアウトは既存の日報画面と同様とする。"));
        assertEquals(List.of("KIZON_DOUYOU"), codes("権限設定は現行どおりとする。"));
        assertEquals(List.of("KIZON_DOUYOU"), codes("既存同様の動きとする。"));
    }

    @Test
    void ignoresFalsePositivesOfNado() {
        assertTrue(codes("合計が計画数と等しくなるようにする。").isEmpty());
        assertTrue(codes("全員を平等に扱う。").isEmpty());
        assertEquals(List.of("NADO"), codes("プレスライン、溶接ライン等とする。"));
    }

    @Test
    void longestMatchWinsOnOverlap() {
        // "同等の" also satisfies the 等 pattern of NADO; only DOUTOU must remain.
        assertEquals(List.of("DOUTOU"), codes("現行システムと同等の性能とする。"));
    }

    @Test
    void skipsFencedCodeBlocks() {
        assertTrue(detector.detect("""
                ```
                // 適宜 リトライする
                ```""").isEmpty());
    }

    @Test
    void buildsShortExcerptWithinSentence() {
        // Stops at the previous "。" on the left; cut after 20 characters on the right.
        String line = "これは前の文です。ここに必要に応じて修正できるようにするという長い説明が続きます。次の文。";
        int start = line.indexOf("必要に応じて");
        String excerpt = AmbiguityDetector.excerpt(line, start, start + "必要に応じて".length());
        assertEquals("ここに必要に応じて修正できるようにするという長い説明が続き…", excerpt);
    }

    @Test
    void cutsExcerptAtCommaInsteadOfInsideWords() {
        String left = "対象ラインは、第1工場のプレスライン、溶接ライン等とする。";
        int nado = left.indexOf('等');
        assertEquals("…第1工場のプレスライン、溶接ライン等とする", AmbiguityDetector.excerpt(left, nado, nado + 1));

        String right = "大量データの登録時も、画面が固まらないよう適切に処理する。";
        assertEquals("大量データの登録時も…", AmbiguityDetector.excerpt(right, 0, 2));
    }

    @Test
    void keepsShortSentenceWhole() {
        String line = "入力ミスは、必要に応じて修正できる。";
        int start = line.indexOf("必要に応じて");
        assertEquals("入力ミスは、必要に応じて修正できる",
                AmbiguityDetector.excerpt(line, start, start + "必要に応じて".length()));
    }

    private static List<String> codes(String text) {
        return detector.detect(text).stream().map(d -> d.rule().code()).toList();
    }
}
