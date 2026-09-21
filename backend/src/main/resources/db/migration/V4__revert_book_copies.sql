-- V4__revert_book_copies.sql
-- Revert the changes made in V3

-- Drop the columns added in V3
ALTER TABLE book_copies DROP COLUMN condition;
ALTER TABLE book_copies DROP COLUMN status;

-- Add back the original columns
ALTER TABLE book_copies ADD COLUMN is_new BOOLEAN NOT NULL DEFAULT false;
ALTER TABLE book_copies ADD COLUMN available BOOLEAN NOT NULL DEFAULT true;

-- Rename price back to buy_price
ALTER TABLE book_copies RENAME COLUMN price TO buy_price;

-- Add back rent_price
ALTER TABLE book_copies ADD COLUMN rent_price NUMERIC(10, 2);

-- Re-add constraints
ALTER TABLE book_copies ADD CONSTRAINT ck_book_copies_buy_price CHECK (buy_price IS NULL OR buy_price >= 0);
ALTER TABLE book_copies ADD CONSTRAINT ck_book_copies_rent_price CHECK (rent_price IS NULL OR rent_price >= 0);

-- Make uploaded_by NOT NULL again
-- (Since we might have added copies with null uploaded_by, we first set them to the admin id)
UPDATE book_copies SET uploaded_by = (SELECT id FROM users WHERE role = 'ADMIN' LIMIT 1) WHERE uploaded_by IS NULL;
ALTER TABLE book_copies ALTER COLUMN uploaded_by SET NOT NULL;
