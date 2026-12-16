ALTER TABLE board_entries
    DROP CONSTRAINT IF EXISTS board_entries_board_id_fkey,
    ADD CONSTRAINT board_entries_board_id_fkey FOREIGN KEY (board_id) REFERENCES boards(id) ON DELETE CASCADE;
