import type { ReactNode } from "react";
import type { PurchaseOrder } from "../../api/purchaseHistory";
import {
  groupPurchasedBooks,
  type PurchaseHistoryGroup,
} from "../../utils/purchaseHistory";

const currency = new Intl.NumberFormat("en-AU", {
  style: "currency",
  currency: "AUD",
});

interface OrderCardProps {
  order: PurchaseOrder;
  headerAction?: ReactNode;
  renderBookAction?: (book: PurchaseHistoryGroup) => ReactNode;
  returnStatusDisplay?: "badge" | "quantity";
}

/** Shared order summary for purchase history and admin order workflows. */
export function OrderCard({
  order,
  headerAction,
  renderBookAction,
  returnStatusDisplay = "quantity",
}: OrderCardProps) {
  return (
    <article className="rounded-lg border border-openbook-line bg-openbook-50 p-6">
      <div className="flex flex-wrap items-center justify-between gap-4 border-b border-openbook-line pb-4">
        <div>
          <h2 className="font-serif text-2xl font-bold text-openbook-900">
            Order ID: #{order.orderId}
          </h2>
          <p className="mt-2 text-sm text-openbook-600">
            Purchase Date: {new Date(order.orderDate).toLocaleDateString()}
          </p>
        </div>
        <span className="rounded-lg border border-openbook-line bg-white px-3 py-2 text-sm font-medium text-openbook-900">
          {order.orderStatus}
        </span>
      </div>

      {headerAction}
      <div className="divide-y divide-openbook-line">
        {groupPurchasedBooks(order.books).map((book) => (
          <div
            key={book.key}
            className="flex items-center justify-between gap-4 py-5"
          >
            <div className="min-w-0">
              <div className="flex flex-wrap items-center gap-3">
                <h3 className="font-serif text-xl font-bold wrap-break-word text-openbook-900">
                  {book.bookTitle}
                </h3>
                <span className="rounded-lg border border-openbook-line bg-white px-3 py-1 text-xs font-semibold text-openbook-900">
                  {book.transactionMode === "borrow"
                    ? returnStatusDisplay === "badge" &&
                      book.returnedQuantity === book.quantity
                      ? "Returned"
                      : "Borrow"
                    : "Buy"}
                </span>
              </div>
              <div className="mt-3 space-y-2 text-sm text-openbook-600">
                <p>ISBN-10: {book.isbn10 || "—"}</p>
                <p>ISBN-13: {book.isbn13}</p>
                <p>Unit Price: {currency.format(book.paymentAmount)}</p>
                {returnStatusDisplay === "quantity" &&
                  book.returnedQuantity > 0 && (
                    <p className="font-semibold">
                      Returned: {book.returnedQuantity} of {book.quantity}
                    </p>
                  )}
                {book.transactionMode === "borrow" && (
                  <p>
                    Borrowing Price:{" "}
                    {book.borrowingRates.map((rate) => (
                      <span
                        key={rate.price ?? "unavailable"}
                        className={
                          book.borrowingRates.length > 1 ? "block" : undefined
                        }
                      >
                        {rate.price == null
                          ? "Unavailable"
                          : `${currency.format(rate.price)} / week`}
                        {book.borrowingRates.length > 1 &&
                          ` (${rate.quantity} ${rate.quantity === 1 ? "copy" : "copies"})`}
                      </span>
                    ))}
                  </p>
                )}
              </div>
              {renderBookAction?.(book)}
            </div>
            <div className="shrink-0 text-right text-openbook-900">
              <p className="text-xs font-semibold text-openbook-600">
                Quantity
              </p>
              <p className="mt-1 text-xl font-bold tabular-nums">
                {book.quantity}
              </p>
            </div>
          </div>
        ))}
        {order.books.length === 0 && (
          <p className="py-5 text-sm text-openbook-600">
            No books are recorded for this order.
          </p>
        )}
      </div>

      <div className="flex justify-between border-t border-openbook-line pt-4 font-semibold text-openbook-900">
        <span>Order Total</span>
        <span>{currency.format(order.totalAmount)}</span>
      </div>
    </article>
  );
}
