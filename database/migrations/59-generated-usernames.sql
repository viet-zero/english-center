-- New accounts: normalized given name + creation year in Vietnam + sequence.
-- Existing account names, credentials and profile records are unchanged.
CREATE TABLE IF NOT EXISTS account_username_sequence (
    prefix VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    last_number BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (prefix),
    CONSTRAINT chk_username_sequence_nonnegative CHECK (last_number >= 0)
) ENGINE=InnoDB;
