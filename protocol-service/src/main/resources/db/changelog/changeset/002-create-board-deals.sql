CREATE TABLE IF NOT EXISTS board_deals (
    board_id INTEGER PRIMARY KEY REFERENCES boards(id) ON DELETE CASCADE,
    revision UUID NOT NULL,
    north VARCHAR(16) NOT NULL,
    east VARCHAR(16) NOT NULL,
    south VARCHAR(16) NOT NULL,
    west VARCHAR(16) NOT NULL,
    queued_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    published BOOLEAN NOT NULL DEFAULT FALSE,
    tricks TEXT,
    error VARCHAR(30),
    CHECK (tricks IS NULL OR error IS NULL)
);

CREATE INDEX IF NOT EXISTS board_deals_unpublished
    ON board_deals (queued_at, board_id) WHERE NOT published AND tricks IS NULL AND error IS NULL;
