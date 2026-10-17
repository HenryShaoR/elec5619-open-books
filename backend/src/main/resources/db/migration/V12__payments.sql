-- One application-owned payment record per checkout attempt. Amounts are cents.
CREATE TABLE payments (
    payment_id VARCHAR(255) PRIMARY KEY,
    stripe_charger_id VARCHAR(255) UNIQUE,
    amount BIGINT NOT NULL CHECK (amount > 0),
    currency VARCHAR(3) NOT NULL CHECK (currency = lower(currency)),
    status VARCHAR(24) NOT NULL CHECK (status IN
        ('CREATING', 'OPEN', 'PROCESSING', 'SUCCEEDED', 'EXPIRED', 'REFUND_PENDING', 'REFUNDED', 'REVIEW')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    paid_at TIMESTAMPTZ
);

-- Preserve existing attempts, amounts, and states. Charge IDs and paid times
-- were not previously stored; reconciliation retrieves them from Stripe.
INSERT INTO payments(payment_id, amount, currency, status, created_at)
SELECT id::text, amount_cents, currency, status, created_at FROM payment_attempts;

-- Preserve any legacy payment references outside the Checkout-attempt workflow.
INSERT INTO payments(payment_id, amount, currency, status, created_at)
SELECT DISTINCT ON (o.payment_id) o.payment_id, (o.total_amount * 100)::bigint,
       o.currency, CASE WHEN o.order_status IN ('PAID', 'COMPLETED') THEN 'SUCCEEDED'
                       WHEN o.order_status = 'CANCELLED' THEN 'EXPIRED' ELSE 'CREATING' END,
       o.created_time
FROM orders o WHERE o.payment_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM payment_attempts a WHERE a.order_id = o.order_id)
ON CONFLICT (payment_id) DO NOTHING;

-- Orders now reference the local payment record. The provider PaymentIntent
-- remains in payment_attempts.payment_intent_id, so no provider data is lost.
UPDATE orders o SET payment_id = a.id::text FROM payment_attempts a WHERE a.order_id = o.order_id;
ALTER TABLE orders ADD CONSTRAINT fk_orders_payment
    FOREIGN KEY (payment_id) REFERENCES payments(payment_id);
CREATE INDEX ix_orders_payment ON orders(payment_id);
