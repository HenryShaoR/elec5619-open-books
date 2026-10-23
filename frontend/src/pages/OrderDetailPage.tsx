import { useEffect, useRef, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import {
  cancelOrder,
  clearCheckoutDraft,
  getPayment,
  readCheckoutDraft,
  resumeCheckout,
  type CheckoutResponse,
} from "../api/checkout";
import { useCart } from "../hooks/useCart";
import { Loading } from "../components/Loading";
import { BackButton } from "../components/BackButton";
import { ConfirmModal } from "../components/ConfirmModal";
import { groupPurchasedBooks } from "../utils/purchaseHistory";
import { BookFormats } from "../models/BookFormat";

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

export default function OrderDetailPage() {
  const [params] = useSearchParams();
  const orderId = Number(params.get("order_id"));
  const { items, updateQuantity } = useCart();
  const [payment, setPayment] = useState<CheckoutResponse | null>(null);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const [paying, setPaying] = useState(false);
  const [cancelling, setCancelling] = useState(false);
  const [confirmCancelOpen, setConfirmCancelOpen] = useState(false);
  const cart = useRef(items);

  useEffect(() => {
    cart.current = items;
  }, [items]);

  useEffect(() => {
    let active = true;
    async function loadOrder() {
      setLoading(true);
      try {
        if (!Number.isSafeInteger(orderId) || orderId <= 0) {
          throw new Error("Invalid order link.");
        }
        const result = await getPayment(orderId);
        if (!active) return;
        setPayment(result);
        setError("");
        if (result.paymentStatus === "SUCCEEDED") {
          const draft = readCheckoutDraft();
          if (draft?.orderId === orderId) {
            clearCheckoutDraft();
            for (const purchased of draft.items) {
              const current = cart.current.find(
                (item) => item.id === purchased.id,
              );
              if (current) {
                updateQuantity(
                  current.id,
                  Math.max(0, current.quantity - purchased.quantity),
                );
              }
            }
          }
        } else if (
          ["EXPIRED", "REFUNDED", "REVIEW"].includes(result.paymentStatus) ||
          result.orderStatus === "CANCELLED"
        ) {
          if (readCheckoutDraft()?.orderId === orderId) {
            clearCheckoutDraft();
          }
        }
      } catch (cause) {
        if (active) {
          setError(
            cause instanceof Error ? cause.message : "Unable to load order.",
          );
        }
      } finally {
        if (active) {
          setLoading(false);
        }
      }
    }
    void loadOrder();
    return () => {
      active = false;
    };
  }, [orderId, updateQuantity]);

  async function handlePayOrder() {
    if (!payment || paying || cancelling) return;
    setPaying(true);
    setError("");
    try {
      const response = payment.checkoutUrl
        ? payment
        : await resumeCheckout(payment.orderId);
      setPayment(response);
      if (response.checkoutUrl) {
        window.location.assign(response.checkoutUrl);
      } else {
        setError("Checkout session is no longer available for this order.");
      }
    } catch (cause) {
      setError(
        cause instanceof Error
          ? cause.message
          : "Unable to resume payment. Please try again.",
      );
    } finally {
      setPaying(false);
    }
  }

  async function handleCancelOrder() {
    if (!payment || cancelling || paying) return;
    setCancelling(true);
    setError("");
    try {
      const updated = await cancelOrder(payment.orderId);
      setPayment(updated);
      if (readCheckoutDraft()?.orderId === payment.orderId) {
        clearCheckoutDraft();
      }
      setConfirmCancelOpen(false);
    } catch (cause) {
      setError(
        cause instanceof Error
          ? cause.message
          : "Unable to cancel order. Please try again.",
      );
    } finally {
      setCancelling(false);
    }
  }

  const paid =
    payment?.paymentStatus === "SUCCEEDED" ||
    payment?.orderStatus === "PAID" ||
    payment?.orderStatus === "COMPLETED";
  const expired =
    payment?.paymentStatus === "EXPIRED" ||
    payment?.orderStatus === "CANCELLED";
  const reviewing = payment?.paymentStatus === "REVIEW";
  const refunding =
    payment?.paymentStatus === "REFUND_PENDING" ||
    payment?.paymentStatus === "REFUNDED";
  const pending = payment?.orderStatus === "PENDING";

  const currencyCode = payment?.currency?.toUpperCase() || "AUD";
  const currencyFormatter = new Intl.NumberFormat("en-AU", {
    style: "currency",
    currency: currencyCode,
  });
  const money = (cents: number) => currencyFormatter.format(cents / 100);
  const groupedBooks = payment ? groupPurchasedBooks(payment.books ?? []) : [];

  return (
    <main className="mx-auto max-w-4xl px-6 py-10 sm:px-10">
      <div className="mb-6">
        <BackButton label="Orders" to="/purchase-history" />
      </div>

      <p className="eyebrow">Order Detail</p>
      <div className="flex flex-wrap items-center justify-between gap-3 mt-1">
        <h1 className="font-serif text-3xl sm:text-4xl font-bold text-openbook-900">
          {payment
            ? `Order #${payment.orderId}`
            : loading
              ? "Loading order"
              : "Order detail"}
        </h1>
        {payment && (
          <span
            className={`chip border ${getStatusBadgeClass(
              payment.orderStatus,
            )}`}
          >
            {payment.orderStatus}
          </span>
        )}
      </div>

      {payment && (
        <p className="mt-3 text-sm text-openbook-600" role="status">
          {paid
            ? "Thank you. Your order has been paid."
            : expired
              ? "This order has been cancelled and reserved copies have been released."
              : reviewing
                ? "Your payment is being investigated. Please contact the store with your order number before trying again."
                : refunding
                  ? payment.paymentStatus === "REFUNDED"
                    ? "Your refund has been confirmed by Stripe."
                    : "A refund is being processed for this payment."
                  : params.has("cancelled")
                    ? "You returned from Stripe without completing checkout. You can pay or cancel this pending order below."
                    : "This order is awaiting payment."}
        </p>
      )}

      {loading ? (
        <div className="surface-card mt-8 flex min-h-[50vh] items-center justify-center p-6">
          <Loading fullPage message="Loading your order…" />
        </div>
      ) : (
        payment && (
          <>
            <div className="surface-card mt-8 overflow-hidden shadow-card">
              <table className="w-full table-fixed border-collapse text-left text-sm">
                <thead>
                  <tr className="border-b border-openbook-line bg-paper-100/80 text-[11px] font-bold uppercase tracking-wider text-openbook-600">
                    <th className="w-1/2 py-3.5 pl-6 pr-4">Book</th>
                    <th className="w-1/6 px-4 py-3.5 text-right">Quantity</th>
                    <th className="w-1/6 px-4 py-3.5 text-right">Unit Price</th>
                    <th className="w-1/6 py-3.5 pr-6 pl-4 text-right">
                      Subtotal
                    </th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-openbook-line/60">
                  {groupedBooks.map((book) => (
                    <tr
                      key={book.key}
                      className="text-openbook-900 hover:bg-paper-50 transition-colors"
                    >
                      <td className="py-4 pl-6 pr-4">
                        <div className="flex flex-wrap items-center gap-2">
                          {book.editionId ? (
                            <Link
                              to={`/gallery/view/${book.editionId}`}
                              className="font-serif text-sm font-bold text-openbook-900 hover:underline truncate"
                            >
                              {book.bookTitle}
                            </Link>
                          ) : (
                            <span className="font-serif text-sm font-bold text-openbook-900 truncate">
                              {book.bookTitle}
                            </span>
                          )}
                          {book.transactionMode === "borrow" && (
                            <span className="chip bg-paper-100 text-openbook-800 border border-openbook-line text-[10px]">
                              Borrow
                            </span>
                          )}
                          {(!book.bookCopyId ||
                            BookFormats.isDigital(book.bookType)) &&
                            (() => {
                              const format = BookFormats.from(
                                book.bookType ||
                                  (!book.bookCopyId ? "EBOOK" : "PAPER"),
                              );
                              return (
                                <>
                                  <span
                                    className={`chip text-[10px] font-semibold border ${
                                      format.key === "AUDIOBOOK"
                                        ? "bg-purple-50 text-purple-800 border-purple-200"
                                        : "bg-emerald-50 text-emerald-800 border-emerald-200"
                                    }`}
                                  >
                                    {format.label}
                                  </span>
                                  {book.editionId && (
                                    <Link
                                      to={format.getConsumptionRoute(
                                        book.editionId,
                                      )}
                                      className={`btn ml-1 px-2 py-0.5 text-[11px] font-semibold ${
                                        format.key === "AUDIOBOOK"
                                          ? "bg-purple-100 hover:bg-purple-200 text-purple-900 border border-purple-300"
                                          : "btn-secondary text-openbook-700"
                                      }`}
                                    >
                                      {format.key === "AUDIOBOOK"
                                        ? "Listen"
                                        : "Read eBook"}
                                    </Link>
                                  )}
                                </>
                              );
                            })()}
                        </div>
                      </td>
                      <td className="px-4 py-4 text-right tabular-nums text-xs font-semibold text-openbook-800">
                        {book.quantity}
                      </td>
                      <td className="px-4 py-4 text-right tabular-nums text-xs text-openbook-700">
                        {currencyFormatter.format(book.paymentAmount)}
                      </td>
                      <td className="py-4 pr-6 pl-4 text-right font-semibold tabular-nums text-sm text-openbook-900">
                        {currencyFormatter.format(
                          book.paymentAmount * book.quantity,
                        )}
                      </td>
                    </tr>
                  ))}
                  {groupedBooks.length === 0 && (
                    <tr>
                      <td
                        colSpan={4}
                        className="py-6 text-center text-openbook-600 text-sm"
                      >
                        No books are recorded for this order.
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>

              <div className="space-y-2 border-t border-openbook-line bg-paper-50/70 p-6 text-sm text-openbook-700">
                <div className="flex justify-between">
                  <span>Subtotal</span>
                  <span className="tabular-nums font-medium text-openbook-900">
                    {money(payment.subtotalCents)}
                  </span>
                </div>
                <div className="flex justify-between">
                  <span>Shipping</span>
                  <span className="tabular-nums font-medium text-openbook-900">
                    {money(payment.shippingCents)}
                  </span>
                </div>
                <div className="flex justify-between">
                  <span>Tax</span>
                  <span className="tabular-nums font-medium text-openbook-900">
                    {money(payment.taxCents)}
                  </span>
                </div>
                <div className="flex justify-between border-t border-openbook-line pt-3 font-serif text-lg font-bold text-openbook-900">
                  <span>Total</span>
                  <span className="tabular-nums">
                    {money(payment.totalCents)}
                  </span>
                </div>
              </div>
            </div>

            {pending && (
              <div className="mt-6 flex flex-wrap items-center justify-between gap-4">
                <button
                  type="button"
                  onClick={() => setConfirmCancelOpen(true)}
                  disabled={paying || cancelling}
                  className="btn btn-danger px-6 py-2.5 text-xs font-semibold"
                >
                  Cancel order
                </button>
                <button
                  type="button"
                  onClick={() => void handlePayOrder()}
                  disabled={paying || cancelling}
                  className="btn btn-primary px-6 py-2.5 text-xs font-semibold"
                >
                  {paying ? "Redirecting..." : "Pay with Stripe"}
                </button>
              </div>
            )}
          </>
        )
      )}

      {error && (
        <p
          role="alert"
          className="mt-5 rounded-lg bg-red-50 p-3 text-sm text-red-600"
        >
          {error}
        </p>
      )}
      {error && !payment && (
        <Link to="/signin" className="btn btn-primary mt-6 inline-flex">
          Sign in
        </Link>
      )}

      <ConfirmModal
        isOpen={confirmCancelOpen}
        title="Cancel Order"
        isDestructive={true}
        isLoading={cancelling}
        loadingText="Cancelling order…"
        confirmText="Cancel Order"
        onConfirm={() => void handleCancelOrder()}
        onClose={() => {
          if (!cancelling) {
            setConfirmCancelOpen(false);
          }
        }}
        message="Are you sure you want to cancel this pending order? Reserved copies will be released back to stock."
      />
    </main>
  );
}
