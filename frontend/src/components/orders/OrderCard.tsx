import type { ReactNode } from "react";
import { Link } from "react-router-dom";
import { ArrowRight, BookOpen, ChevronRight } from "lucide-react";
import type { PurchaseOrder } from "../../api/purchaseHistory";
import {
  groupPurchasedBooks,
  type PurchaseHistoryGroup,
} from "../../utils/purchaseHistory";

const currency = new Intl.NumberFormat("en-AU", {
  style: "currency",
  currency: "AUD",
});

function getStatusBadgeClass(status: string) {
  switch (status.toUpperCase()) {
    case "PAID":
    case "SUCCEEDED":
    case "COMPLETED":
      return "border-emerald-200 bg-emerald-50 text-emerald-800";
    case "PENDING":
    case "OPEN":
    case "CREATING":
    case "PROCESSING":
      return "border-amber-200 bg-amber-50 text-amber-800";
    case "CANCELLED":
    case "EXPIRED":
      return "border-red-200 bg-red-50 text-red-800";
    case "REFUND_PENDING":
    case "REFUNDED":
    case "REVIEW":
      return "border-blue-200 bg-blue-50 text-blue-800";
    default:
      return "border-openbook-line bg-white text-openbook-900";
  }
}

interface OrderCardProps {
  order: PurchaseOrder;
  renderBookAction?: (book: PurchaseHistoryGroup) => ReactNode;
  returnStatusDisplay?: "badge" | "quantity";
}

/** Redesigned concise order card displaying books as gallery-style cards. */
export function OrderCard({
  order,
  renderBookAction,
  returnStatusDisplay = "badge",
}: OrderCardProps) {
  const groupedBooks = groupPurchasedBooks(order.books);
  const totalItems = order.books.length;
  const visibleBooks = groupedBooks.slice(0, 10);
  const hasMore = groupedBooks.length > 10;
  const remainingCount = groupedBooks.length - 10;
  const detailsUrl = `/order-detail?order_id=${order.orderId}`;

  return (
    <article className="rounded-2xl border border-openbook-line bg-openbook-50/70 p-6 shadow-xs transition hover:border-openbook-300">
      <Link
        to={detailsUrl}
        className="flex flex-col gap-4 border-b border-openbook-line pb-5 sm:flex-row sm:items-center sm:justify-between">
        <div>
          <div className="flex flex-wrap items-center gap-3">
            <h2 className="font-serif text-2xl font-bold text-openbook-900 hover:underline">
              Order #{order.orderId}
            </h2>
            <span
              className={`rounded-full border px-3 py-1 text-xs font-semibold ${getStatusBadgeClass(
                order.orderStatus,
              )}`}
            >
              {order.orderStatus}
            </span>
          </div>
          <div className="mt-2 flex flex-wrap items-center gap-x-4 gap-y-1 text-sm text-openbook-600">
            <p>Date: {new Date(order.orderDate).toLocaleDateString()}</p>
            <span>&bull;</span>
            <p>
              {totalItems} {totalItems === 1 ? "book" : "books"}
            </p>
            <span>&bull;</span>
            <p className="font-semibold text-openbook-900">
              Total: {currency.format(order.totalAmount)}
            </p>
          </div>
        </div>

        <div className="shrink-0">
          <div
            className="inline-flex items-center gap-1.5 text-sm font-semibold text-openbook-600 transition hover:text-openbook-700 hover:underline"
          >
            View order details <ChevronRight className="h-4 w-4" />
          </div>
        </div>
      </Link>

      <div className="mt-5">
        {order.books.length === 0 ? (
          <p className="py-8 text-center text-sm text-openbook-500">
            No books are recorded for this order.
          </p>
        ) : (
          <div className="grid grid-cols-2 gap-3.5 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 xl:grid-cols-6">
            {visibleBooks.map((book) => {
              const bookTargetUrl = book.editionId
                ? `/gallery/view/${book.editionId}`
                : undefined;

              const cardContent = (
                <div className="group flex h-full aspect-3/4 flex-col justify-between overflow-hidden rounded-xl border border-openbook-line bg-white shadow-2xs transition hover:-translate-y-0.5 hover:shadow-md">
                  <div className="relative flex aspect-square w-full shrink-0 items-center justify-center overflow-hidden bg-openbook-100">
                    {book.coverImage && (
                      <img
                        src={book.coverImage}
                        alt={book.bookTitle}
                        className="h-full w-full object-cover transition-transform duration-300 group-hover:scale-105"
                        onError={(e) => {
                          (e.currentTarget as HTMLElement).style.display =
                            "none";
                        }}
                      />
                    )}

                    {book.transactionMode === "borrow" && (
                      <span className="absolute top-2 left-2 rounded bg-black/50 px-1.5 py-0.5 text-[9px] font-semibold uppercase tracking-wider text-white backdrop-blur-xs">
                        {returnStatusDisplay === "badge" &&
                        book.returnedQuantity === book.quantity
                          ? "Returned"
                          : "Borrow"}
                      </span>
                    )}
                  </div>

                  <div className="flex flex-1 flex-col justify-between p-2.5">
                    <p
                      className="line-clamp-2 font-sans text-xs font-bold text-openbook-900 transition-colors group-hover:text-openbook-600 line-clamp-2"
                      title={book.bookTitle}
                    >
                      {book.bookTitle}
                    </p>
                  </div>

                  {renderBookAction && (
                    <div
                      className="border-t border-openbook-line/60 bg-openbook-50/50 p-2"
                      onClick={(e) => e.stopPropagation()}
                    >
                      {renderBookAction(book)}
                    </div>
                  )}
                </div>
              );

              return bookTargetUrl ? (
                <Link
                  key={book.key}
                  to={bookTargetUrl}
                  className="block cursor-pointer focus:outline-hidden"
                >
                  {cardContent}
                </Link>
              ) : (
                <div key={book.key}>{cardContent}</div>
              );
            })}

            {hasMore && (
              <Link
                to={detailsUrl}
                className="group flex min-h-[170px] flex-col items-center justify-center rounded-xl border-2 border-dashed border-openbook-300 bg-openbook-100/40 p-4 text-center transition hover:-translate-y-0.5 hover:border-openbook-600 hover:bg-openbook-100/70 hover:shadow-sm"
              >
                <div className="flex h-10 w-10 items-center justify-center rounded-full bg-white shadow-2xs transition group-hover:bg-openbook-600 group-hover:text-white">
                  <ArrowRight className="h-5 w-5 text-openbook-600 group-hover:text-white" />
                </div>
                <span className="mt-2.5 font-serif text-base font-bold text-openbook-900">
                  +{remainingCount}
                </span>
                <span className="text-xs font-semibold text-openbook-600 group-hover:underline">
                  More
                </span>
                <span className="mt-1 text-sm text-openbook-500">
                  View order details
                  <ArrowRight />
                </span>
              </Link>
            )}
          </div>
        )}
      </div>
    </article>
  );
}
