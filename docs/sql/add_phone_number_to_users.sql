-- Migration: Add nullable unique phone_number column to users table
-- Needed for production deployments where spring.jpa.hibernate.ddl-auto=validate.
-- Safe to run against existing databases: does not modify or delete any rows.

ALTER TABLE users
    ADD COLUMN phone_number VARCHAR(20) NULL AFTER email,
    ADD CONSTRAINT uk_users_phone_number UNIQUE (phone_number);
