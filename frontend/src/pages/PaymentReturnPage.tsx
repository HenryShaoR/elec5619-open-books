import { useEffect, useRef, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import {
  clearCheckoutDraft,
  getPayment,
  readCheckoutDraft,
  type CheckoutResponse,
} from "../api/checkout";
import { useCart } from "../hooks/useCart";

export default function PaymentReturnPage() {
  const [params] = useSearchParams();
  const orderId = Number(params.get("order_id"));
  const { items, updateQuantity } = useCart();
  const [payment, setPayment] = useState<CheckoutResponse | null>(null);
  const [error, setError] = useState("");
  const [waiting, setWaiting] = useState(true);
  const cart = useRef(items);
  useEffect(() => {
    cart.current = items;
  }, [items]);

  useEffect(() => {
    let active = true;
    let timer: ReturnType<typeof setTimeout>;
    let tries = 0;
    async function poll() {
      try {
        if (!Number.isSafeInteger(orderId) || orderId <= 0)
          throw new Error("Invalid order link.");
        const result = await getPayment(orderId);
        if (!active) return;
        setPayment(result);
        setError("");
        if (result.paymentStatus === "SUCCEEDED") {
          const draft = readCheckoutDraft();
          if (draft?.orderId === orderId) {
            // Remove only the quantities that this checkout purchased.
            clearCheckoutDraft();
            for (const purchased of draft.items) {
              const current = cart.current.find(
                (item) => item.id === purchased.id,
              );
              if (current)
                updateQuantity(
                  current.id,
                  Math.max(0, current.quantity - purchased.quantity),
                );
            }
          }
          setWaiting(false);
          return;
        }
        if (["EXPIRED", "REFUNDED", "REVIEW"].includes(result.paymentStatus)) {
          if (readCheckoutDraft()?.orderId === orderId) clearCheckoutDraft();
          setWaiting(false);
          return;
        }
        if (++tries < 60) timer = setTimeout(poll, 2000);
        else setWaiting(false);
      } catch (cause) {
        if (active) {
          setError(
            cause instanceof Error ? cause.message : "Unable to check payment.",
          );
          setWaiting(false);
        }
      }
    }
    void poll();
    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [orderId, updateQuantity]);

  const paid = payment?.paymentStatus === "SUCCEEDED";
  const expired = payment?.paymentStatus === "EXPIRED";
  const reviewing = payment?.paymentStatus === "REVIEW";
  const refunding =
    payment?.paymentStatus === "REFUND_PENDING" ||
    payment?.paymentStatus === "REFUNDED";
  const money = (cents: number) =>
    new Intl.NumberFormat("en-AU", {
      style: "currency",
      currency: payment?.currency || "AUD",
    }).format(cents / 100);
  return (
    <main className="mx-auto max-w-xl px-6 py-20">
      <h1 className="font-serif text-3xl font-bold text-openbook-900">
        {paid
          ? "Payment confirmed"
          : expired
            ? "Checkout cancelled or expired"
            : reviewing
              ? "Payment needs review"
              : refunding
                ? "Payment refund"
                : "Confirming payment"}
      </h1>
      <p className="mt-4 text-openbook-600" role="status">
        {paid
          ? "Thank you. Your order has been paid."
          : expired
            ? "Your reserved copies have been released. Your cart is ready to review."
            : reviewing
              ? "Your payment is being investigated. Please contact the store with your order number before trying again."
              : refunding
                ? payment?.paymentStatus === "REFUNDED"
                  ? "Your refund has been confirmed by Stripe."
                  : "A refund is being processed for this payment."
                : params.has("cancelled")
                  ? "You returned from Stripe without completing checkout. Your cart is unchanged, and reserved copies are released when checkout expires."
                  : "We are waiting for verified payment confirmation. You can return here from purchase history."}
      </p>
      {payment && (
        <div className="mt-8 space-y-3 rounded-lg border border-openbook-line bg-openbook-50 p-6">
          <p className="font-semibold">Order #{payment.orderId}</p>
          <p>Payment: {payment.paymentStatus}</p>
          <p>Subtotal: {money(payment.subtotalCents)}</p>
          <p>Shipping: {money(payment.shippingCents)}</p>
          <p>Tax: {money(payment.taxCents)}</p>
          <p className="font-semibold">Total: {money(payment.totalCents)}</p>
        </div>
      )}
      {error && (
        <p role="alert" className="mt-5 text-red-600">
          {error}
        </p>
      )}
      <div className="mt-6 flex flex-wrap gap-4">
        <Link
          to="/gallery"
          className="rounded-lg bg-openbook-600 px-5 py-3 font-semibold text-white hover:bg-openbook-700"
        >
          Back to Gallery
        </Link>
        <Link
          to="/purchase-history"
          className="rounded-lg border border-openbook-line px-5 py-3 font-semibold text-openbook-900 hover:bg-openbook-50"
        >
          Purchase History
        </Link>
      </div>
      {!waiting && !paid && !expired && (
        <button
          onClick={() => window.location.reload()}
          className="mt-5 block underline"
        >
          Check payment again
        </button>
      )}
      {error && (
        <Link
          to="/signin"
          className="mt-6 inline-block text-openbook-600 underline"
        >
          Sign in
        </Link>
      )}
    </main>
  );
}
