import type { ReactNode } from "react";
import { Link } from "react-router-dom";
import { ArrowRight, ChevronRight } from "lucide-react";
import type { PurchaseOrder } from "../../api/purchaseHistory";
import {
  groupPurchasedBooks,
  type PurchaseHistoryGroup,
} from "../../utils/purchaseHistory";
import { BookCard, ConsumeDigitalBookBtn } from "../BookCard.tsx";
import { BookFormats } from "../../models/BookFormat";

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
      return "border-openbook-line bg-paper-100 text-openbook-900";
  }
}

interface OrderCardProps {
  order: PurchaseOrder;
  renderBookAction?: (book: PurchaseHistoryGroup) => ReactNode;
  returnStatusDisplay?: "badge" | "quantity";
  individualItems?: boolean;
}

/** Concise order card displaying books as gallery-style cards. */
export function OrderCard({
  order,
  renderBookAction,
  returnStatusDisplay = "badge",
  individualItems = false,
}: OrderCardProps) {
  const groupedBooks = individualItems
    ? order.books.map((book, index) => ({
        ...groupPurchasedBooks([book])[0],
        key:
          book.bookCopyId != null
            ? `copy-${book.bookCopyId}`
            : `digital-${index}`,
      }))
    : groupPurchasedBooks(order.books);
  const totalItems = order.books.length;
  const visibleBooks = individualItems
    ? groupedBooks
    : groupedBooks.slice(0, 10);
  const hasMore = !individualItems && groupedBooks.length > 10;
  const remainingCount = groupedBooks.length - 10;
  const detailsUrl = `/order-detail?order_id=${order.orderId}`;

  return (
    <article className="surface-card p-6 transition-colors hover:border-openbook-300">
      <Link
        to={detailsUrl}
        className="flex flex-col gap-4 border-b border-openbook-line pb-5 sm:flex-row sm:items-center sm:justify-between"
      >
        <div>
          <div className="flex flex-wrap items-center gap-3">
            <h2 className="font-serif text-2xl font-bold text-openbook-900 hover:text-openbook-700">
              Order #{order.orderId}
            </h2>
            <span
              className={`chip border ${getStatusBadgeClass(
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
            <p className="font-semibold text-openbook-900 tabular-nums">
              Total: {currency.format(order.totalAmount)}
            </p>
          </div>
        </div>

        <div className="shrink-0">
          <div className="inline-flex items-center gap-1.5 text-sm font-semibold text-openbook-600 transition hover:text-openbook-800 hover:underline">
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
              const isBorrow = book.transactionMode === "borrow";
              const isDigital =
                !book.bookCopyId || BookFormats.isDigital(book.bookType);
              const format = BookFormats.from(
                book.bookType || (!book.bookCopyId ? "EBOOK" : "PAPER"),
              );

              const badge = isBorrow ? (
                <span className="chip absolute top-2.5 left-2.5 bg-black/60 text-[9px] uppercase tracking-wider text-white backdrop-blur-xs">
                  {returnStatusDisplay === "badge" &&
                  book.returnedQuantity === book.quantity
                    ? "Returned"
                    : "Borrow"}
                </span>
              ) : isDigital ? (
                <span
                  className={`chip absolute top-2.5 left-2.5 text-[9px] uppercase tracking-wider text-white backdrop-blur-xs ${
                    format.key === "AUDIOBOOK"
                      ? "bg-purple-800/90"
                      : "bg-emerald-700/80"
                  }`}
                >
                  {format.label}
                </span>
              ) : null;

              const action =
                renderBookAction?.(book) ??
                (isDigital && book.editionId && book.orderStatus === "PAID" ? (
                  <ConsumeDigitalBookBtn
                    editionId={book.editionId}
                    bookType={
                      book.bookType || (!book.bookCopyId ? "EBOOK" : undefined)
                    }
                    title={book.bookTitle}
                  />
                ) : null);

              return (
                <BookCard
                  key={book.key}
                  book={{
                    id: book.editionId,
                    title: book.bookTitle,
                    coverImage: book.coverImage,
                  }}
                  minimal
                  badgeSlot={badge}
                  actionBtn={action}
                />
              );
            })}

            {hasMore && (
              <Link
                to={detailsUrl}
                className="group flex min-h-[170px] flex-col items-center justify-center rounded-xl border-2 border-dashed border-openbook-line bg-paper-100/60 p-4 text-center transition hover:border-openbook-600 hover:bg-paper-100"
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
                <span className="mt-1 text-xs text-openbook-500">
                  View order details
                </span>
              </Link>
            )}
          </div>
        )}
      </div>
    </article>
  );
}
