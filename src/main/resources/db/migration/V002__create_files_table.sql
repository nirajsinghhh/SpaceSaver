ALTER TABLE scans ADD COLUMN directories_scanned INTEGER NOT NULL DEFAULT 0;
ALTER TABLE scans ADD COLUMN error_count INTEGER NOT NULL DEFAULT 0;

CREATE TABLE files (
                       id          INTEGER PRIMARY KEY AUTOINCREMENT,
                       scan_id     INTEGER NOT NULL REFERENCES scans (id) ON DELETE CASCADE,
                       path        TEXT    NOT NULL,
                       parent_path TEXT    NOT NULL,
                       extension   TEXT    NOT NULL,
                       size_bytes  INTEGER NOT NULL,
                       modified_at TEXT    NOT NULL
);

CREATE INDEX idx_files_scan_size ON files (scan_id, size_bytes DESC);