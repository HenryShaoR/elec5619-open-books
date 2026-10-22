-- Add book_copies.status and drop book_copies.available.
-- Guarded with IF checks so this migration is idempotent: the shared
-- Supabase database already has this schema state, but fresh databases
-- (e.g. integration-test schemas) need the full migration applied.
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name   = 'book_copies'
          AND column_name  = 'status'
    ) THEN
        ALTER TABLE book_copies
            ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE'
                CHECK (status IN ('AVAILABLE', 'REMOVED', 'SOLD', 'RENTED'));
    END IF;

    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = current_schema()
          AND table_name   = 'book_copies'
          AND column_name  = 'available'
    ) THEN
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
    END IF;
END
$$;
