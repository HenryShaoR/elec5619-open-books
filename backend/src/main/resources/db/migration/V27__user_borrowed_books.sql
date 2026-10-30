CREATE TABLE user_borrowed_books (
    user_id      BIGINT PRIMARY KEY REFERENCES users(id),
    order_id     BIGINT NOT NULL REFERENCES orders(order_id),
    book_copy_id BIGINT NOT NULL UNIQUE REFERENCES book_copies(copy_id),
    borrowed_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    FOREIGN KEY (book_copy_id, order_id) REFERENCES order_books(book_id, order_id)
);

-- Backfill active borrowed books from past paid/completed orders where return_time is NULL
-- and no return record exists in book_returns. Keep at most one active borrow per user (latest).
INSERT INTO user_borrowed_books (user_id, order_id, book_copy_id, borrowed_at)
SELECT DISTINCT ON (o.user_id)
    o.user_id,
    ob.order_id,
    ob.book_id,
    COALESCE(o.paid_at, o.created_time, now())
FROM order_books ob
JOIN orders o ON o.order_id = ob.order_id
WHERE ob.transaction_mode = 'borrow'
  AND ob.return_time IS NULL
  AND o.order_status IN ('PENDING', 'PAID', 'COMPLETED')
  AND NOT EXISTS (
      SELECT 1 FROM book_returns br
      WHERE br.order_id = ob.order_id AND br.book_id = ob.book_id
  )
ORDER BY o.user_id, o.created_time DESC, ob.order_id DESC, ob.book_id DESC
ON CONFLICT DO NOTHING;

