-- Migration: Add token_version column to users table
-- Required for JWT token invalidation on password change/reset
-- For existing rows, set default value 0

ALTER TABLE users ADD COLUMN token_version BIGINT NOT NULL DEFAULT 0;

-- Migration: Add refresh_tokens table (if not already created)
-- CREATE TABLE refresh_tokens (
--     id BIGINT AUTO_INCREMENT PRIMARY KEY,
--     token_hash VARCHAR(255) NOT NULL UNIQUE,
--     user_id BIGINT NOT NULL,
--     expiry_date DATETIME NOT NULL,
--     revoked BOOLEAN NOT NULL DEFAULT FALSE,
--     FOREIGN KEY (user_id) REFERENCES users(id)
-- );
