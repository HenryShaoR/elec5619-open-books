-- Convert any remaining ISBN-10 values to ISBN-13 by recalculating the checksum if isbn13 is not present
UPDATE book_edition e1
SET isbn13 = calc.new_isbn13
FROM (
    SELECT edition_id,
           '978' || SUBSTRING(clean_isbn10, 1, 9) ||
           ((10 - ((38 +
               SUBSTRING(clean_isbn10, 1, 1)::INT * 3 +
               SUBSTRING(clean_isbn10, 2, 1)::INT +
               SUBSTRING(clean_isbn10, 3, 1)::INT * 3 +
               SUBSTRING(clean_isbn10, 4, 1)::INT +
               SUBSTRING(clean_isbn10, 5, 1)::INT * 3 +
               SUBSTRING(clean_isbn10, 6, 1)::INT +
               SUBSTRING(clean_isbn10, 7, 1)::INT * 3 +
               SUBSTRING(clean_isbn10, 8, 1)::INT +
               SUBSTRING(clean_isbn10, 9, 1)::INT * 3
           ) % 10)) % 10) AS new_isbn13
    FROM (
        SELECT edition_id, REGEXP_REPLACE(isbn10, '[^0-9X]', '', 'gi') AS clean_isbn10
        FROM book_edition
        WHERE (isbn13 IS NULL OR isbn13 = '')
          AND isbn10 IS NOT NULL
    ) sub
    WHERE LENGTH(clean_isbn10) = 10
) calc
WHERE e1.edition_id = calc.edition_id
  AND NOT EXISTS (SELECT 1 FROM book_edition e2 WHERE e2.isbn13 = calc.new_isbn13);

-- Drop isbn10 column from book_edition
ALTER TABLE book_edition DROP COLUMN IF EXISTS isbn10;
