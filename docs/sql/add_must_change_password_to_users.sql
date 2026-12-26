-- Migration: Add must_change_password flag to users table
-- Needed for production deployments where spring.jpa.hibernate.ddl-auto=validate.
-- Safe for existing rows: defaults to FALSE so existing ADMIN account keeps working unchanged.

ALTER TABLE users
    ADD COLUMN must_change_password BOOLEAN NOT NULL DEFAULT FALSE AFTER is_active;
