# Tickets

All new user requests to administrators use tickets. `Ticket` is an abstract JPA
entity with joined inheritance; `BookReturnTicket`, `BookRefundTicket`,
`SellBookTicket`, and `GeneralTicket` provide the type-specific data. The shared
service owns lifecycle transitions; four handlers validate and execute each type.

## User interface

- Purchase History displays each individual physical copy. A paid borrowed item
  offers **Return**, a paid purchased item offers **Refund**, and a returned loan
  displays **Returned**. eBooks and audiobooks offer neither financial action.
- Refund modals collect a description and expected amount. The admin decides the
  actual payment. Existing Draft requests resume; Open requests link to their ticket.
- **Sell a book** performs ISBN lookup and opens a sell-request form. Publication
  happens only after approval. Existing listings stay available.
- **My Tickets** is in the account menu. It lists drafts, submitted requests, and
  decisions, and offers new General requests.
- Admin tabs are **Return Book**, **Refund Book**, **Sell Book**, and **Ticket**.
  The last tab contains General tickets only. Each defaults to Open requests and
  can show Closed requests.

## Lifecycle and access

`DRAFT -> OPEN -> CLOSED`. A draft is private to its owner. Only its owner can
submit it. Drafts and Open tickets can be edited; Open tickets can be cancelled.
Cancellation closes the ticket with `CANCELLED`. Admin decisions use `APPROVED`,
`REJECTED`, or `RESOLVED` (General tickets). Closed tickets cannot be reopened or
edited; a user can raise another eligible request.

Every edit, submission, cancellation, and decision supplies the last observed
`version`. Concurrent or outdated decisions return 409. The submitted ticket's
physical item and sell ISBN cannot be changed. Descriptions, expected refund
amounts, and sell prices can still be edited while Open.

Users may access only their own tickets, and active admin permissions are checked
on every admin route. Suspended users cannot create or manage tickets. Subject
is required at submission; descriptions are optional for every ticket type.
Drafts can retain incomplete text.
There are no conversation threads, attachments, email notifications, priorities,
or assignment workflows.

## Financial behavior

Return tickets apply only to borrowed physical copies. Approval requires physical
receipt and the latest server preview. The first and only borrowing refund is:

```
weeks = ceil(elapsed time from payment confirmation / 7 days)
refund = max(order item price paid - saved weekly rental rate * weeks, 0)
```

Exactly zero elapsed time is zero weeks; any fraction of a week rounds up. The
return timestamp and calculation use the same instant. Historical paid orders
can fall back to their creation timestamp, but any positive refund still requires
a verified Stripe charge. A missing saved rental rate requires investigation.
The copy is restocked and a durable refund recorded atomically with ticket closure.
A borrowed copy cannot have a separate Refund ticket, even after being returned.

Refund tickets apply only to purchased physical copies. Admins choose an amount
in cents using a slider from zero to the original item price minus amounts already
refunded or committed. The expected amount is a request, never payment authority.
No eligibility deadline or physical receipt requirement is enforced. Purchased
refunds do not restock the copy. Zero amounts close without a Stripe call.

Order-level checks include both item refund queues and recovery refunds for the
same provider PaymentIntent. Failed or uncertain refund records remain reserved
until investigated, preventing a second payout while the original is unresolved.

Ticket state records the admin decision; `refundStatus` records payment progress.
`REQUESTED`, `PROCESSING`, and `PENDING` are not successful payments. Background
workers call Stripe after the decision transaction commits. They use stable
idempotency keys and retrieve known provider refunds instead of creating another.
An unknown result older than 23 hours is held for `REVIEW`; failures are shown on
the ticket. Existing `book_returns` records and pending refunds continue to work.

## Sell approval

Sell tickets now offer a copy to the bookstore. Before approving, the seller must
finish Stripe Connect test-mode payout setup from the Sell page. The admin opens
**Approve & add copy** and uses the shared inventory modal to set resale and
optional rental prices for exactly one pre-owned copy. The seller receives the
amount requested on the ticket, independently of the admin's resale price.

Approval creates platform-owned inventory and a durable seller-payment request in
one transaction. The admin endpoint immediately attempts the Stripe transfer
after commit; background retries recover interruptions without creating another
copy or payment. Existing listings and historical approvals are preserved without
retroactive payments. See [Seller payouts](seller_payouts.md) for setup, API payloads,
and payment semantics. Digital formats remain ineligible for physical resale.

## API

All user routes require an active session. User IDs and admin IDs are derived
from that session; they cannot be chosen in a payload.

| Method | Path | Purpose |
| --- | --- | --- |
| POST | `/api/tickets` | Create a Draft; returns 201 and its version |
| GET | `/api/tickets` | List the current user's tickets |
| GET | `/api/tickets/{id}` | Read an owned ticket |
| PUT | `/api/tickets/{id}` | Edit editable fields with `version` |
| POST | `/api/tickets/{id}/submit` | Submit with `{ "version": 0 }` |
| POST | `/api/tickets/{id}/cancel` | Cancel an Open ticket with its version |
| GET | `/api/admin/tickets?type=REFUND&state=OPEN` | Filter submitted tickets |
| GET | `/api/admin/tickets/{id}` | Read a submitted ticket |
| POST | `/api/admin/tickets/{id}/preview` | Preview return calculation or refund limits |
| POST | `/api/admin/tickets/{id}/resolve` | Make a final admin decision |

Example refund draft:

```json
{
  "type": "REFUND",
  "subject": "Refund: Dune",
  "description": "The copy arrived damaged.",
  "orderId": 5,
  "bookCopyId": 11,
  "expectedAmount": 12.34
}
```

For Sell tickets use `type: "SELL"`, `isbn`, and `price` (the amount the seller wants to receive), with no order item.
For General tickets use `type: "GENERAL"`, subject, and description.
For Return tickets use `type: "RETURN"` and the exact order/copy IDs.

Example admin decision:

```json
{
  "version": 2,
  "resolution": "APPROVED",
  "adminNote": "Partial refund approved.",
  "refundAmount": 12.34
}
```

Return approval additionally requires `received: true`, and `refundAmount` must
match the preview. Sell approval additionally requires the one-copy inventory payload documented in [Seller payouts](seller_payouts.md#api). Rejections require no payment amount. An outdated version or
changed preview returns 409 without executing the decision.

## Migration and replaced routes

V21 adds `tickets`, four joined subtype tables, and the purchased-item refund
queue `ticket_refunds`. V22 adds Connect account identities and seller buyout payments. It retains historical return and payment data. Flyway
applies the migration on backend startup; no previous migration is rewritten.
The old `/api/admin/orders/{id}/returns` endpoints and standalone Book Return UI
are removed. `POST /api/sell/listings` is also removed; lookup, existing-listing
reads, withdrawals, and public listing reads remain available.

## Verification

```sh
cd backend
./gradlew test
```

The ticket and payment integration tests use isolated random schemas in PostgreSQL.
They use Docker/Testcontainers when available, or a dedicated test database:

```sh
PAYMENTS_TEST_DB_URL=jdbc:postgresql://127.0.0.1:55439/postgres \
PAYMENTS_TEST_DB_USER=postgres ./gradlew test
```

Optional `PAYMENTS_TEST_DB_PASSWORD` supplies the test password. Without either
Docker or the test URL, PostgreSQL integration tests are skipped. Provider calls
are mocked; tests do not move real money. Coverage includes ownership, lifecycle,
joined persistence, digital restrictions, duplicate/concurrent requests and
approvals, refund limits, return stock changes, and seller/ISBN preservation.

```sh
cd frontend
npm test
npm run build
npm run lint
```

Frontend tests use Node's built-in runner and TypeScript stripping (Node 22.6+,
with the supplied flag; Node 24 recommended). They cover the per-item actions,
draft resumption, digital restrictions, and remaining refund amounts.
