# ヒアリング支援ツール（hearing-assistant）

日本語の仕様書や業務メモを読み込み、**解釈が分かれる曖昧な表現**（「適宜」「既存同様」「など」「別途検討」など）を検出して、
現場のご担当者様がそのまま回答できる **選択式（A案／B案）の確認事項シート** を自動で作成するCLIツールです。

> 開発中（Phase 1：MVP）です。画面（UI）は未実装で、コマンドラインから利用します。

## 特長

- **ルールベースの検出**：検出ルールをデータベースで管理し、なぜ検出したのかを説明できます。
- **選ぶだけで回答できる質問**：すべての質問に A案／B案、確認の背景、回答による影響を記載します。
- **用途別の文面**：チャット・Slack用（簡潔版）と、メール・定例会用（丁寧版）を同時に出力します。
- **履歴の管理**：資料の版、解析結果、質問をSQLiteに保存します（回答の反映は今後対応予定）。
- **オフラインで動作**：外部APIを使わずに利用できます。

## 必要な環境

- Java 21 以降

## ビルド

```powershell
.\mvnw.cmd package
```

`target/hearing-assistant.jar` が作成されます。

## 使い方

```powershell
# 1. データベースの作成（初回のみ。analyze 実行時にも自動で作成されます）
java -jar target/hearing-assistant.jar init

# 2. 仕様書の解析と確認事項シートの出力
java -jar target/hearing-assistant.jar analyze input/sample_spec.md

# Shift_JIS で保存されたファイルの場合
java -jar target/hearing-assistant.jar analyze input/memo.txt --encoding MS932

# チャット用の文面のみ出力する場合
java -jar target/hearing-assistant.jar analyze input/sample_spec.md --tone chat

# 検出ルールの一覧
java -jar target/hearing-assistant.jar rules
```

確認事項シートは `output/questions_YYYYMMDD_HHMMSS_run<解析ID>.md` に出力されます。

> Windows のコンソールで日本語が文字化けする場合は、事前に `chcp 65001` を実行してください。

## ディレクトリ構成

| パス | 内容 |
|---|---|
| `src/main/java` | ソースコード |
| `src/main/resources/db/migration` | データベースのスキーマと検出ルール（マスタデータ） |
| `input/` | 入力サンプル（架空の仕様書） |
| `output/` | 生成された確認事項シート |
| `prompts/` | 検出基準と質問テンプレートの説明 |
| `PROJECT_PLAN.md` | 企画書 |
| `CLAUDE.md` | Claude Code 用の開発ルール |
