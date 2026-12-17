-- V2: master data (priorities, rule categories, ambiguity detection rules).
--
-- Patterns are Java regular expressions applied line by line.
-- Template placeholders: {matched} = detected phrase, {context} = excerpt of the sentence around it.
-- To add or change rules later, create a new migration (V3__...) instead of editing this file.

-- ---------------------------------------------------------------------------
-- Priorities (tags from PROJECT_PLAN.md Phase 2)
-- ---------------------------------------------------------------------------

INSERT INTO priorities (code, label_ja, short_ja, sort_order) VALUES
    ('MUST',   '必須-開発ブロッカー', '必須', 1),
    ('SHOULD', '推奨-例外処理',       '推奨', 2),
    ('CHECK',  '確認-文言/UI',        '確認', 3);

-- ---------------------------------------------------------------------------
-- Rule categories
-- ---------------------------------------------------------------------------

INSERT INTO rule_categories (code, name_ja, description_ja, sort_order) VALUES
    ('VAGUE_CRITERIA', '判断基準が不明確',       '判断の基準や主体が書かれておらず、担当者によって解釈が分かれる表現',         1),
    ('REFERENCE',      '既存仕様への依存',       '既存・現行の仕様を参照しているが、参照する範囲が明記されていない表現',       2),
    ('OPEN_SCOPE',     '対象範囲が不明確',       '対象が列挙しきれておらず、範囲が確定しない表現',                             3),
    ('UNDECIDED',      '未決定・保留事項',       '決定が先送りされており、開発範囲やスケジュールに影響する表現',               4),
    ('EXCEPTION',      '例外条件が未定義',       '例外があることを前提としながら、その条件が書かれていない表現',               5),
    ('UNQUANTIFIED',   '数値・時間の基準が不明確', '件数・時間・程度などの数値基準が書かれていない表現',                       6),
    ('SUBJECTIVE_UI',  '主観的な文言・UI表現',   '受け取り方が人によって異なり、完成イメージがずれやすい表現',                 7);

-- ---------------------------------------------------------------------------
-- Ambiguity rules
-- ---------------------------------------------------------------------------

-- VAGUE_CRITERIA ------------------------------------------------------------

INSERT INTO ambiguity_rules (code, category_code, pattern, priority_code, description_ja, question_template_ja, option_a_ja, option_b_ja, background_ja, impact_ja, sort_order) VALUES (
    'TEKIGI', 'VAGUE_CRITERIA', '適宜', 'MUST',
    '実施のタイミングや判断の基準が、担当者の解釈に委ねられています。',
    '「{context}」の「適宜」について、実施のタイミングはどちらで進めればよろしいでしょうか。',
    '決まった条件・タイミング（例：保存時、画面表示時）で、システムが一律に実施する',
    '利用者が必要と判断したタイミングで、画面操作により実施する',
    '「適宜」の解釈は人によって異なり、実装後の認識のずれにつながりやすいため、事前に確認させてください。',
    '自動で実施するか手動で実施するかによって、画面設計と処理設計が変わります。',
    1);

INSERT INTO ambiguity_rules (code, category_code, pattern, priority_code, description_ja, question_template_ja, option_a_ja, option_b_ja, background_ja, impact_ja, sort_order) VALUES (
    'HITSUYOU_NI_OUJI', 'VAGUE_CRITERIA', '必要に応じ(?:て)?', 'MUST',
    '「必要」と判断する主体と条件が書かれていません。',
    '「{context}」の「{matched}」について、「必要」と判断する方法はどちらで進めればよろしいでしょうか。',
    'システムが条件を自動で判定して実施する（判定条件はご指定いただく）',
    '利用者または管理者が都度判断し、手動で実施する',
    '「必要」と判断する主体と条件が明記されていないため、事前に確認させてください。',
    '自動判定とする場合は判定ロジックの実装が、手動とする場合は操作画面の追加が必要になります。',
    2);

INSERT INTO ambiguity_rules (code, category_code, pattern, priority_code, description_ja, question_template_ja, option_a_ja, option_b_ja, background_ja, impact_ja, sort_order) VALUES (
    'YOSHINANI', 'VAGUE_CRITERIA', 'よしなに', 'MUST',
    '対応内容が開発側に一任されており、期待する結果が共有されていません。',
    '「{context}」の「よしなに」について、対応の進め方はどちらがよろしいでしょうか。',
    '開発側で対応案を作成し、実装前にご確認いただく',
    '具体的な要件をご提示いただき、その内容に沿って実装する',
    '対応内容を開発側の判断だけで決めると、後工程で手戻りが発生するおそれがあるため、確認させてください。',
    '進め方によって、仕様確定までの期間とレビューの回数が変わります。',
    3);

INSERT INTO ambiguity_rules (code, category_code, pattern, priority_code, description_ja, question_template_ja, option_a_ja, option_b_ja, background_ja, impact_ja, sort_order) VALUES (
    'TEKISETSU', 'VAGUE_CRITERIA', '適切(?:に|な)', 'SHOULD',
    '何をもって「適切」とするかの基準が書かれていません。',
    '「{context}」の「{matched}」について、判断の基準はどちらの方法で定めればよろしいでしょうか。',
    '具体的な基準（数値・ルール）を仕様としてご提示いただき、その通りに実装する',
    '開発側で基準案を作成し、レビューにてご承認いただく',
    '「適切」の基準が明記されておらず、開発側の判断で実装すると想定と異なる可能性があるため、確認させてください。',
    '基準の決め方によって、仕様確定のスケジュールとレビュー工数が変わります。',
    4);

INSERT INTO ambiguity_rules (code, category_code, pattern, priority_code, description_ja, question_template_ja, option_a_ja, option_b_ja, background_ja, impact_ja, sort_order) VALUES (
    'JUUNAN', 'VAGUE_CRITERIA', '柔軟に|臨機応変に', 'SHOULD',
    '対応すべきパターンの範囲が書かれていません。',
    '「{context}」の「{matched}」について、対応方針はどちらで進めればよろしいでしょうか。',
    '設定で変更できる仕組みにする（利用者または管理者が変更可能）',
    '想定されるパターンをご提示いただき、そのパターンのみに対応する',
    '「{matched}」の範囲が明記されておらず、対応範囲が広がりやすいため、確認させてください。',
    '設定機能を設ける場合は、設定画面とデータ項目の追加が必要になります。',
    5);

-- REFERENCE -----------------------------------------------------------------

INSERT INTO ambiguity_rules (code, category_code, pattern, priority_code, description_ja, question_template_ja, option_a_ja, option_b_ja, background_ja, impact_ja, sort_order) VALUES (
    'KIZON_DOUYOU', 'REFERENCE', '(?:既存|現行|従来)[^。、]{0,15}?(?:と同様|と同じ|どおり|通り)|(?:既存|現行|従来)同様', 'MUST',
    '既存の仕様を参照していますが、どこまで踏襲するかが書かれていません。',
    '「{context}」の「{matched}」について、既存仕様をどこまで踏襲すればよろしいでしょうか。',
    '既存機能の仕様（画面・項目・処理）をそのまま踏襲する',
    '既存仕様をベースに、今回の要件に合わせて一部を変更する（変更点をご提示いただく）',
    '参照すべき既存仕様の範囲が明記されていないため、事前に確認させてください。',
    '踏襲する範囲によって、改修対象と既存仕様の調査工数が変わります。',
    1);

INSERT INTO ambiguity_rules (code, category_code, pattern, priority_code, description_ja, question_template_ja, option_a_ja, option_b_ja, background_ja, impact_ja, sort_order) VALUES (
    'DOUTOU', 'REFERENCE', '同等', 'SHOULD',
    '何と何を、どの観点で「同等」とするかが書かれていません。',
    '「{context}」の「同等」について、比較の基準はどちらで進めればよろしいでしょうか。',
    '比較対象と、機能・性能ともに同じ水準にする',
    '主要な機能のみ合わせ、細部は今回の要件を優先する',
    '何をもって「同等」とするかの基準が明記されていないため、確認させてください。',
    '基準によって、テストの観点と受け入れ条件が変わります。',
    2);

-- OPEN_SCOPE ----------------------------------------------------------------

INSERT INTO ambiguity_rules (code, category_code, pattern, priority_code, description_ja, question_template_ja, option_a_ja, option_b_ja, background_ja, impact_ja, sort_order) VALUES (
    'NADO', 'OPEN_SCOPE', 'など|(?<![同平均対])等(?=[、。・のをはがにでとも）)」\s]|$)', 'SHOULD',
    '列挙された項目以外に何が含まれるかが書かれていません。',
    '「{context}」の「{matched}」について、対象範囲はどちらで進めればよろしいでしょうか。',
    '記載されている項目のみを対象とする',
    '記載以外にも対象があるため、対象の一覧をご提示いただく',
    '「{matched}」に含まれる範囲が明示されておらず、対象の漏れや過剰な実装につながる可能性があるため、確認させてください。',
    '対象範囲によって、実装項目数とテストケース数が変わります。',
    1);

INSERT INTO ambiguity_rules (code, category_code, pattern, priority_code, description_ja, question_template_ja, option_a_ja, option_b_ja, background_ja, impact_ja, sort_order) VALUES (
    'ICHIBU', 'OPEN_SCOPE', '一部', 'SHOULD',
    '「一部」が具体的にどれを指すのかが書かれていません。',
    '「{context}」の「一部」について、対象の特定方法はどちらで進めればよろしいでしょうか。',
    '対象となる項目・利用者・データの一覧をご提示いただく',
    '条件（例：権限、区分）によって対象を判定する仕様とする',
    '「一部」がどれを指すのか明記されていないため、確認させてください。',
    '一覧で指定するか条件で判定するかによって、データ設計と運用・保守の方法が変わります。',
    2);

-- UNDECIDED -----------------------------------------------------------------

INSERT INTO ambiguity_rules (code, category_code, pattern, priority_code, description_ja, question_template_ja, option_a_ja, option_b_ja, background_ja, impact_ja, sort_order) VALUES (
    'BETTO', 'UNDECIDED', '別途(?:検討|協議|相談|調整|決定)', 'MUST',
    '決定が先送りされており、今回の開発範囲に含まれるかが不明です。',
    '「{context}」の「{matched}」について、今回の開発での扱いはどちらで進めればよろしいでしょうか。',
    '今回の開発範囲には含めず、決定後に別案件として対応する',
    '今回の開発範囲に含める前提とし、決定時期の目安をご提示いただく',
    '未決定の事項が開発範囲に含まれるかどうかで、スケジュールが変わるため、確認させてください。',
    '開発範囲とスケジュール、見積もりに影響します。',
    1);

INSERT INTO ambiguity_rules (code, category_code, pattern, priority_code, description_ja, question_template_ja, option_a_ja, option_b_ja, background_ja, impact_ja, sort_order) VALUES (
    'MITEI', 'UNDECIDED', '未定|(?i:TBD)|調整中|検討中', 'MUST',
    '仕様の値や内容がまだ決まっていません。',
    '「{context}」の「{matched}」の項目について、決定までの進め方はどちらがよろしいでしょうか。',
    '仮の値で実装を進め、決定後に差し替える',
    '決定するまで、該当箇所の実装を保留する',
    '未決定の項目があると、関連する機能の実装に着手できない可能性があるため、確認させてください。',
    '仮実装で進める場合は差し替えの工数が、保留する場合はスケジュールの調整が必要になります。',
    2);

INSERT INTO ambiguity_rules (code, category_code, pattern, priority_code, description_ja, question_template_ja, option_a_ja, option_b_ja, background_ja, impact_ja, sort_order) VALUES (
    'GOJITSU', 'UNDECIDED', '後日|追って', 'SHOULD',
    '決定の時期が書かれていません。',
    '「{context}」の「{matched}」について、決定の時期はどちらを想定すればよろしいでしょうか。',
    '開発に着手する前までに決定していただく',
    '開発と並行して決定し、決まり次第反映する',
    '決定の時期によって作業の順序が変わるため、確認させてください。',
    '開発と並行して決定する場合は、手戻りが発生する可能性があります。',
    3);

-- EXCEPTION -----------------------------------------------------------------

INSERT INTO ambiguity_rules (code, category_code, pattern, priority_code, description_ja, question_template_ja, option_a_ja, option_b_ja, background_ja, impact_ja, sort_order) VALUES (
    'GENSOKU', 'EXCEPTION', '原則(?:として)?|基本的に', 'SHOULD',
    '例外があることを前提としていますが、その条件が書かれていません。',
    '「{context}」の「{matched}」とありますが、例外となるケースの扱いはどちらで進めればよろしいでしょうか。',
    '例外は設けず、すべてのケースで同じ処理とする',
    '例外となる条件をご提示いただき、その条件に当てはまる場合のみ別の処理とする',
    '「{matched}」という表現は例外の存在を前提としていますが、その条件が明記されていないため、確認させてください。',
    '例外処理の有無によって、分岐処理とテストケースが増減します。',
    1);

INSERT INTO ambiguity_rules (code, category_code, pattern, priority_code, description_ja, question_template_ja, option_a_ja, option_b_ja, background_ja, impact_ja, sort_order) VALUES (
    'KANOU_NA_KAGIRI', 'EXCEPTION', '可能な限り|できる限り|なるべく|極力', 'SHOULD',
    '必須の要件か、努力目標かが書かれていません。',
    '「{context}」の「{matched}」について、要件の扱いはどちらで進めればよろしいでしょうか。',
    '必須の要件として扱い、満たせない場合は事前にご相談する',
    '努力目標として扱い、他の要件を優先する',
    '必須の要件か努力目標かによって、設計の優先順位が変わるため、確認させてください。',
    '受け入れテストの合否の基準に影響します。',
    2);

-- UNQUANTIFIED --------------------------------------------------------------

INSERT INTO ambiguity_rules (code, category_code, pattern, priority_code, description_ja, question_template_ja, option_a_ja, option_b_ja, background_ja, impact_ja, sort_order) VALUES (
    'TEIDO', 'UNQUANTIFIED', '大きく|大幅に|著しく', 'MUST',
    'どの程度の差・変化を対象とするか、基準値が書かれていません。',
    '「{context}」の「{matched}」について、判定の基準はどちらで進めればよろしいでしょうか。',
    '割合で判定する（例：計画値に対して±10%以上の差）',
    '数量で判定する（例：計画値に対して±50個以上の差）',
    '判定の基準値が明記されておらず、実装に必要な条件が確定しないため、確認させてください。',
    '基準値を固定値とするか、設定で変更できるようにするかによって、判定処理の設計が変わります。',
    1);

INSERT INTO ambiguity_rules (code, category_code, pattern, priority_code, description_ja, question_template_ja, option_a_ja, option_b_ja, background_ja, impact_ja, sort_order) VALUES (
    'SUMIYAKA', 'UNQUANTIFIED', '速やかに|すぐに|即時|即座に|リアルタイム', 'SHOULD',
    '許容される時間（応答時間・反映までの時間）が書かれていません。',
    '「{context}」の「{matched}」について、反映までの時間の目安はどちらで進めればよろしいでしょうか。',
    '操作と同時に反映する（数秒以内）',
    '一定の間隔でまとめて反映する（例：数分〜1時間ごとのバッチ処理）',
    '求められる反映の速さによって、処理方式（即時処理またはバッチ処理）が変わるため、確認させてください。',
    '処理方式によって、システム構成とサーバーの負荷が変わります。',
    2);

INSERT INTO ambiguity_rules (code, category_code, pattern, priority_code, description_ja, question_template_ja, option_a_ja, option_b_ja, background_ja, impact_ja, sort_order) VALUES (
    'TAIRYOU', 'UNQUANTIFIED', '大量|多数|大規模', 'SHOULD',
    '想定する件数・規模が書かれていません。',
    '「{context}」の「{matched}」について、想定件数の決め方はどちらで進めればよろしいでしょうか。',
    '現行の実績件数をご提示いただき、それを基準に設計する',
    '開発側で想定件数（上限値）の案を作成し、ご確認いただく',
    '想定件数によって、性能要件と画面の表示方式（ページング等）が変わるため、確認させてください。',
    '件数によって、性能テストの条件とサーバー構成が変わります。',
    3);

INSERT INTO ambiguity_rules (code, category_code, pattern, priority_code, description_ja, question_template_ja, option_a_ja, option_b_ja, background_ja, impact_ja, sort_order) VALUES (
    'ZUIJI', 'UNQUANTIFIED', '随時|定期的に', 'SHOULD',
    '実施の周期やきっかけが書かれていません。',
    '「{context}」の「{matched}」について、実施のタイミングはどちらで進めればよろしいでしょうか。',
    '決まった周期（例：毎日、毎週）で自動実行する',
    '必要なタイミングで、利用者が手動で実行する',
    '実施の周期やきっかけが明記されていないため、確認させてください。',
    '自動実行とする場合は、ジョブの設定と監視の仕組みが必要になります。',
    4);

-- SUBJECTIVE_UI -------------------------------------------------------------

INSERT INTO ambiguity_rules (code, category_code, pattern, priority_code, description_ja, question_template_ja, option_a_ja, option_b_ja, background_ja, impact_ja, sort_order) VALUES (
    'WAKARIYASUKU', 'SUBJECTIVE_UI', '(?:わかり|分かり|見|使い)やすく|シンプルに', 'CHECK',
    '受け取り方が人によって異なり、完成イメージが共有されていません。',
    '「{context}」の「{matched}」について、完成イメージのすり合わせ方はどちらがよろしいでしょうか。',
    '既存画面のデザイン・レイアウトに合わせる',
    '参考となる画面やサンプルをご提示いただき、それに合わせる',
    '「{matched}」の受け取り方は人によって異なるため、完成イメージをすり合わせる目的で確認させてください。',
    '画面デザインの作業量とレビューの回数が変わります。',
    1);
