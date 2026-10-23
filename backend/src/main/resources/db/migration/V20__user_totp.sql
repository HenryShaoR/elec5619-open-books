-- =====================================================================
-- V20 — User TOTP (Two-Factor Authentication)
--
-- Stores each user's optional TOTP secret, recovery/disable key, and
-- activation state in a dedicated table linked 1-to-1 with users.
-- =====================================================================

CREATE TABLE user_totp (
    id                   BIGSERIAL    PRIMARY KEY,
    user_id              BIGINT       NOT NULL UNIQUE REFERENCES users (id) ON DELETE CASCADE,
    secret               VARCHAR(128) NOT NULL,
    recovery_key_hash    VARCHAR(128) NOT NULL,
    recovery_key_salt    VARCHAR(64)  NOT NULL,
    last_verified_step   BIGINT       NOT NULL DEFAULT 0,
    enabled              BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ  NOT NULL DEFAULT now()
);


