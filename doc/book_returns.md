# Borrowed-book returns

Book returns now use `BookReturnTicket`, created from the **Return** button on an
individual borrowed physical book in Purchase History. Admins review requests in
**Return Book**, preview the rental deduction, confirm receipt, and approve or
reject the ticket. See [Tickets](tickets.md) for the lifecycle, API, and tests.

The server calculates `max(price paid - weekly rent * ceil(elapsed weeks), 0)` from
the saved order prices. Any positive fraction of a week counts as a full week.
The return restores the exact physical copy and queues the calculated Stripe
refund in the same database transaction as ticket closure. A returned borrowed
book cannot have a separate Refund ticket. eBooks and audiobooks cannot be returned.

The previous standalone admin return API and panel have been removed. Historical
`book_returns` records, their refund calculations, and pending Stripe processing
are retained. The existing worker still uses stable `book-return-{returnId}` keys
and polls known provider refunds. Approval is distinct from provider-confirmed
payment: only `SUCCEEDED` means the refund completed; `FAILED` and `REVIEW` require
investigation. Zero-value returns use `NO_REFUND` and do not call Stripe.
