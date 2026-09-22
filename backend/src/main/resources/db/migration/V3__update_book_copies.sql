ALTER TABLE book_copies ALTER COLUMN uploaded_by DROP NOT NULL;
ALTER TABLE book_copies DROP CONSTRAINT ck_book_copies_buy_price;
ALTER TABLE book_copies DROP CONSTRAINT ck_book_copies_rent_price;
ALTER TABLE book_copies RENAME COLUMN buy_price TO price;
ALTER TABLE book_copies DROP COLUMN rent_price;
ALTER TABLE book_copies DROP COLUMN is_new;
ALTER TABLE book_copies ADD COLUMN condition VARCHAR(20) NOT NULL DEFAULT 'NEW';
ALTER TABLE book_copies DROP COLUMN available;
ALTER TABLE book_copies ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE';
