ALTER TABLE book_copies
    ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE'
        CHECK (status IN ('AVAILABLE', 'REMOVED', 'SOLD', 'RENTED'));

UPDATE book_copies c
SET status = CASE
    WHEN EXISTS (
        SELECT 1 FROM order_books ob
        JOIN orders o ON o.order_id = ob.order_id
        WHERE ob.book_id = c.copy_id
          AND o.order_status <> 'CANCELLED'
          AND ob.transaction_mode = 'borrow'
          AND ob.return_time IS NULL
    ) THEN 'RENTED'
    WHEN EXISTS (
        SELECT 1 FROM order_books ob
        JOIN orders o ON o.order_id = ob.order_id
        WHERE ob.book_id = c.copy_id
          AND o.order_status <> 'CANCELLED'
          AND ob.transaction_mode = 'buy'
    ) THEN 'SOLD'
    ELSE 'REMOVED'
END
WHERE c.available = false;

ALTER TABLE book_copies DROP COLUMN available;

