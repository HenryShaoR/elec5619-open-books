# Sell module

This module lets a signed-in user offer one second-hand physical copy to the bookstore.
The seller's requested payment and the bookstore's resale/rental prices are separate.
See [Seller payouts](seller_payouts.md) for Stripe Connect setup and the buyout flow. It lives in
`backend/.../bookStore/sell/`, `frontend/src/api/sell.ts`, and
`frontend/src/pages/SellPage.tsx`. The `/sell` page opens a Sell ticket form; admins approve it under **Sell Book**.

## API

Seller management endpoints require the existing session cookie. A suspended
account cannot use them. The server derives the seller from the session;
clients cannot supply an owner ID. The public edition-listings endpoint is
read-only and needs no sign-in.

| Method | Path | Purpose |
| --- | --- | --- |
| GET | `/api/sell/lookup/{isbn}` | Validate ISBN-10/13 and look up local catalogue, then OpenLibrary. |
| POST | `/api/tickets` | Create a Sell draft with `type: "SELL"`, subject, description, ISBN, and price. Submit it through the ticket API for admin approval. |
| GET | `/api/sell/listings` | List the current user's active and inactive copies. |
| DELETE | `/api/sell/listings/{id}` | Make only the current user's copy unavailable (204). The row is retained. |
| GET | `/api/sell/public/editions/{editionId}/listings` | List available physical copies, including each `copyId` as response `id`, for the catalogue/cart. |

Ticket approval performs its own ISBN lookup, so book metadata cannot be forged by the
browser. It reuses `BookEdition` for shared metadata and stores ownership,
used condition, and the admin's resale/rental prices in `BookCopy`. V21 stores the approval request; V22 records the seller's requested payment and Connect destination.
Only approved copies appear in the public catalogue; existing listings remain available.
The former `POST /api/sell/listings` endpoint is removed. See [Tickets](tickets.md) for the API.
New approved copies belong to the bookstore's approving administrator; the seller receives a test Stripe Connect transfer for the requested amount. Existing seller-owned listings remain unchanged. The seller's ISBN input is a search key. The server fills the catalogue edition's
ISBN from the matched book record and generates a separate ID for the seller's
listing; the seller does not choose either stored ID.

## Ownership and integration

- Sell owns its controller, service, repository, request/response DTOs, error
  handler, API client, and page. Shared frontend files register `/sell` and its account menu link. The shared format classifier is used by both Sell and the admin book upload flow.
- The existing `BookAdminService` is used internally for ISBN lookup and to
  create a missing catalogue edition. The admin HTTP endpoints remain admin
  only.
- The order backend injects `SellOrderPort`. `quote(copyId)` returns a server-side
  `SellOrderQuote(copyId, editionId, sellerId, title, isbn13, coverImage,
  unitPrice, isNew)`. `claim(copyId)` obtains a database write lock, checks
  availability, marks the copy unavailable, and returns the same snapshot.
  Call `claim` inside the order transaction; it requires an existing transaction.
- Current physical checkout selects and reserves an available `BookCopy` by edition, condition, and price. Seller listings therefore use the existing physical checkout without invoking `SellOrderPort` directly. The cart does not choose a concrete seller copy; a future exact-listing purchase flow would need `copyId` support.
- Current order and purchase-history code should be reviewed by its owner for durable title, price, seller, and ID snapshots; old history must not depend on today's listing price.
- Payment integration belongs to checkout/order. The payment module receives
  `orderId`, persisted payable amount, currency, and an idempotency key from
  order, then reports a verified payment result back to order. It should not
  call Sell or take an amount from the browser.
- `SellOrderPort` is an optional exact-copy integration contract. Current physical checkout performs its own copy reservation and uses Stripe payment; order owners must avoid calling `claim` on an already reserved copy.

## Initial-version limits

- One publish action lists one second-hand physical copy. It supports a buy
  price; listing edits, photos of a used copy, borrowing, and shipping details
  are not included.
- Format classification rejects ISBNs recognized as eBooks or audiobooks; unknown Open Library formats are accepted as paper books. New editions use the generic `PHYSICAL` type.
- Copy status distinguishes Available, Removed, Rented, and Sold.
