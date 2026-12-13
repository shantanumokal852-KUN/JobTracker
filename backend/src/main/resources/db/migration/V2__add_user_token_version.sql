-- Add token_version for immediate access-token invalidation on logout
ALTER TABLE users
    ADD COLUMN token_version BIGINT NOT NULL DEFAULT 0;
