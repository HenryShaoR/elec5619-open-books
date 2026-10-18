# Borrowed-book returns

Administrators use **Book Return** to find an order, preview a refund, and confirm
receipt of the selected physical copies. Bought books and unpaid orders cannot
be returned through this workflow.

For each copy, the server calculates:

```
weeks = ceil(elapsed time since payment / 7 days)
refund = max(actual price paid - weekly rent price * weeks, 0)
```

A week means seven elapsed 24-hour days, independent of daylight saving time.
Any positive fraction rounds up; exactly zero elapsed time is zero weeks.
The payment confirmation time (`orders.paid_at`) starts the loan. Legacy paid
orders without that timestamp use their original creation time, but a positive
automatic refund still requires a verified Stripe charge.

The book price is `order_books.actual_price`, not today's listing price. New
checkouts freeze `borrow_rent_price` on each borrowed order line. V14 backfills
historical loans from the matching `book_copies.copy_id`; an older rental rate
cannot be reconstructed if that listing was already edited. A missing rate
requires review rather than treating it as free. Shipping and tax are not part
of this refund formula.

## Admin API

Every route requires an active administrator session.

| Method and path | Request | Result |
| --- | --- | --- |
| `POST /api/admin/orders/{orderId}/returns/preview` | `{ "bookCopyIds": [10, 11] }` | Per-copy borrowing periods and refund amounts; no changes. |
| `POST /api/admin/orders/{orderId}/returns` | `{ "bookCopyIds": [10, 11], "expectedRefundAmount": 44.00 }` | Records the returns, restores stock, and queues positive refunds. |
| `GET /api/admin/orders/{orderId}/returns` | — | Recorded return calculations and current refund states. |

IDs identify physical copies (`order_books.book_id`), not edition IDs or ISBNs.
Requests accept 1–100 distinct IDs belonging to the order. A changed preview
amount returns 409, so an administrator cannot accidentally confirm a different
amount after crossing a weekly boundary. The server always computes the amount;
the expected value is only a confirmation check.

## Refund processing and retries

V14 adds `book_returns`, with one immutable calculation per `(order_id, book_id)`.
The order is locked first, followed by selected copy/order-book rows in copy-ID
order. The return timestamp, stock update, and refund record commit in one
transaction. No Stripe request occurs inside those locks.

The refund worker sends the calculated partial amount to the order's recorded
Stripe Charge, using a stable `book-return-{returnId}` idempotency key. Pending
refunds are retrieved by their provider ID until confirmed. A lost response
retries the same frozen request. An unknown result approaching Stripe's
idempotency retention window moves to `REVIEW`, avoiding a second payout.

`REQUESTED`, `PROCESSING`, and `PENDING` do not mean money has been refunded.
`SUCCEEDED` is recorded only after provider confirmation. `FAILED` and `REVIEW`
require investigation. Zero amounts become `NO_REFUND` without calling Stripe.
The admin screen polls active refunds and shows each state.

Repeated or concurrent returns reuse the original record. They cannot enqueue a
second refund or make a copy available after it has been borrowed again. A
partial return leaves the original order/payment status intact; individual
refunds live on the return records, independently of payment-recovery refunds.
