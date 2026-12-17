-- V1: core schema of the hearing assistant.
--
-- Conventions
--   * Columns holding Japanese user-facing text end with "_ja".
--   * Timestamps are TEXT in local time, format "YYYY-MM-DD HH:MM:SS" (SQLite has no datetime type).
--   * Every statement must end with ";" at the end of a line (see MigrationRunner.splitStatements).
--
-- Entity overview
--   priorities / rule_categories / ambiguity_rules : master data for detection
--   documents -> document_versions                 : imported specs, one row per content revision
--   analysis_runs -> findings -> questions          : one analysis = detected phrases + drafted questions
--   question_options / answers / change_history     : choices, client answers and the feedback loop

-- ---------------------------------------------------------------------------
-- Master data
-- ---------------------------------------------------------------------------

CREATE TABLE priorities (
    code        TEXT    PRIMARY KEY,
    label_ja    TEXT    NOT NULL,
    short_ja    TEXT    NOT NULL,
    sort_order  INTEGER NOT NULL UNIQUE
);

CREATE TABLE rule_categories (
    code            TEXT    PRIMARY KEY,
    name_ja         TEXT    NOT NULL,
    description_ja  TEXT    NOT NULL,
    sort_order      INTEGER NOT NULL UNIQUE
);

-- Placeholders usable in the *_ja template columns: {matched} and {context}.
CREATE TABLE ambiguity_rules (
    id                    INTEGER PRIMARY KEY AUTOINCREMENT,
    code                  TEXT    NOT NULL UNIQUE,
    category_code         TEXT    NOT NULL REFERENCES rule_categories (code),
    pattern               TEXT    NOT NULL,
    priority_code         TEXT    NOT NULL REFERENCES priorities (code),
    description_ja        TEXT    NOT NULL,
    question_template_ja  TEXT    NOT NULL,
    option_a_ja           TEXT    NOT NULL,
    option_b_ja           TEXT    NOT NULL,
    background_ja         TEXT    NOT NULL,
    impact_ja             TEXT    NOT NULL,
    enabled               INTEGER NOT NULL DEFAULT 1 CHECK (enabled IN (0, 1)),
    sort_order            INTEGER NOT NULL,
    created_at            TEXT    NOT NULL DEFAULT (datetime('now', 'localtime')),
    updated_at            TEXT    NOT NULL DEFAULT (datetime('now', 'localtime'))
);

-- ---------------------------------------------------------------------------
-- Documents
-- ---------------------------------------------------------------------------

-- A document is identified by its normalized absolute path.
CREATE TABLE documents (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    source_path  TEXT    NOT NULL UNIQUE,
    title        TEXT    NOT NULL,
    created_at   TEXT    NOT NULL DEFAULT (datetime('now', 'localtime'))
);

-- A new version is stored only when the content hash changes.
CREATE TABLE document_versions (
    id               INTEGER PRIMARY KEY AUTOINCREMENT,
    document_id      INTEGER NOT NULL REFERENCES documents (id),
    version_no       INTEGER NOT NULL CHECK (version_no >= 1),
    content          TEXT    NOT NULL,
    content_hash     TEXT    NOT NULL,
    source_encoding  TEXT    NOT NULL,
    created_at       TEXT    NOT NULL DEFAULT (datetime('now', 'localtime')),
    UNIQUE (document_id, version_no)
);

-- ---------------------------------------------------------------------------
-- Analysis
-- ---------------------------------------------------------------------------

CREATE TABLE analysis_runs (
    id                   INTEGER PRIMARY KEY AUTOINCREMENT,
    document_version_id  INTEGER NOT NULL REFERENCES document_versions (id),
    generator            TEXT    NOT NULL CHECK (generator IN ('TEMPLATE', 'CLAUDE')),
    status               TEXT    NOT NULL DEFAULT 'RUNNING' CHECK (status IN ('RUNNING', 'SUCCEEDED', 'FAILED')),
    error_message        TEXT,
    started_at           TEXT    NOT NULL DEFAULT (datetime('now', 'localtime')),
    finished_at          TEXT
);

CREATE INDEX idx_analysis_runs_version ON analysis_runs (document_version_id);

CREATE TABLE findings (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    run_id        INTEGER NOT NULL REFERENCES analysis_runs (id) ON DELETE CASCADE,
    rule_id       INTEGER NOT NULL REFERENCES ambiguity_rules (id),
    line_no       INTEGER NOT NULL CHECK (line_no >= 1),
    column_no     INTEGER NOT NULL CHECK (column_no >= 1),
    matched_text  TEXT    NOT NULL,
    context_text  TEXT    NOT NULL
);

CREATE INDEX idx_findings_run ON findings (run_id);

-- question_no is the number shown on the sheet (Q1, Q2, ...); clients answer by this number.
-- finding_id is NULL for questions not tied to a phrase (e.g. missing conditions found by Claude).
CREATE TABLE questions (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    run_id         INTEGER NOT NULL REFERENCES analysis_runs (id) ON DELETE CASCADE,
    finding_id     INTEGER REFERENCES findings (id) ON DELETE CASCADE,
    question_no    INTEGER NOT NULL CHECK (question_no >= 1),
    priority_code  TEXT    NOT NULL REFERENCES priorities (code),
    question_ja    TEXT    NOT NULL,
    background_ja  TEXT    NOT NULL,
    impact_ja      TEXT    NOT NULL,
    status         TEXT    NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT', 'SENT', 'ANSWERED', 'CLOSED')),
    created_at     TEXT    NOT NULL DEFAULT (datetime('now', 'localtime')),
    updated_at     TEXT    NOT NULL DEFAULT (datetime('now', 'localtime')),
    UNIQUE (run_id, question_no)
);

CREATE INDEX idx_questions_finding ON questions (finding_id);

-- Choices of a question (A, B, C ...). At least two per question are enforced in code.
CREATE TABLE question_options (
    id           INTEGER PRIMARY KEY AUTOINCREMENT,
    question_id  INTEGER NOT NULL REFERENCES questions (id) ON DELETE CASCADE,
    label        TEXT    NOT NULL,
    option_ja    TEXT    NOT NULL,
    sort_order   INTEGER NOT NULL,
    UNIQUE (question_id, label)
);

-- ---------------------------------------------------------------------------
-- Feedback loop (Phase 3): client answers and resulting spec changes
-- ---------------------------------------------------------------------------

CREATE TABLE answers (
    id                  INTEGER PRIMARY KEY AUTOINCREMENT,
    question_id         INTEGER NOT NULL REFERENCES questions (id) ON DELETE CASCADE,
    selected_option_id  INTEGER REFERENCES question_options (id) ON DELETE SET NULL,
    answer_ja           TEXT,
    answered_by         TEXT,
    channel             TEXT    CHECK (channel IN ('CHAT', 'MAIL', 'MEETING', 'OTHER')),
    answered_at         TEXT    NOT NULL DEFAULT (datetime('now', 'localtime')),
    CHECK (selected_option_id IS NOT NULL OR answer_ja IS NOT NULL)
);

CREATE INDEX idx_answers_question ON answers (question_id);

CREATE TABLE change_history (
    id               INTEGER PRIMARY KEY AUTOINCREMENT,
    document_id      INTEGER NOT NULL REFERENCES documents (id),
    from_version_id  INTEGER REFERENCES document_versions (id),
    to_version_id    INTEGER NOT NULL REFERENCES document_versions (id),
    answer_id        INTEGER REFERENCES answers (id) ON DELETE SET NULL,
    summary_ja       TEXT    NOT NULL,
    changed_at       TEXT    NOT NULL DEFAULT (datetime('now', 'localtime'))
);

CREATE INDEX idx_change_history_document ON change_history (document_id);

-- ---------------------------------------------------------------------------
-- Views
-- ---------------------------------------------------------------------------

-- One row per question, flattened for the question sheet export.
CREATE VIEW v_question_sheet AS
SELECT q.run_id,
       q.id            AS question_id,
       q.question_no,
       q.status,
       p.code          AS priority_code,
       p.label_ja      AS priority_label_ja,
       p.short_ja      AS priority_short_ja,
       p.sort_order    AS priority_sort,
       c.name_ja       AS category_name_ja,
       f.line_no,
       f.matched_text,
       f.context_text,
       q.question_ja,
       q.background_ja,
       q.impact_ja
FROM questions q
JOIN priorities p            ON p.code = q.priority_code
LEFT JOIN findings f         ON f.id = q.finding_id
LEFT JOIN ambiguity_rules r  ON r.id = f.rule_id
LEFT JOIN rule_categories c  ON c.code = r.category_code;
