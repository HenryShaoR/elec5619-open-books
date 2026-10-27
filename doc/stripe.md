# Stripe payments

The bookstore uses Stripe-hosted Checkout, card payments, and AUD. It collects payments on the store's Stripe account. The existing shipping rule (AUD 4.99 below AUD 50) and 8% tax calculation are preserved; this implementation does not add UniMarket's marketplace surcharge. Review the store's tax policy before a live launch.

## Local setup

Set these **backend-only** values in `backend/.env`:

```dotenv
STRIPE_SECRET_KEY=sk_test_...
STRIPE_WEBHOOK_SECRET=whsec_...
```

Sandbox mode and `http://localhost:5173` are the defaults. Only set `STRIPE_LIVEMODE` or `FRONTEND_BASE_URL` when overriding those defaults.

No publishable key, Stripe.js, or frontend secret is needed for this hosted redirect flow. Existing frontend environment files are unused by payments.

1. Start PostgreSQL, Redis, the backend, and frontend as usual. Flyway applies pending migrations (including V13) automatically; do not edit applied migrations.
2. Log the Stripe CLI into the **same account and sandbox** as the backend key.
3. Forward events:

   ```sh
   stripe listen --events checkout.session.completed,checkout.session.expired,checkout.session.async_payment_succeeded,checkout.session.async_payment_failed --forward-to localhost:8080/api/webhooks/stripe/platform
   ```

4. Copy that listener's `whsec_...` into the backend environment and restart the backend.
5. Sign in, add available books, and click **Pay securely with Stripe**. Use an application-created Checkout Session and Stripe's test card `4242 4242 4242 4242`, a future expiry, and any valid test CVC/postcode. A generic `stripe trigger` fixture has no matching local order and cannot fulfill one.
6. The return page polls the authenticated payment API. The cart clears only after verified payment confirmation. Purchase history links to payment details, including cancelled/refunded orders. The return page provides Back to Gallery and Purchase History buttons.

For deployment, use an HTTPS frontend URL, a live key with `STRIPE_LIVEMODE=true`, and the deployed endpoint's own signing secret. Register **snapshot** Checkout events at `/api/webhooks/stripe/platform`. The pinned Java SDK is `34.0.0` (API `2026-09-30.endive`). Incoming events supply a Session ID; the worker retrieves current state with the SDK instead of depending on the incoming event's object schema.

## API

Every checkout/order route requires the current buyer's session cookie. Other users receive 404 for an order they do not own. The webhook authenticates solely with `Stripe-Signature` and does not access Redis/browser sessions.

| Method / path | Behavior |
| --- | --- |
| `POST /api/checkout` | Reserve a cart and create/reuse its payment attempt. Require `Idempotency-Key` (8–128 letters/digits/underscores/hyphens). Body remains `{items: [{editionId,isNew,quantity,mode,unitPrice}]}`. |
| `POST /api/orders/{id}/checkout` | Resume the order's one existing attempt. |
| `GET /api/orders/{id}/payment` | Return payment status and authoritative monetary breakdown; pending open/processing attempts refresh from the saved Stripe Session at most once per 10 seconds. |
| `POST /api/webhooks/stripe/platform` | Verify the exact body/signature/environment/platform context, insert into a unique durable inbox, then return 200. Storage failure returns 5xx. |

Checkout and status responses:

```json
{
  "orderId": 123,
  "totalAmount": 26.59,
  "orderStatus": "PENDING",
  "paymentStatus": "OPEN",
  "checkoutUrl": "https://checkout.stripe.com/...",
  "currency": "aud",
  "subtotalCents": 2000,
  "shippingCents": 499,
  "taxCents": 160,
  "totalCents": 2659,
  "expiresAt": "2026-10-17T08:00:00Z"
}
```

`checkoutUrl` is null unless the order has a usable open Session. `totalAmount` is retained for compatibility; cents are authoritative. Purchase-history orders include `stripeCheckout` so historical simulated purchases do not link to nonexistent Stripe records.

400 indicates an invalid cart/key, unavailable stock, or a changed listing price; 401 means sign-in is required; 409 indicates another cart is reserved; 503 means Stripe configuration or the provider request needs attention/retry. Retry with the same cart/key after a network error. A successful HTTP response creates a reservation, not proof of payment.

## Durability and inventory

* A buyer row lock serializes checkout requests; a unique partial index permits one pending Stripe order per buyer. Same-cart requests reuse the pending attempt even with different keys. An old exact key keeps returning its original order. A different cart must wait for the pending checkout's reservation to expire. There is no buyer order-cancellation API.
* Candidate copies are locked in primary-key order. Listing prices select a server-owned price tier; arbitrary browser totals are never charged. Item prices, shipping, tax, and total are frozen at reservation time. Integer cents use exact conversion and tax uses HALF_UP rounding.
* Both buy and borrow checkout items charge the copy's full `buy_price` upfront. A non-null `rent_price` is still required for borrowing eligibility; it is not the upfront charge. Borrowed order lines retain `transaction_mode = borrow` and snapshot the full amount paid in `actual_price`.
* Each checkout stores its payment summary directly on `orders` (see [Payment fields on orders](order_model.md#payment-fields-on-orders)): `payment_id`, `stripe_charger_id`, `amount` (cents), `currency`, `status`, `created_at`, and `paid_at`. The Charge ID is retrieved through `payment_intent.latest_charge`, validated against the Session, and saved atomically with confirmation. V13 moves existing payment records into orders and removes the separate `payments` table; historical charge details are filled by reconciliation.
* Each order has one durable attempt and one stable Stripe creation key. Provider IDs are unique. The Session/PaymentIntent carry order and attempt IDs. URL, expiry, and pricing parameters remain frozen across retries. Stripe I/O occurs outside database transactions.
* Reservations/Checkout Sessions last one hour. Inventory remains unavailable until a verified payment or provider-confirmed expiry. Browser redirects and local deadlines alone cannot fulfill an order or release stock. Stripe's `cancel_url` only returns an unpaid buyer to the store; it does not cancel an order.
* Return-page status checks retrieve the saved Stripe Session immediately for a pending payment and use the same verified confirmation service as webhooks. A persisted, atomic 10-second throttle prevents repeated provider calls across tabs/instances. A temporary Stripe outage returns the saved status for polling to retry; no redirect parameters are accepted as proof of payment. Webhooks and scheduled reconciliation continue to handle payments when buyers do not return.
* The inbox worker retrieves current Stripe state and validates amount, currency, environment, order metadata, client reference, expiry, and provider associations. Confirmation and inbox completion commit together. Duplicate/stale events cannot reverse payment or fulfill twice.
* Payment reconciliation also retrieves missing Charge IDs and paid timestamps for backfilled successful/refunded payments. It runs every 30 seconds over due records (initial check after two minutes, subsequent checks after five). It recovers missing webhook confirmations and expires overdue Sessions. Temporary failures retain reservations safely.
* Event/refund jobs use PostgreSQL `SKIP LOCKED` claims and five-minute leases. A crash leaves work recoverable. Event failures back off and enter `FAILED` after 12 attempts. Expired worker failures cannot overwrite an already completed job.
* Extra successful Sessions and late collected payments create unique durable automatic refunds. The refund worker uses a stable key, persists the provider refund ID, and polls pending refunds until success/failure. API acceptance does not mean refund completion. An already accepted order/payment remains intact when an additional payment is refunded.

## Recovery and operations

Use logs and the following queries to find stuck work. Do not expose raw webhook payloads publicly; they can contain buyer information.

```sql
SELECT event_id, event_type, status, attempts, received_at, last_error
FROM stripe_webhook_events
WHERE status <> 'PROCESSED' ORDER BY received_at;

SELECT id, order_id, status, session_id, payment_intent_id, created_at, last_error
FROM payment_attempts
WHERE status IN ('CREATING', 'PROCESSING', 'REVIEW') ORDER BY created_at;

SELECT id, attempt_id, status, stripe_refund_id, attempts, last_error
FROM payment_refunds
WHERE status <> 'SUCCEEDED' ORDER BY created_at;
```

Alert on old inbox records, `FAILED` events, `REVIEW` attempts/refunds, failed refunds, and reservations that remain unresolved after expiry. After correcting a failed event's cause, requeue its **existing** row:

```sql
UPDATE stripe_webhook_events
SET status = 'PENDING', attempts = 0, next_attempt_at = now()
WHERE event_id = '<reviewed-event-id>' AND status = 'FAILED';
```

A Session creation still unknown after 29 minutes enters `REVIEW` and retains inventory. The worker does not create Sessions with less than Stripe's required 30 minutes remaining. Reconcile using Stripe request logs and `payment_attempt_id` metadata, persist the discovered Session association after verifying it belongs to that attempt, then replay its verified event or restore `OPEN` with `next_check_at=now()`. If no Session exists, confirm that fact before cancelling/releasing the order under locks. Never release on a timeout alone.

A refund with no saved provider ID older than 23 hours goes to `REVIEW`, rather than recreating it beyond Stripe's idempotency retention window. Resolve it against Stripe's refund/request records before retrying; persist an existing refund ID and restore `PENDING` for polling. Definitive failed refunds remain `FAILED` for investigation. Provider-side success followed by a local crash is safe to retry with the original key within the recovery window.

This implements the specification's buyer-payment milestone plus automatic duplicate/late-payment recovery. Seller Connect onboarding, seller ledgers/transfers, fulfillment settlement, general/partial refund APIs, dashboard refund/dispute synchronization, and an operator UI are separate follow-on work. Unsupported event types are retained and marked processed without changing payments. Configure only the documented Checkout events for this endpoint.

## Verification

```sh
cd backend
./gradlew test
```

PostgreSQL integration tests run automatically when Docker is available using Testcontainers. Alternatively, supply a **dedicated local test database**:

```sh
PAYMENTS_TEST_DB_URL=jdbc:postgresql://127.0.0.1:55439/postgres \
PAYMENTS_TEST_DB_USER=postgres ./gradlew test
```

The suite creates a random schema, applies all migrations, and runs actual JPA/JDBC locking and uniqueness tests. It does not use the application's `.env` or real Stripe credentials. Without Docker or the explicit test URL, only the PostgreSQL integration class is skipped. Tests cover competing buyers, concurrent same-buyer checkouts, changed browser prices, duplicate/reordered events, unexpected second payments, expiry/payment races, durable inbox leases, transaction rollback, lost provider responses, ownership, pending refunds, SDK request parameters, and valid/tampered/stale/wrong-context signatures.

```sh
cd frontend
npm run build
npm run lint
```

A real Stripe sandbox Checkout/CLI walkthrough remains necessary before enabling live payments.

References: [Stripe Java SDK](https://github.com/stripe/stripe-java), [Checkout Session creation and expiry](https://docs.stripe.com/api/checkout/sessions/create), [signed webhooks](https://docs.stripe.com/webhooks), [idempotent requests](https://docs.stripe.com/api/idempotent_requests).

## Seller buyouts

New Sell ticket approvals use Stripe Connect **test-mode transfers**, independently of checkout and refunds. See [Seller payouts](seller_payouts.md) for Express onboarding, funding requirements, immediate transfer attempts, and retry behavior.
