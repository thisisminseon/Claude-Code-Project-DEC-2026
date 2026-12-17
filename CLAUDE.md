# CLAUDE.md — ヒアリング支援ツール（hearing-assistant）

Claude Code が本リポジトリで作業する際のルールです。作業前に必ず読んでください。
企画の背景と目的は `PROJECT_PLAN.md` を参照してください。

## 最優先の原則

1. **日本語ベース**
   本ツールの利用者と成果物の確認者は、全員日本人（現場担当者・PM・SI顧客）です。
   - CLIのメッセージ、エラーメッセージ、確認事項シート、README、サンプルデータは、すべて日本語で書く。
   - 敬語とクッション言葉を用いた、日本のビジネスマナーに沿った表現にする。
   - 韓国語は開発者本人の補助用（将来の `--ko` オプション等）に限り、既定の出力には含めない。
2. **コードのコメントは英語**
   Javaのコメント・Javadoc、SQLのコメントは英語で書く。
   画面に表示する文字列は日本語、コメントは英語、と使い分ける。

## 技術スタック

- Java 21（LTS）／ Maven
- picocli（CLI）、SQLite（sqlite-jdbc）、JUnit 5
- 外部APIを使わなくても動作すること（オフラインでデモ可能な状態を常に保つ）

## アーキテクチャ（ハイブリッド方式）

| 処理 | 方式 | 理由 |
|---|---|---|
| 曖昧表現の検出 | ルールベース（DBの `ambiguity_rules` に登録した正規表現） | 結果が毎回同じで、テストでき、検出理由を説明できる |
| 質問文の生成 | `QuestionGenerator` インターフェース | 現在は `TemplateQuestionGenerator`（オフライン）。今後 `ClaudeQuestionGenerator`（Claude API）を追加予定 |

処理の流れ（`AnalysisService`）：

1. トランザクション1：資料の版を登録し、解析（`analysis_runs`）を RUNNING で作成
2. トランザクション外：検出と質問の生成（外部APIを呼ぶ可能性があるため）
3. トランザクション2：検出結果と質問を保存し、SUCCEEDED に更新（失敗時は FAILED を記録）

## ディレクトリ構成

```
src/main/java/com/hearingassistant/
├── App.java            # エントリーポイント（picocli）
├── cli/                # コマンド：init / analyze / rules
├── db/                 # 接続、トランザクション、マイグレーション
├── domain/             # レコード（AmbiguityRule, Detection, QuestionDraft ...）
├── repository/         # JDBCによるデータアクセス
├── detect/             # ルールベースの曖昧表現検出
├── generate/           # 質問文の生成
├── export/             # 確認事項シート（Markdown）の出力
└── service/            # 解析処理の全体制御
src/main/resources/db/migration/   # V1__create_tables.sql, V2__seed_master_data.sql
input/    # 入力サンプル（架空の日本語仕様書）
output/   # 生成された確認事項シート（Git管理外）
prompts/  # 検出基準・質問テンプレートの説明（Claude API連携時にも使用）
```

## よく使うコマンド

```powershell
.\mvnw.cmd test                                   # テスト
.\mvnw.cmd package                                # target/hearing-assistant.jar を作成
java -jar target/hearing-assistant.jar init       # DB作成
java -jar target/hearing-assistant.jar rules      # 検出ルール一覧
java -jar target/hearing-assistant.jar analyze input/sample_spec.md
```

## データベースのルール

- スキーマやマスタデータの変更は、必ず新しいマイグレーション（`V{n}__説明.sql`）を追加し、
  `MigrationRunner.SCRIPTS` に登録する。**適用済みのスクリプトは編集しない。**
- SQLの各文は行末の `;` で終える（`MigrationRunner.splitStatements` の分割ルール）。
  文字列やコメントの行末に `;` を置かない。トリガーは使わない。
- 日時は `datetime('now', 'localtime')` 形式の TEXT で保存する。
- 外部キーは接続ごとに有効化している（`Database` クラス）。外部キー制約は必ず定義する。
- 日本語の文言を持つカラムは `_ja` で終える。
- 質問番号（`questions.question_no`）は確認事項シートの Q番号と一致させる（顧客は Q番号で回答するため）。

## 確認事項（質問）の品質基準

1. **選択肢のない質問は作らない**：必ず A案／B案 を提示する（`QuestionDraft` が2つ以上の選択肢を強制）。
2. **確認の背景を1行添える**：なぜ確認が必要か、回答によって何が変わるかを書く。
3. **トーンを使い分ける**：チャット用（簡潔・丁寧）と、メール・定例会用（挨拶・背景・期限を含む正式な文面）。
4. 宛名・署名・期限は `【ご担当者様】` `【氏名】` `【回答期限】` のプレースホルダーとし、ツール側で推測しない。

## 検出ルールを追加・変更するとき

1. 新しいマイグレーションで `ambiguity_rules` に INSERT / UPDATE する。
2. `AmbiguityDetectorTest` に、検出すべき例と誤検出してはいけない例を追加する。
3. 必要に応じて `input/sample_spec.md` に例文を追加する。
4. `.\mvnw.cmd test` が通ることを確認する。
