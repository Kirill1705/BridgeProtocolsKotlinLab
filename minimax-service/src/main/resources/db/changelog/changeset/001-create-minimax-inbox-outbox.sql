CREATE TABLE IF NOT EXISTS calculation_inbox (
    revision UUID PRIMARY KEY
);

CREATE TABLE IF NOT EXISTS calculation_outbox (
    revision UUID PRIMARY KEY REFERENCES calculation_inbox (revision),
    board_id INTEGER NOT NULL,
    payload TEXT NOT NULL,
    queued_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    published BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX IF NOT EXISTS calculation_outbox_unpublished
    ON calculation_outbox (queued_at, revision) WHERE NOT published;
