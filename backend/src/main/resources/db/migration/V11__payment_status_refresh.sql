-- Buyers returning before a webhook arrives can verify the saved Stripe Session.
-- Persist the throttle so polling tabs/instances share the same request limit.
ALTER TABLE payment_attempts
    ADD COLUMN next_status_refresh_at TIMESTAMPTZ NOT NULL DEFAULT now();
