-- =====================================================================
-- V1 — Authentication schema
--
-- Covers the auth-related features in the project brief:
--   register / login / logout, forgotten-password reset by email,
--   email verification, "Continue with Google", profile fields,
--   and administrator suspension of a user.
--
-- Conventions:
--   * TIMESTAMPTZ everywhere, so timezones are unambiguous.
--   * Tokens are stored as a hash, never in plain text — a leaked
--     database dump must not hand out working reset links.
--   * Enum-like columns are VARCHAR + CHECK, which maps cleanly onto
--     a JPA @Enumerated(EnumType.STRING) field and stays easy to extend.
-- =====================================================================


-- Keeps users.updated_at current without the application having to set it.
CREATE OR REPLACE FUNCTION set_updated_at()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = now();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;


-- ---------------------------------------------------------------------
-- users — one row per account
--
-- password_hash is nullable on purpose: an account created through
-- Google sign-in has no local password until the user sets one.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS users (
    id              BIGSERIAL     PRIMARY KEY,
    email           VARCHAR(320)  NOT NULL,
    password_hash   VARCHAR(255),
    display_name    VARCHAR(100)  NOT NULL,
    avatar_url      VARCHAR(500),
    role            VARCHAR(20)   NOT NULL DEFAULT 'USER',
    status          VARCHAR(20)   NOT NULL DEFAULT 'ACTIVE',
    email_verified  BOOLEAN       NOT NULL DEFAULT FALSE,
    last_login_at   TIMESTAMPTZ,
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at      TIMESTAMPTZ   NOT NULL DEFAULT now(),

    CONSTRAINT ck_users_role   CHECK (role   IN ('USER', 'ADMIN')),
    CONSTRAINT ck_users_status CHECK (status IN ('ACTIVE', 'SUSPENDED', 'DELETED'))
);

-- Email uniqueness must ignore case: Alice@x.com and alice@x.com are the
-- same account. Look users up with `WHERE lower(email) = lower(?)` so this
-- index is actually used.
CREATE UNIQUE INDEX IF NOT EXISTS ux_users_email_lower ON users (lower(email));

DROP TRIGGER IF EXISTS tr_users_updated_at ON users;
CREATE TRIGGER tr_users_updated_at
    BEFORE UPDATE ON users
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();


-- ---------------------------------------------------------------------
-- user_identities — external sign-in providers linked to an account
--
-- Kept in its own table rather than as columns on users so one account
-- can link several providers later without a schema change.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS user_identities (
    id                BIGSERIAL     PRIMARY KEY,
    user_id           BIGINT        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    provider          VARCHAR(30)   NOT NULL,
    provider_user_id  VARCHAR(255)  NOT NULL,
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT now(),

    CONSTRAINT ck_user_identities_provider CHECK (provider IN ('GOOGLE')),
    CONSTRAINT ux_user_identities_provider_uid UNIQUE (provider, provider_user_id)
);

CREATE INDEX IF NOT EXISTS ix_user_identities_user ON user_identities (user_id);


-- ---------------------------------------------------------------------
-- password_reset_tokens — "Forgot?" on the sign-in page
--
-- Store sha256(token); email the raw token. Verify by hashing the
-- incoming token and looking up that hash.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS password_reset_tokens (
    id          BIGSERIAL     PRIMARY KEY,
    user_id     BIGINT        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash  VARCHAR(255)  NOT NULL UNIQUE,
    expires_at  TIMESTAMPTZ   NOT NULL,
    used_at     TIMESTAMPTZ,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS ix_password_reset_user    ON password_reset_tokens (user_id);
CREATE INDEX IF NOT EXISTS ix_password_reset_expires ON password_reset_tokens (expires_at);


-- ---------------------------------------------------------------------
-- email_verification_tokens — confirms the address given at registration
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS email_verification_tokens (
    id          BIGSERIAL     PRIMARY KEY,
    user_id     BIGINT        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash  VARCHAR(255)  NOT NULL UNIQUE,
    expires_at  TIMESTAMPTZ   NOT NULL,
    used_at     TIMESTAMPTZ,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS ix_email_verification_user    ON email_verification_tokens (user_id);
CREATE INDEX IF NOT EXISTS ix_email_verification_expires ON email_verification_tokens (expires_at);


-- ---------------------------------------------------------------------
-- refresh_tokens — keeps a session alive, and makes logout meaningful
--
-- Logout sets revoked_at, so a stolen refresh token can be killed
-- server-side. user_agent / ip_address let the user see their sessions.
-- ---------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS refresh_tokens (
    id          BIGSERIAL     PRIMARY KEY,
    user_id     BIGINT        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash  VARCHAR(255)  NOT NULL UNIQUE,
    expires_at  TIMESTAMPTZ   NOT NULL,
    revoked_at  TIMESTAMPTZ,
    user_agent  VARCHAR(255),
    ip_address  INET,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS ix_refresh_tokens_user    ON refresh_tokens (user_id);
CREATE INDEX IF NOT EXISTS ix_refresh_tokens_expires ON refresh_tokens (expires_at);
