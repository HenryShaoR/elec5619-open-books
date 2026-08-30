-- =====================================================================
-- V1 — Accounts
--
-- One table. Everything else authentication needs is short-lived, and
-- short-lived things live in Redis, where an expiry is a TTL rather than
-- a column somebody has to remember to check and a job has to sweep:
--
--   * registration codes  (register:code:<email>, 5 minutes, single use)
--   * signed-in sessions  (session:<token>, 1 hour, renewed per request)
--
-- Registration is code-based, so the row is only written once the emailed
-- code checks out. That is why there is no email_verified column and no
-- verification-token table — an unverified user never reaches this
-- database in the first place.
--
-- Conventions:
--   * TIMESTAMPTZ everywhere, so timezones are unambiguous.
--   * Enum-like columns are VARCHAR + CHECK, which maps cleanly onto
--     a JPA @Enumerated(EnumType.STRING) field and stays easy to extend.
--   * No CREATE TABLE IF NOT EXISTS. A migration that silently skips a
--     table it did not create is how a schema drifts without anyone
--     noticing; Flyway tracks what ran, so failing loudly is correct.
-- =====================================================================


-- ---------------------------------------------------------------------
-- users — one row per account
--
-- password_hash is sha256(salt || password) as 64 hex characters, with
-- the 16-byte salt beside it as 32 hex characters. Both stay nullable:
-- an account signed up through a provider rather than a password has
-- neither, and LoginService already reads a null hash as "no local
-- password to check here".
-- ---------------------------------------------------------------------
CREATE TABLE users (
    id             BIGSERIAL     PRIMARY KEY,
    email          VARCHAR(320)  NOT NULL UNIQUE,
    password_hash  VARCHAR(64),
    password_salt  VARCHAR(32),
    username       VARCHAR(100)  NOT NULL,
    avatar_url     VARCHAR(500),
    role           VARCHAR(20)   NOT NULL DEFAULT 'USER',
    status         VARCHAR(20)   NOT NULL DEFAULT 'ACTIVE',
    last_login_at  TIMESTAMPTZ,
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),

    CONSTRAINT ck_users_role   CHECK (role   IN ('USER', 'ADMIN')),
    CONSTRAINT ck_users_status CHECK (status IN ('ACTIVE', 'SUSPENDED', 'DELETED'))
);

-- The UNIQUE above catches byte-identical duplicates. This index closes
-- the case gap on top of it: Alice@x.com and alice@x.com are one account.
-- UserRepository queries with `WHERE lower(u.email) = lower(:email)` so
-- that this index is the one that answers, and so that two sign-ups
-- differing only in case collide here rather than both succeeding.
CREATE UNIQUE INDEX ux_users_email_lower ON users (lower(email));
