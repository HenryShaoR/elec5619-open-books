# Seller buyouts with Stripe Connect (test mode)

A new Sell ticket offers one pre-owned physical book to the bookstore. Its `price`
is the amount the seller receives. On approval, the admin chooses the bookstore's
resale price and optional weekly rental price using the same `AddCopiesModal`
component as `/admin/books/{editionId}/copies`. The copy belongs to the approving
admin/platform and is grouped into the catalogue edition with the same ISBN.
Quantity is fixed at one and condition at Pre-Owned for a Sell ticket.

## Setup

1. Enable Connect on the platform's Stripe sandbox/test account. Configure its
   existing `STRIPE_SECRET_KEY` with a test key and keep `STRIPE_LIVEMODE=false`.
   Seller buyouts explicitly reject live mode.
2. The platform needs enough **available AUD test balance** to cover transfers.
   If funds are unavailable, the approved payment remains pending with an
   explanatory error and retries. See [Stripe transfers](https://docs.stripe.com/api/transfers/create).
3. Set `FRONTEND_BASE_URL` to the browser-facing storefront URL (default
   `http://localhost:5173`). Hosted onboarding returns to `/sell?connect=return`;
   expired links return to `/sell?connect=refresh`, where the seller can continue
   setup to obtain a new link. No client-supplied redirect URL is accepted.
4. Sellers open **Sell a book → Set up Stripe payouts** and complete Stripe-hosted
   Express onboarding as an **individual (personal account)** using test details.
   Account creation explicitly sets `business_type=individual`. The country defaults to AU; optionally
   set `STRIPE_CONNECT_COUNTRY` before creating accounts for another supported
   country. Existing accounts retain their original country.
5. Returning to the Sell page rechecks the account with Stripe. A return URL
   parameter never proves completion. Until setup is verified, the admin cannot
   approve the seller's ticket.

An existing unfinished, unpaid test setup resumes with a fresh personal account
when the seller clicks to continue setup. Stripe accounts are not deleted.
Accounts that completed onboarding or have recorded seller payments are preserved
and require admin review to change, because Express account type cannot be updated
after hosted onboarding has started.

Stripe transfers credit the seller's connected Stripe balance. Bank payouts are
separate and follow Stripe's payout timing. The app does not claim immediate bank
arrival or simulate bank payouts. See [Stripe payout management](https://docs.stripe.com/connect/manage-connected-account-payouts).

## Approval and payment

The admin clicks **Approve & add copy**, enters the resale price and optional
rental price, and confirms **Approve, pay & add copy**. The original requested
seller amount is displayed and cannot be changed by the admin's resale fields.

Within one database transaction the server locks and validates the Open ticket,
rechecks the seller's transfer capability and payout readiness, creates exactly
one platform-owned copy, records an immutable seller-payment request, and closes
the ticket. If copy details or payout setup are invalid, nothing is created and
the ticket stays Open. A rejection never creates inventory or payment.

Immediately after the approval transaction commits, the admin endpoint attempts
the Stripe transfer. Provider I/O never runs in that transaction. A scheduled
worker recovers interrupted requests. Ticket detail pages show the requested
seller amount, transfer status/reference, resale price, and rental price; pending
transfers refresh automatically. The public copy is created at approval, while
its payment obligation remains durable if Stripe needs a retry.

## API

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/api/sell/payout-account` | Recheck the current seller's account; returns `enabled`, `connected`, `ready` |
| POST | `/api/sell/payout-account/onboarding` | Create or resume the current seller's Stripe-hosted test setup; returns `{ "url": "https://connect.stripe.com/..." }` |
| POST | `/api/admin/tickets/{id}/resolve` | Approve the sell buyout using its version and one copy's inventory details |

Both seller routes require an active session. The seller/account/destination
cannot be selected in a request body. Example approval:

```json
{
  "version": 2,
  "resolution": "APPROVED",
  "adminNote": "Received and inspected.",
  "copy": {
    "isNew": false,
    "buyPrice": 24.50,
    "rentPrice": 3.50,
    "amount": 1
  }
}
```

For a ticket requesting $15, this pays the seller $15, lists the bookstore's copy
for $24.50, and enables borrowing at $3.50/week. `rentPrice: null` disables borrowing.
`refundAmount` is unrelated to Sell tickets and cannot change the seller payment.

## Persistence and recovery

V22 adds `seller_connect_accounts`, `seller_payments`, and the approved resale/rent
prices on `sell_book_tickets`. It preserves existing listings and approved tickets;
**historical approvals never receive retroactive transfers**.

Payment amount, currency, seller, and destination are frozen at approval. Unique
constraints and ticket version checks prevent repeated/concurrent approval from
creating duplicate copies or obligations. Workers atomically claim payments and
use a stable `seller-payment-{UUID}` idempotency key. Verified transfer results must
match the stored amount, currency, destination, metadata, and test mode.

`REQUESTED`/`PROCESSING` mean payment is unconfirmed. `SUCCEEDED` means Stripe
confirmed the transfer to the connected account, not bank arrival. Retryable
errors keep the same payment record. After repeated failures, or when an unknown
result approaches Stripe's idempotency retention window, the payment becomes
`REVIEW` and needs investigation instead of another blind transfer. Account
creation likewise persists its request identity before calling Stripe.

## Verification

Run the backend suite against an isolated PostgreSQL test database as described in
[Tickets](tickets.md#verification). Tests mock Stripe and cover test-mode guards,
account ownership/reuse, trusted onboarding callbacks, amount/destination checks,
concurrent approvals/transfers, lost responses, one-copy constraints, and separate
seller/resale prices. Browser verification uses synthetic data and makes no
Stripe payments or onboarding submissions.
