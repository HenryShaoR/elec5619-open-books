-- Refuse to discard a payment that has no order to receive its data.
DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM payments p
        WHERE NOT EXISTS (SELECT 1 FROM orders o WHERE o.payment_id = p.payment_id)
    ) THEN
        RAISE EXCEPTION 'Cannot migrate unlinked payments into orders';
    END IF;
END $$;

-- payment_id and currency already exist on orders. Keep the original order
-- timestamp/status/decimal total separate from the payment lifecycle fields.
ALTER TABLE orders ADD COLUMN stripe_charger_id VARCHAR(255);
ALTER TABLE orders ADD COLUMN amount BIGINT;
ALTER TABLE orders ADD COLUMN status VARCHAR(24);
ALTER TABLE orders ADD COLUMN created_at TIMESTAMPTZ;
ALTER TABLE orders ADD COLUMN paid_at TIMESTAMPTZ;

UPDATE orders o
SET stripe_charger_id = p.stripe_charger_id,
    amount = p.amount,
    currency = p.currency,
    status = p.status,
    created_at = p.created_at,
    paid_at = p.paid_at
FROM payments p
WHERE o.payment_id = p.payment_id;

ALTER TABLE orders ADD CONSTRAINT ck_orders_payment_amount
    CHECK (amount IS NULL OR amount > 0);
ALTER TABLE orders ADD CONSTRAINT ck_orders_payment_status
    CHECK (status IN ('CREATING', 'OPEN', 'PROCESSING', 'SUCCEEDED',
                     'EXPIRED', 'REFUND_PENDING', 'REFUNDED', 'REVIEW'));
ALTER TABLE orders ADD CONSTRAINT ck_orders_payment_details
    CHECK (payment_id IS NULL OR
           (amount IS NOT NULL AND status IS NOT NULL AND created_at IS NOT NULL));

-- Preserve shared legacy payment references as well as one-payment-per-order
-- checkouts. Provider PaymentIntent uniqueness remains on payment_attempts.
CREATE INDEX ix_orders_stripe_charger ON orders(stripe_charger_id);

ALTER TABLE orders DROP CONSTRAINT fk_orders_payment;
DROP TABLE payments;
