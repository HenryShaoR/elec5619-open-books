# eBook catalogue integration

eBooks are ordinary `book_edition` records with `book_type = EBOOK`. The existing `url` column holds a private S3 object key, not a public link. The `price` column is the buy price; migration `V15__digital_book_price.sql` adds only an optional `borrow_price` column. No eBook table or local S3 container is used.

## Admin flow

The shared admin book page offers Paper Book and eBook tabs. `GET /api/admin/books/external/isbn/{isbn}` retrieves normal metadata and `GET /api/admin/books/external/format/{isbn}` classifies a known format as `PAPER`, `EBOOK`, or `UNKNOWN`. A recognized paper ISBN is rejected by the eBook form; a recognized eBook ISBN is rejected by the paper form and paper POST endpoint. `UNKNOWN` needs manual confirmation.

`POST /api/admin/books/ebook` accepts multipart `book` JSON and an `epub` file. It validates ISBN-13, nonnegative prices, format, file size, and EPUB structure. At least one buy or borrow price is required. The file is stored privately through the existing `S3StorageService`, using the project's `S3_ACCESS_KEY_ID`, `S3_SECRET_ACCESS_KEY`, `S3_REGION`, `S3_BUCKET_NAME`, and `S3_ENDPOINT_URL` environment variables. Keep credentials in the local environment; do not commit them.

## Storefront and remaining order work

The existing `GET /api/books` catalogue includes available eBooks. The shared `/gallery` page filters All, Paper, or eBook, and the normal `/gallery/view/{id}` page displays digital buy and borrow prices. Public book responses do not contain the private object key. The `/ebooks` link redirects to the eBook catalogue filter.

Digital checkout is not yet connected. The cart and checkout currently require physical `BookCopy` inventory. The order owner needs a digital order line with `editionId`, `BUY` or `BORROW`, a server-read price from `BookEdition.price` or `borrowPrice`, and a durable price/title snapshot. Payment should use the persisted order total. Purchase history should read the order snapshot. After payment, the order/access owner must grant permanent buy or time-limited borrow access and expose an authenticated download or reader endpoint. Until that is implemented, the storefront does not offer an eBook cart action or public EPUB URL.
