ALTER TABLE purchases
ADD COLUMN transaction_mode VARCHAR(10)
    NOT NULL DEFAULT 'buy'
    CHECK (transaction_mode IN ('buy', 'borrow'));
