-- =====================================================================
-- V2 — Drop the auth tables nothing uses
--
-- V1 laid out three tables ahead of the flows that would need them. Two
-- of those flows moved to Redis and the third was never built, so all
-- three are dropped here rather than left as empty scaffolding that
-- future readers have to work out the status of.
--
--   refresh_tokens
--       Sessions live in Redis under session:<token>. The 1-hour expiry
--       is idle-based — every authenticated request renews the TTL — and
--       a TTL does that on its own, with no expires_at to compare against
--       and no sweep job for the rows nobody comes back for. Deleting the
--       key still makes sign-out real server-side, which was this table's
--       reason for existing.
--
--   password_reset_tokens
--       The "Forgot?" flow is not implemented. Nothing reads or writes
--       this table.
--
--   user_identities
--       Google sign-in is not implemented; the button on the sign-in page
--       does nothing yet. When it lands it brings its own table back, for
--       the reason V1 gave: one account linking several providers should
--       not need a schema change.
--
-- All three were empty when this was written, so no data is lost.
--
-- What stays: users.password_hash and users.password_salt remain nullable.
-- LoginService already reads a null hash as "no local password to check
-- here", which is what an account created through a provider will need.
-- =====================================================================

DROP TABLE IF EXISTS refresh_tokens;
DROP TABLE IF EXISTS password_reset_tokens;
DROP TABLE IF EXISTS user_identities;
