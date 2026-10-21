import { useEffect, useState } from "react";
import type { PurchaseOrder } from "../../api/purchaseHistory";
import {
  confirmBookReturn,
  getBookReturns,
  previewBookReturn,
  type BookReturnItem,
  type BookReturnResult,
} from "../../api/adminOrders";
import { OrderLookup } from "../../components/admin/OrderLookup";
import { OrderCard } from "../../components/orders/OrderCard";
import { ConfirmModal } from "../../components/ConfirmModal";

const currency = new Intl.NumberFormat("en-AU", {
  style: "currency",
  currency: "AUD",
});
const pendingStatuses = ["REQUESTED", "PROCESSING", "PENDING"];
const refundLabels: Record<string, string> = {
  REQUESTED: "Refund queued",
  PROCESSING: "Refund processing",
  PENDING: "Refund pending with Stripe",
  SUCCEEDED: "Refund completed",
  NO_REFUND: "No refund due",
  FAILED: "Refund failed — review required",
  REVIEW: "Refund requires review",
};

export function BookReturnPanel() {
  return (
    <section className="mt-6">
      <h2 className="font-serif text-2xl font-bold text-openbook-900">
        Book Return
      </h2>
      <p className="mt-1 text-sm text-openbook-600">
        Find an order to review its books and process borrowed-book returns.
      </p>
      <OrderLookup>
        {(order) => <BookReturnOrder key={order.orderId} order={order} />}
      </OrderLookup>
    </section>
  );
}

function BookReturnOrder({ order }: { order: PurchaseOrder }) {
  const [currentOrder, setCurrentOrder] = useState(order);
  const [records, setRecords] = useState<BookReturnItem[]>([]);
  const [preview, setPreview] = useState<BookReturnResult | null>(null);
  const [busy, setBusy] = useState(false);
  const [notice, setNotice] = useState("");
  const [error, setError] = useState("");
  const [refreshKey, setRefreshKey] = useState(0);
  const hasBorrowedBooks = currentOrder.books.some(
    (book) => book.transactionMode === "borrow",
  );

  useEffect(() => {
    let active = true;
    let timeout: ReturnType<typeof setTimeout> | undefined;
    async function refresh() {
      try {
        const result = await getBookReturns(order.orderId);
        if (!active) return;
        setRecords(result.books);
        setCurrentOrder((current) => ({
          ...current,
          books: current.books.map((book) => {
            const returned = result.books.find(
              (item) => item.bookCopyId === book.bookCopyId,
            );
            return returned
              ? { ...book, returnTime: returned.returnedAt }
              : book;
          }),
        }));
        if (
          result.books.some((book) =>
            pendingStatuses.includes(book.refundStatus),
          )
        ) {
          timeout = setTimeout(refresh, 5000);
        }
      } catch (failure) {
        if (!active) return;
        setError(
          failure instanceof Error
            ? failure.message
            : "Couldn't load return status.",
        );
      }
    }
    void refresh();
    return () => {
      active = false;
      clearTimeout(timeout);
    };
  }, [order.orderId, refreshKey]);

  async function prepareReturn(bookCopyIds: number[]) {
    setBusy(true);
    setError("");
    setNotice("");
    try {
      setPreview(await previewBookReturn(order.orderId, bookCopyIds));
    } catch (failure) {
      setError(
        failure instanceof Error
          ? failure.message
          : "Couldn't calculate the refund.",
      );
    } finally {
      setBusy(false);
    }
  }

  async function returnBooks() {
    if (!preview || busy) return;
    setBusy(true);
    setError("");
    try {
      const result = await confirmBookReturn(
        order.orderId,
        preview.books.map((book) => book.bookCopyId),
        preview.totalRefundAmount,
      );
      setCurrentOrder((current) => ({
        ...current,
        books: current.books.map((book) => {
          const returned = result.books.find(
            (item) => item.bookCopyId === book.bookCopyId,
          );
          return returned ? { ...book, returnTime: returned.returnedAt } : book;
        }),
      }));
      setNotice(
        result.totalRefundAmount > 0
          ? `Book return recorded. ${currency.format(result.totalRefundAmount)} in refunds has been recorded for processing. Track each refund below.`
          : "Book return recorded. No refund is due because the borrowing cost has reached the book price.",
      );
      setPreview(null);
      setRefreshKey((value) => value + 1);
    } catch (failure) {
      setError(
        failure instanceof Error
          ? failure.message
          : "Couldn't record the return. Please try again.",
      );
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="space-y-4">
      <OrderCard
        order={currentOrder}
        renderBookAction={(book) =>
          book.transactionMode === "borrow" &&
          book.unreturnedCopyIds.length > 0 && (
            <button
              type="button"
              disabled={busy}
              onClick={() => void prepareReturn(book.unreturnedCopyIds)}
              aria-label={`Return Book: ${book.bookTitle}, ISBN-13 ${book.isbn13}`}
              className="btn btn-primary mt-3 px-3.5 py-1.5 text-xs font-semibold"
            >
              Return Book
            </button>
          )
        }
      />
      {!hasBorrowedBooks && (
        <p className="text-sm text-openbook-600">
          This order contains no borrowed books.
        </p>
      )}
      {busy && !preview && (
        <p role="status" className="text-sm text-openbook-600">
          Calculating return refund…
        </p>
      )}
      {notice && (
        <p
          role="status"
          className="surface-card border-openbook-300 bg-openbook-50 p-4 text-sm text-openbook-800"
        >
          {notice}
        </p>
      )}
      {error && !preview && (
        <p
          role="alert"
          className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700"
        >
          {error}
        </p>
      )}
      {records.length > 0 && (
        <section
          aria-label="Return refunds"
          className="surface-card p-5 sm:p-6 shadow-card"
        >
          <h3 className="font-serif text-xl font-bold text-openbook-900">
            Return refunds
          </h3>
          <div className="mt-3 divide-y divide-openbook-line">
            {records.map((record) => (
              <div
                key={record.bookCopyId}
                className="flex flex-wrap justify-between gap-3 py-3 text-sm text-openbook-700"
              >
                <div>
                  <p className="font-semibold text-openbook-900">
                    {record.bookTitle} · Copy #{record.bookCopyId}
                  </p>
                  <p className="mt-1 text-xs text-openbook-600">
                    {record.borrowedWeeks}{" "}
                    {record.borrowedWeeks === 1 ? "week" : "weeks"} at{" "}
                    {currency.format(record.rentPrice)} / week
                  </p>
                </div>
                <div className="text-right">
                  <p className="font-semibold text-openbook-900 tabular-nums">
                    {currency.format(record.refundAmount)}
                  </p>
                  <p className="mt-1 text-xs text-openbook-600" role="status">
                    {refundLabels[record.refundStatus] ?? record.refundStatus}
                  </p>
                </div>
              </div>
            ))}
          </div>
        </section>
      )}
      <ConfirmModal
        isOpen={preview !== null}
        title="Confirm Book Return"
        isDestructive={false}
        isLoading={busy}
        loadingText="Recording return…"
        confirmText="Confirm Return"
        onConfirm={() => void returnBooks()}
        onClose={() => {
          if (!busy) {
            setPreview(null);
            setError("");
          }
        }}
        message={
          preview && (
            <div className="space-y-3">
              <p>
                Confirm receipt of these copies. They will become available in
                stock again.
              </p>
              <div className="max-h-64 space-y-3 overflow-y-auto">
                {preview.books.map((book) => (
                  <div
                    key={book.bookCopyId}
                    className="rounded-xl border border-openbook-line bg-paper-50 p-3"
                  >
                    <p className="font-semibold text-openbook-900">
                      {book.bookTitle} · Copy #{book.bookCopyId}
                    </p>
                    <p className="mt-1 text-xs text-openbook-700">
                      Book price paid: {currency.format(book.bookPrice)}
                    </p>
                    <p className="text-xs text-openbook-700">
                      Borrowing: {currency.format(book.rentPrice)} ×{" "}
                      {book.borrowedWeeks}{" "}
                      {book.borrowedWeeks === 1 ? "week" : "weeks"} (rounded up)
                    </p>
                    <p className="mt-1 text-xs font-semibold text-openbook-900">
                      Refund: {currency.format(book.refundAmount)}
                    </p>
                  </div>
                ))}
              </div>
              <p className="font-semibold text-openbook-900">
                Total refund: {currency.format(preview.totalRefundAmount)}
              </p>
              <p className="text-xs text-openbook-500">
                Refunds go to the original payment method. Shipping and tax are
                excluded from this calculation.
              </p>
              {error && (
                <p role="alert" className="text-xs text-red-700">
                  {error}
                </p>
              )}
            </div>
          )
        }
      />
    </div>
  );
}
