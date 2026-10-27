CREATE TABLE app_settings (
                              key        TEXT PRIMARY KEY,
                              value      TEXT NOT NULL,
                              updated_at TEXT NOT NULL
);

CREATE TABLE scans (
                       id            INTEGER PRIMARY KEY AUTOINCREMENT,
                       root_path     TEXT    NOT NULL,
                       started_at    TEXT    NOT NULL,
                       finished_at   TEXT,
                       status        TEXT    NOT NULL CHECK (status IN ('RUNNING', 'COMPLETED', 'CANCELLED', 'FAILED')),
                       files_scanned INTEGER NOT NULL DEFAULT 0,
                       bytes_scanned INTEGER NOT NULL DEFAULT 0
);

CREATE INDEX idx_scans_started_at ON scans (started_at DESC);