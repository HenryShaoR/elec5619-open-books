# Sell and eBook integration handoff

| Area | Sell | eBook |
| --- | --- | --- |
| Catalogue | Sell creates a physical `BookCopy` under an existing or new `BookEdition`. Available copies appear in the shared catalogue. | Admin upload creates an ordinary `BookEdition` with `book_type = EBOOK`, `url` holding a private S3 key, `price` for buying, and `borrow_price` for borrowing. The shared catalogue and details endpoints return metadata and prices, never the key. |
| Cart and checkout | Existing physical checkout selects a copy by edition, condition, and price. `SellOrderPort.quote/claim(copyId)` is available for a future exact-copy flow. | The current cart and checkout only accept physical copies. Add a digital line identified by `editionId + BUY/BORROW`. Read the price again from `BookEdition` on the server and record an immutable snapshot. No digital cart action is currently shown. |
| Payment | Existing Stripe checkout handles physical orders. | Use the persisted digital order total and order ID after checkout supports digital lines. |
| Purchase history | Review durable seller, title, and price snapshots for physical orders. | Read digital order lines, mode, paid price, payment status, and order date from the order record. |
| Access | Physical fulfilment is outside Sell. | Confirmed payment must grant permanent BUY or limited BORROW access. An authenticated reader/download endpoint must verify that access before reading the private S3 object. |

The eBook catalogue and upload are ready. Digital checkout, payment, history, entitlement, and download still require work by the order and access owners. Agree on the borrow duration before implementing the entitlement.
