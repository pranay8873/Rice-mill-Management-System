-- V1: Add token_version column to users table
--
-- Purpose: support JWT invalidation on password change / account deactivation.
-- Column: token_version BIGINT NOT NULL DEFAULT 0
--
-- Safe for existing rows: DEFAULT 0 backfills all existing users.
-- Idempotent guard: only runs if the column does not already exist.

-- MySQL 8: conditional add via information_schema check.
SET @col_exists := (
    SELECT COUNT(*)
    FROM INFORMATION_SCHEMA.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'users'
      AND COLUMN_NAME = 'token_version'
);

SET @sql := IF(@col_exists = 0,
    'ALTER TABLE users ADD COLUMN token_version BIGINT NOT NULL DEFAULT 0',
    'SELECT 1'
);

PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- Backfill (no-op if already 0, safe to re-run).
UPDATE users SET token_version = 0 WHERE token_version IS NULL;

-- Rollback (manual, only if reverting the feature):
-- ALTER TABLE users DROP COLUMN token_version;