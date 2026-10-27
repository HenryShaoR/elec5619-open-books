-- Queue age does not measure Stripe's idempotency window. Start the clock
-- when a worker first claims the refund, before it can contact Stripe.
ALTER TABLE ticket_refunds ADD COLUMN first_attempt_at TIMESTAMPTZ;
ALTER TABLE book_returns ADD COLUMN first_attempt_at TIMESTAMPTZ;

-- Earlier workers did not record the first attempt. Preserve the oldest
-- possible timestamp for attempted rows rather than allow a duplicate refund.
UPDATE ticket_refunds SET first_attempt_at = created_at WHERE attempts > 0;
UPDATE book_returns SET first_attempt_at = created_at WHERE attempts > 0;
