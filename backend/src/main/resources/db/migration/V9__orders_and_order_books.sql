-- Bring the purchase models into line with the ERD without rewriting applied migrations.
ALTER TABLE purchase_orders RENAME TO orders;
ALTER TABLE orders RENAME COLUMN buyer_id TO user_id;
ALTER TABLE orders RENAME COLUMN order_date TO created_time;
ALTER TABLE orders ADD COLUMN payment_id VARCHAR(255);

ALTER INDEX ix_purchase_orders_buyer RENAME TO ix_orders_user;

-- Purchases recorded before V7 may not have an order. Preserve each as a
-- single-book order, including its original buyer, timestamp, price and status.
DO $$
DECLARE
    legacy_purchase RECORD;
    new_order_id BIGINT;
BEGIN
    FOR legacy_purchase IN
        SELECT * FROM purchases WHERE order_id IS NULL ORDER BY purchase_id
    LOOP
        INSERT INTO orders (user_id, created_time, total_amount, order_status)
        VALUES (legacy_purchase.buyer_id, legacy_purchase.purchase_date,
                legacy_purchase.payment_amount, legacy_purchase.order_status)
        RETURNING order_id INTO new_order_id;

        UPDATE purchases SET order_id = new_order_id
        WHERE purchase_id = legacy_purchase.purchase_id;
    END LOOP;
END $$;

ALTER TABLE purchases RENAME TO order_books;
ALTER TABLE order_books RENAME COLUMN copy_id TO book_id;
ALTER TABLE order_books RENAME COLUMN payment_amount TO actual_price;
ALTER TABLE order_books ALTER COLUMN order_id SET NOT NULL;
ALTER TABLE order_books ADD COLUMN due_time TIMESTAMPTZ;
ALTER TABLE order_books ADD COLUMN return_time TIMESTAMPTZ;

-- A physical copy can occur once per order and again in a later order after return.
ALTER TABLE order_books DROP CONSTRAINT purchases_pkey;
ALTER TABLE order_books ADD CONSTRAINT order_books_pkey PRIMARY KEY (book_id, order_id);
ALTER TABLE order_books DROP COLUMN purchase_id;

-- Buyer, creation time and status now belong to the associated order.
DROP INDEX ix_purchases_buyer;
ALTER TABLE order_books DROP COLUMN buyer_id;
ALTER TABLE order_books DROP COLUMN purchase_date;
ALTER TABLE order_books DROP COLUMN order_status;
ALTER INDEX ix_purchases_order RENAME TO ix_order_books_order;
