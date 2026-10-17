-- Preserve historical purchases. Only new Stripe orders have checkout keys/snapshots.
ALTER TABLE orders ADD COLUMN checkout_key VARCHAR(128);
ALTER TABLE orders ADD COLUMN cart_hash VARCHAR(64);
ALTER TABLE orders ADD COLUMN currency VARCHAR(3) NOT NULL DEFAULT 'aud';
ALTER TABLE orders ADD COLUMN subtotal_cents BIGINT;
ALTER TABLE orders ADD COLUMN shipping_cents BIGINT;
ALTER TABLE orders ADD COLUMN tax_cents BIGINT;
ALTER TABLE orders ADD COLUMN reservation_until TIMESTAMPTZ;
CREATE UNIQUE INDEX ux_order_checkout_key ON orders(user_id, checkout_key);
CREATE UNIQUE INDEX ux_pending_checkout_buyer ON orders(user_id)
    WHERE order_status = 'PENDING' AND checkout_key IS NOT NULL;

CREATE TABLE payment_attempts (
    id UUID PRIMARY KEY,
    order_id BIGINT NOT NULL UNIQUE REFERENCES orders(order_id),
    status VARCHAR(24) NOT NULL DEFAULT 'CREATING'
        CHECK (status IN ('CREATING', 'OPEN', 'PROCESSING', 'SUCCEEDED', 'EXPIRED', 'REFUND_PENDING', 'REFUNDED', 'REVIEW')),
    amount_cents BIGINT NOT NULL CHECK (amount_cents > 0),
    currency VARCHAR(3) NOT NULL,
    livemode BOOLEAN NOT NULL,
    idempotency_key VARCHAR(128) NOT NULL UNIQUE,
    session_id VARCHAR(255) UNIQUE,
    payment_intent_id VARCHAR(255) UNIQUE,
    checkout_url TEXT,
    success_url TEXT NOT NULL,
    cancel_url TEXT NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    next_check_at TIMESTAMPTZ NOT NULL DEFAULT now() + INTERVAL '2 minutes',
    last_error VARCHAR(500)
);
CREATE INDEX ix_payment_reconcile ON payment_attempts(next_check_at)
    WHERE status IN ('CREATING', 'OPEN', 'PROCESSING');

CREATE TABLE stripe_webhook_events (
    event_id VARCHAR(255) PRIMARY KEY,
    event_type VARCHAR(255) NOT NULL,
    payload TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'PROCESSING', 'PROCESSED', 'FAILED')),
    attempts INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_error VARCHAR(500),
    received_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    processed_at TIMESTAMPTZ
);
CREATE INDEX ix_stripe_inbox_retry ON stripe_webhook_events(next_attempt_at)
    WHERE status IN ('PENDING', 'PROCESSING');

-- Automatic recovery for an unexpected second payment or a late payment.
-- Never issue a refund while holding order/inventory database locks.
CREATE TABLE payment_refunds (
    id UUID PRIMARY KEY,
    attempt_id UUID NOT NULL REFERENCES payment_attempts(id),
    session_id VARCHAR(255) NOT NULL UNIQUE,
    payment_intent_id VARCHAR(255) NOT NULL UNIQUE,
    amount_cents BIGINT NOT NULL CHECK (amount_cents > 0),
    reason VARCHAR(80) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'REQUESTED'
        CHECK (status IN ('REQUESTED', 'PROCESSING', 'PENDING', 'SUCCEEDED', 'FAILED', 'REVIEW')),
    stripe_refund_id VARCHAR(255) UNIQUE,
    attempts INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_error VARCHAR(500)
);
