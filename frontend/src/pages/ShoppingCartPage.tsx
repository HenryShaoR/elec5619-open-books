import { useEffect, useMemo, useState } from "react";
import { Link, Navigate, useNavigate } from "react-router-dom";
import { Loading } from "../components/Loading";
import { fetchBooksByIds, type BookResponse } from "../api/books";
import {
  submitCheckout,
  readCheckoutDraft,
  saveCheckoutDraft,
} from "../api/checkout";
import { useAuth } from "../hooks/useAuth";
import { useCart } from "../hooks/useCart";
import { getBookPriceInfo } from "../utils/pricing";
import { getCartItemPrice } from "../utils/cart";
import { ShoppingBag } from "lucide-react";
import { QuantitySelector } from "../components/QuantitySelector";
import { BackButton } from "../components/BackButton";
import { BookFormats } from "../models/BookFormat";

const currency = new Intl.NumberFormat("en-AU", {
  style: "currency",
  currency: "AUD",
});

export default function ShoppingCartPage() {
  const { user } = useAuth();
  const { items, count, updateQuantity, remove, clear } = useCart();
  const navigate = useNavigate();
  const [loadedBooks, setLoadedBooks] = useState<BookResponse[]>([]);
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
      setLoadedBooks([]);
    }
  }

  useEffect(() => {
    if (!bookIdsKey || user?.role === "ADMIN") return;

    let active = true;
    const ids = bookIdsKey.split(",");

    fetchBooksByIds(ids)
      .then((data) => {
        if (active) {
          setLoadedBooks(data);
        }
      })
      .catch(() => {})
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, [bookIdsKey, user?.role]);

  const cartBooks = items
    .map((item) => {
      const book = loadedBooks.find(
        (candidate) => String(candidate.id) === item.bookId,
      );
      return book ? { ...item, book } : null;
    })
    .filter(
      (item): item is (typeof items)[number] & { book: BookResponse } =>
        item !== null,
    );

  const subtotal = cartBooks.reduce(
    (total, item) => total + getCartItemPrice(item, item.book) * item.quantity,
    0,
  );
  const hasPhysicalBooks = cartBooks.some(
    (item) => !BookFormats.isDigital(item.book.bookType),
  );
  const tax = Math.round(subtotal * 0.08 * 100) / 100;
  const total = subtotal + tax;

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
      saveCheckoutDraft(draft);
      const response = await submitCheckout(request, draft.key);
      saveCheckoutDraft({ ...draft, orderId: response.orderId });
      if (response.checkoutUrl) {
        clear();
        window.location.assign(response.checkoutUrl);
      } else {
        navigate(`/order-detail?order_id=${response.orderId}`);
      }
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

  if (user?.role === "ADMIN") {
    return <Navigate to="/admin" replace />;
  }

  return (
    <main className="mx-auto max-w-[1400px] px-6 py-10 sm:px-10 lg:px-16">
      <BackButton />
      <div className="mt-4 flex flex-col gap-3 border-b border-openbook-line pb-8 md:flex-row md:items-end md:justify-between">
        <div>
          <p className="eyebrow">Shopping Cart</p>
          <h1 className="mt-1 font-serif text-3xl sm:text-4xl font-bold text-openbook-900">
            Your Book Bag
          </h1>
        </div>
        <Link to="/gallery" className="btn btn-secondary px-4 py-2 text-xs">
          Continue shopping
        </Link>
      </div>

      {loading ? (
        <Loading fullPage message="Loading your cart…" />
      ) : cartBooks.length === 0 ? (
        <section className="surface-card my-16 mx-auto flex max-w-xl flex-col items-center p-12 text-center">
          <div className="flex h-16 w-16 items-center justify-center rounded-2xl bg-paper-100 text-openbook-600">
            <ShoppingBag className="h-8 w-8" />
          </div>
          <h2 className="mt-5 font-serif text-2xl sm:text-3xl font-bold text-openbook-900">
            Your cart is empty
          </h2>
          <p className="mt-2 text-sm text-openbook-600">
            Add a few books to your cart and they will appear here.
          </p>
          <Link to="/gallery" className="btn btn-primary mt-6 px-6 py-2.5">
            Browse books
          </Link>
        </section>
      ) : (
        <div className="grid gap-10 py-10 lg:grid-cols-[minmax(0,1fr)_380px]">
          <section aria-label="Cart items">
            <div className="surface-card divide-y divide-openbook-line p-6">
              {cartBooks.map((item) => {
                const { id, book, quantity, selection } = item;
                const authorsText = book.authors?.length
                  ? book.authors.join(", ")
                  : "Unknown Author";
                const priceInfo = getBookPriceInfo(book);
                const itemPrice = getCartItemPrice(item, book);
                const isBorrow = selection?.mode === "borrow";
                const format = BookFormats.from(book.bookType);
                const isDigital = format.isDigital;

                return (
                  <article
                    key={id}
                    className={`grid gap-4 py-6 first:pt-0 last:pb-0 ${
                      isBorrow
                        ? "sm:grid-cols-[96px_minmax(0,1fr)]"
                        : "sm:grid-cols-[96px_minmax(0,1fr)_auto]"
                    }`}
                  >
                    {/* Book Cover Thumbnail */}
                    <div className="h-36 w-24 overflow-hidden rounded-xl border border-openbook-line bg-paper-100 flex items-center justify-center shadow-2xs shrink-0">
                      {book.coverImage ? (
                        <img
                          src={book.coverImage}
                          alt={book.title}
                          className="h-full w-full object-cover"
                          onError={(e) => {
                            (e.currentTarget as HTMLElement).style.display =
                              "none";
                          }}
                        />
                      ) : (
                        <div className="flex h-full w-full flex-col justify-end bg-gradient-to-br from-openbook-800 to-openbook-950 p-2.5 text-white">
                          <p className="font-serif text-[11px] font-bold leading-tight line-clamp-2">
                            {book.title}
                          </p>
                        </div>
                      )}
                    </div>

                    <div className="min-w-0">
                      {book.bookType && (
                        <p className="eyebrow text-[10px]">{book.bookType}</p>
                      )}
                      <h2 className="mt-1 font-serif text-lg font-bold text-openbook-900 line-clamp-2">
                        <Link
                          to={`/gallery/view/${book.id}`}
                          className="hover:text-openbook-700"
                        >
                          {book.title}
                        </Link>
                      </h2>
                      <p className="mt-1 text-xs text-openbook-600">
                        {authorsText}
                      </p>
                      {selection && (
                        <p className="mt-2 text-xs font-semibold text-openbook-700">
                          {isDigital
                            ? `Digital ${format.label} · Buy`
                            : `${isBorrow ? "Borrow" : "Buy"} · ${
                                selection.isNew ? "Brand New" : "Pre-Owned"
                              }`}
                        </p>
                      )}
                      <div className="mt-3 flex items-center gap-2">
                        <p className="font-serif text-lg font-bold text-openbook-900 tabular-nums">
                          {currency.format(itemPrice)}
                        </p>
                        {!isDigital &&
                          (selection ? !selection.isNew : priceInfo.isUsed) && (
                            <span className="chip bg-gold-100 text-gold-600 uppercase text-[10px]">
                              Pre-Owned
                            </span>
                          )}
                      </div>
                      {isBorrow && (
                        <p className="mt-2 text-xs text-openbook-600">
                          Pay the full book price of{" "}
                          <span className="font-semibold tabular-nums">
                            {currency.format(itemPrice)}
                          </span>{" "}
                          upfront.
                          {selection?.rentPrice != null && (
                            <>
                              {" "}
                              Borrowing costs{" "}
                              <span className="font-semibold tabular-nums">
                                {currency.format(selection.rentPrice)}
                              </span>{" "}
                              per week.
                            </>
                          )}
                        </p>
                      )}
                      {isBorrow && (
                        <button
                          type="button"
                          onClick={() => remove(id)}
                          className="mt-3 cursor-pointer text-xs font-medium text-openbook-500 transition-colors hover:text-red-600"
                        >
                          Remove
                        </button>
                      )}
                    </div>

                    {!isBorrow && (
                      <div className="flex items-center justify-between gap-5 sm:flex-col sm:items-end sm:justify-start">
                        <QuantitySelector
                          quantity={quantity}
                          setQuantity={(q) => {
                            if (q <= 0) {
                              return remove(id);
                            }
                            updateQuantity(id, isDigital ? 1 : q);
                          }}
                          maxQuantity={
                            isDigital
                              ? 1
                              : book.availableCopies?.find(
                                  (c) =>
                                    c.isNew === selection?.isNew &&
                                    c.buyPrice === priceInfo.price,
                                )?.amount
                          }
                        />

                        <div className="text-right">
                          <p className="font-serif text-base font-bold text-openbook-900 tabular-nums">
                            {currency.format(itemPrice * quantity)}
                          </p>
                          <button
                            type="button"
                            onClick={() => remove(id)}
                            className="mt-2 cursor-pointer text-xs font-medium text-openbook-500 transition-colors hover:text-red-600"
                          >
                            Remove
                          </button>
                        </div>
                      </div>
                    )}
                  </article>
                );
              })}
            </div>
          </section>

          <aside className="surface-card h-fit p-6 lg:sticky lg:top-24 shadow-card">
            <div className="flex items-center gap-3">
              <ShoppingBag className="h-6 w-6 text-openbook-600" />
              <h2 className="font-serif text-2xl font-bold text-openbook-900">
                Order summary
              </h2>
            </div>

            <dl className="mt-6 space-y-3.5 text-sm">
              <SummaryRow
                label={`Subtotal (${count} items)`}
                value={currency.format(subtotal)}
              />
              {hasPhysicalBooks && (
                <SummaryRow label="Click & Collect" value="Free" />
              )}
              <SummaryRow label="Estimated tax" value={currency.format(tax)} />
            </dl>

            {hasPhysicalBooks && (
              <p className="mt-4 rounded-lg border border-openbook-line bg-paper-100/60 p-2.5 text-xs text-openbook-600">
                Physical books are available for in-store Click & Collect only.
              </p>
            )}

            <div className="mt-5 flex items-center justify-between border-t border-openbook-line pt-4">
              <span className="font-serif text-base font-bold text-openbook-900">
                Total
              </span>
              <span className="font-serif text-2xl font-bold text-openbook-900 tabular-nums">
                {currency.format(total)}
              </span>
            </div>

            {error && (
              <p
                role="alert"
                className="mt-4 rounded-lg bg-red-50 p-2.5 text-xs font-medium text-red-600"
              >
                {error}
              </p>
            )}

            <button
              type="button"
              onClick={handleCheckout}
              disabled={
                submitting ||
                items.length === 0 ||
                cartBooks.length !== items.length ||
                cartBooks.some((item) => !item.selection)
              }
              className="btn btn-primary mt-6 w-full py-3 text-sm font-semibold"
            >
              {submitting ? "Redirecting..." : "Pay with Stripe"}
            </button>
            <button
              type="button"
              onClick={clear}
              className="btn btn-secondary mt-3 w-full py-2.5 text-xs font-semibold"
            >
              Clear cart
            </button>
          </aside>
        </div>
      )}
    </main>
  );
}

function SummaryRow({ label, value }: { label: string; value: string }) {
  return (
    <div className="flex items-center justify-between gap-4">
      <dt className="text-openbook-600">{label}</dt>
      <dd className="font-semibold text-openbook-900 tabular-nums">{value}</dd>
    </div>
  );
}
