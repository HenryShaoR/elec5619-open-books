CREATE TABLE purchase_orders (
    order_id BIGSERIAL PRIMARY KEY,
    buyer_id BIGINT NOT NULL REFERENCES users (id),
    order_date TIMESTAMPTZ NOT NULL DEFAULT now(),
    total_amount NUMERIC(10, 2) NOT NULL,
    order_status VARCHAR(20) NOT NULL
        CHECK (order_status IN ('PENDING', 'PAID', 'COMPLETED', 'CANCELLED'))
);

ALTER TABLE purchases
ADD COLUMN order_id BIGINT REFERENCES purchase_orders (order_id);

CREATE INDEX ix_purchase_orders_buyer
ON purchase_orders (buyer_id);

CREATE INDEX ix_purchases_order
ON purchases (order_id);
