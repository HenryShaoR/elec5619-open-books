-- Digital books reuse book_edition.book_type and the existing url column for
-- a private S3 object key. Only the optional borrowing price needs a column.
ALTER TABLE book_edition ADD COLUMN borrow_price NUMERIC(10, 2);
ALTER TABLE book_edition ADD CONSTRAINT ck_book_edition_borrow_price
    CHECK (borrow_price IS NULL OR borrow_price >= 0);
