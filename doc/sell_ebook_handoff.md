# Sell and eBook integration handoff

This independent branch is based on `origin/main` as of 2026-10-18. Shared backend order, payment, cart, catalogue, and purchase-history files are unchanged. Shared frontend files register the Sell and admin eBook pages and add the paper/eBook upload tabs.

| Area | Sell status | eBook status / required integration |
| --- | --- | --- |
| Catalogue and cart | Seller creates a physical `BookCopy`; the existing catalogue includes available physical copies. The cart chooses by edition, condition, and price, so it does not guarantee a particular seller listing. | `GET /api/ebooks` and `GET /api/ebooks/{editionId}` expose digital offers separately. Customers can browse `/ebooks` and view `/ebooks/:id`; the paper search and cart do not include digital editions. Cart owners must store `editionId + BUY/BORROW` as a digital line. |
| Checkout and order | Existing checkout locks and reserves a physical copy and uses its server-side price. `SellOrderPort.quote/claim(copyId)` is available for an exact-copy flow, but current checkout does not call it. | `EbookOrderPort.quote(editionId, BUY/BORROW)` returns a server-side price and rejects unavailable offers. Checkout does not call it. Existing order lines require a physical `BookCopy`, so the order schema and checkout need a digital line type before eBook buy/borrow works. |
| Payment | Physical checkout uses the team's Stripe payment flow. Sell needs no separate payment endpoint. | Payment should use the persisted digital order total, currency, and order ID after checkout supports eBook lines. The browser price is display-only. |
| Purchase history | Existing history reads physical orders. Its owner should check durable price/title snapshots for seller listings. | History needs digital order lines with edition, mode, price paid, order date, and payment status. Current history has no eBook entries. |
| Entitlement and delivery | None. | After confirmed payment, order must establish permanent BUY or time-limited BORROW entitlement. A guarded download or reader endpoint must verify entitlement before accessing the private S3 object. No EPUB URL or S3 key is exposed by this module. |

The eBook upload/catalogue/quote APIs are ready for the order team to consume. eBook purchase, borrow, payment, history, and download are **not implemented end to end** in this branch. Agree on borrow duration and digital order-line schema with the order owner before wiring the shared checkout. The frontend `EbookOfferPicker` is a callback component for that future flow; it is not mounted in the current storefront.

The paper admin page rejects a recognized eBook ISBN in the UI. Its existing paper POST backend is unchanged and still needs a server-side format guard from the paper-book owner. `UNKNOWN` Open Library formats require manual review.
