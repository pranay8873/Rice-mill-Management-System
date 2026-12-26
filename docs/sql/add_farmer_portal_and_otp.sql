-- Migration: Add FARMER role, users.farmer_id linkage, and farmer_otps table
-- Required for production deployments where spring.jpa.hibernate.ddl-auto=validate.
-- Safe for existing databases: does not modify or delete any existing rows.

INSERT INTO roles (name, description, created_at)
SELECT 'FARMER', 'FARMER role', NOW()
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE name = 'FARMER');

ALTER TABLE users
    ADD COLUMN farmer_id BIGINT NULL,
    ADD CONSTRAINT uk_users_farmer_id UNIQUE (farmer_id),
    ADD CONSTRAINT fk_users_farmer_id FOREIGN KEY (farmer_id) REFERENCES farmers (id);

CREATE TABLE IF NOT EXISTS farmer_otps (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    farmer_id BIGINT NOT NULL,
    phone_number VARCHAR(15) NOT NULL,
    otp_hash VARCHAR(64) NOT NULL,
    salt VARCHAR(32) NOT NULL,
    attempts INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 5,
    expires_at DATETIME(6) NOT NULL,
    last_sent_at DATETIME(6) NOT NULL,
    used_at DATETIME(6) NULL,
    invalidated_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL,
    INDEX idx_farmer_otps_phone_created (phone_number, created_at),
    INDEX idx_farmer_otps_expires_at (expires_at),
    CONSTRAINT fk_farmer_otps_farmer FOREIGN KEY (farmer_id) REFERENCES farmers (id)
);
