import { useEffect, useMemo, useState } from "react";
import { Link, useNavigate } from "react-router-dom";

import { fetchBooksByIds, type BookResponse } from "../api/books";
import {
  submitCheckout,
  readCheckoutDraft,
  saveCheckoutDraft,
} from "../api/checkout";
import { Loading } from "../components/Loading";
import { useCart } from "../hooks/useCart";
import { getCartItemPrice } from "../utils/cart";

const currency = new Intl.NumberFormat("en-AU", {
  style: "currency",
  currency: "AUD",
});

export default function CheckoutPage() {
  const { items } = useCart();
  const navigate = useNavigate();

  const [catalogue, setCatalogue] = useState<BookResponse[]>([]);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState("");

  const bookIdsKey = useMemo(
    () =>
      Array.from(new Set(items.map((item) => item.bookId)))
        .sort()
        .join(","),
    [items],
  );
  const [prevBookIdsKey, setPrevBookIdsKey] = useState(bookIdsKey);
  const [loading, setLoading] = useState(Boolean(bookIdsKey));

  if (bookIdsKey !== prevBookIdsKey) {
    setPrevBookIdsKey(bookIdsKey);
    setLoading(Boolean(bookIdsKey));
    if (!bookIdsKey) {
      setCatalogue([]);
    }
  }

  useEffect(() => {
    if (!bookIdsKey) return;

    let active = true;
    const ids = bookIdsKey.split(",");

    fetchBooksByIds(ids)
      .then((data) => {
        if (active) setCatalogue(data);
      })
      .catch(() => {
        if (active) {
          setError("Failed to load book information.");
        }
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [bookIdsKey]);

  // Include both Buy and Borrow items.
  const cartBooks = items
    .map((item) => {
      const book = catalogue.find(
        (candidate) => String(candidate.id) === item.bookId,
      );

      return book ? { ...item, book } : null;
    })
    .filter(
      (
        item,
      ): item is (typeof items)[number] & {
        book: BookResponse;
      } => item !== null,
    );

  const subtotal = cartBooks.reduce(
    (total, item) => total + getCartItemPrice(item, item.book) * item.quantity,
    0,
  );

  const shipping = subtotal > 0 && subtotal < 50 ? 4.99 : 0;
  const tax = Math.round(subtotal * 0.08 * 100) / 100;
  const total = subtotal + shipping + tax;

  async function handleCheckout() {
    if (submitting || loading) return;

    if (
      items.length === 0 ||
      cartBooks.length !== items.length ||
      cartBooks.some((item) => !item.selection)
    ) {
      setError("Please review your shopping cart.");
      return;
    }

    setError("");
    setSubmitting(true);

    try {
      const request = {
        items: cartBooks.map((item) => ({
          editionId: Number(item.bookId),
          isNew: item.selection!.isNew,
          quantity: item.quantity,
          mode: item.selection!.mode,
          unitPrice: getCartItemPrice(item, item.book),
        })),
      };
      const previous = readCheckoutDraft();
      const draft =
        previous?.request === JSON.stringify(request)
          ? previous
          : {
              key: crypto.randomUUID(),
              request: JSON.stringify(request),
              items: items.map(({ id, quantity }) => ({ id, quantity })),
            };
      // Persist the retry key before sending a request, including when the response is lost.
      saveCheckoutDraft(draft);
      const response = await submitCheckout(request, draft.key);
      saveCheckoutDraft({ ...draft, orderId: response.orderId });
      if (response.checkoutUrl) window.location.assign(response.checkoutUrl);
      else navigate(`/checkout/return?order_id=${response.orderId}`);
    } catch (cause) {
      setError(
        cause instanceof Error
          ? cause.message
          : "Checkout failed. Please try again.",
      );
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="min-h-screen bg-white">
      <main className="mx-auto max-w-[1400px] px-6 py-10 sm:px-10 lg:px-16">
        <div className="border-b border-openbook-line pb-8">
          <p className="text-sm font-semibold uppercase tracking-[0.18em] text-openbook-500">
            Checkout
          </p>

          <h1 className="mt-2 font-serif text-4xl font-bold text-openbook-900">
            Complete your checkout
          </h1>
        </div>

        {loading ? (
          <Loading
            className="my-24 flex flex-col items-center justify-center gap-3 text-openbook-600"
            spinnerClassName="h-8 w-8 text-openbook-600"
            message="Loading checkout…"
          />
        ) : (
          <div className="grid gap-10 py-10 lg:grid-cols-[minmax(0,1fr)_360px]">
            <section className="space-y-5">
              <h2 className="font-serif text-2xl font-bold text-openbook-900">
                Books to checkout
              </h2>

              {cartBooks.length === 0 ? (
                <p className="text-openbook-600">
                  Your shopping cart is empty.
                </p>
              ) : (
                cartBooks.map((item) => (
                  <article
                    key={item.id}
                    className="flex items-start justify-between gap-4 border-b border-openbook-line pb-5"
                  >
                    <div>
                      <h3 className="font-semibold text-openbook-900">
                        {item.book.title}
                      </h3>

                      <p className="mt-2 text-sm text-openbook-600">
                        {item.selection?.mode === "borrow" ? "Borrow" : "Buy"}
                        {" · "}
                        {item.selection?.isNew ? "New" : "Used"}
                        {" · "}
                        Quantity: {item.quantity}
                      </p>
                      {item.selection?.mode === "borrow" && (
                        <p className="mt-2 text-sm text-openbook-600">
                          Pay the full book price of{" "}
                          {currency.format(getCartItemPrice(item, item.book))}{" "}
                          upfront.
                          {item.selection.rentPrice != null && (
                            <>
                              {" "}
                              Borrowing costs{" "}
                              {currency.format(item.selection.rentPrice)} per
                              week.
                            </>
                          )}
                        </p>
                      )}
                    </div>

                    <p className="font-semibold text-openbook-900">
                      {currency.format(
                        getCartItemPrice(item, item.book) * item.quantity,
                      )}
                    </p>
                  </article>
                ))
              )}

              <Link
                to="/shopping-cart"
                className="inline-block text-sm font-semibold text-openbook-600 underline underline-offset-4"
              >
                Back to shopping cart
              </Link>
            </section>

            <aside className="h-fit rounded-lg border border-openbook-line bg-openbook-50 p-6">
              <h2 className="font-serif text-2xl font-bold text-openbook-900">
                Order summary
              </h2>

              <div className="mt-6 space-y-4 text-openbook-900">
                <div className="flex justify-between">
                  <span>Subtotal</span>
                  <span>{currency.format(subtotal)}</span>
                </div>

                <div className="flex justify-between">
                  <span>Shipping</span>
                  <span>
                    {shipping === 0 ? "Free" : currency.format(shipping)}
                  </span>
                </div>

                <div className="flex justify-between">
                  <span>Estimated tax (8%)</span>
                  <span>{currency.format(tax)}</span>
                </div>

                <div className="flex justify-between border-t border-openbook-line pt-4 font-semibold">
                  <span>Estimated total (AUD)</span>
                  <span>{currency.format(total)}</span>
                </div>
              </div>

              {error && (
                <p
                  role="alert"
                  className="mt-5 text-sm font-medium text-red-600"
                >
                  {error}
                </p>
              )}

              <p className="mt-5 text-sm text-openbook-600">
                Stripe will show the final server-verified total. Your cart
                stays here until payment is confirmed.
              </p>
              <Link
                to="/purchase-history"
                className="mt-3 inline-block text-sm text-openbook-600 underline"
              >
                View your existing orders
              </Link>
              <button
                type="button"
                onClick={handleCheckout}
                disabled={
                  submitting ||
                  items.length === 0 ||
                  cartBooks.length !== items.length ||
                  cartBooks.some((item) => !item.selection)
                }
                className="mt-6 w-full rounded-lg bg-openbook-600 px-5 py-3 text-[15px] font-semibold text-white transition-colors hover:bg-openbook-700 disabled:cursor-not-allowed disabled:opacity-50"
              >
                {submitting ? "Opening Stripe…" : "Pay securely with Stripe"}
              </button>
            </aside>
          </div>
        )}
      </main>
    </div>
  );
}
