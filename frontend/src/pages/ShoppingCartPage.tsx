import { useEffect, useMemo, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { Loading } from "../components/Loading";
import { fetchBooksByIds, type BookResponse } from "../api/books";
import {
  submitCheckout,
  readCheckoutDraft,
  saveCheckoutDraft,
} from "../api/checkout";
import { useCart } from "../hooks/useCart";
import { getBookPriceInfo } from "../utils/pricing";
import { getCartItemPrice } from "../utils/cart";
import { ShoppingBag } from "lucide-react";
import { QuantitySelector } from "../components/QuantitySelector";
import {BackButton} from "../components/BackButton.tsx";

const currency = new Intl.NumberFormat("en-AU", {
  style: "currency",
  currency: "AUD",
});

export default function ShoppingCartPage() {
  const { items, count, updateQuantity, remove, clear } = useCart();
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
        if (active) {
          setCatalogue(data);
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
  }, [bookIdsKey]);

  const cartBooks = items
    .map((item) => {
      const book = catalogue.find(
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

  return (
    <div className="pt-20 bg-white">
      <main className="mx-auto max-w-[1400px] px-6 py-10 sm:px-10 lg:px-16">
        <BackButton />
        <div className="mt-4 flex flex-col gap-3 border-b border-openbook-line pb-8 md:flex-row md:items-end md:justify-between">
          <div>
            <p className="text-sm font-semibold tracking-[0.18em] text-openbook-500 uppercase">
              Shopping Cart
            </p>
            <h1 className="mt-2 font-serif text-4xl font-bold text-openbook-900">
              Your book bag
            </h1>
          </div>
          <Link
            to="/gallery"
            className="w-fit rounded-lg border border-openbook-600 px-5 py-2.5 text-[15px] font-semibold text-openbook-600 transition-colors hover:bg-openbook-100"
          >
            Continue shopping
          </Link>
        </div>

        {loading ? (
          <Loading
            className="my-24 flex flex-col items-center justify-center gap-3 text-openbook-600"
            spinnerClassName="h-8 w-8 text-openbook-600"
            message="Loading your cart…"
          />
        ) : cartBooks.length === 0 ? (
          <section className="mx-auto flex max-w-xl flex-col items-center py-24 text-center">
            <ShoppingBag className="h-16 w-16 text-openbook-500" />
            <h2 className="mt-5 font-serif text-3xl font-bold text-openbook-900">
              Your cart is empty
            </h2>
            <p className="mt-3 text-openbook-500">
              Add a few books from the gallery and they will appear here.
            </p>
            <Link
              to="/gallery"
              className="mt-8 rounded-lg bg-openbook-600 px-6 py-3 text-[15px] font-semibold text-white shadow-sm transition-colors hover:bg-openbook-700"
            >
              Browse books
            </Link>
          </section>
        ) : (
          <div className="grid gap-10 py-10 lg:grid-cols-[minmax(0,1fr)_360px]">
            <section aria-label="Cart items" className="space-y-5">
              {cartBooks.map((item) => {
                const { id, book, quantity, selection } = item;
                const authorsText = book.authors?.length
                  ? book.authors.join(", ")
                  : "Unknown Author";
                const priceInfo = getBookPriceInfo(book);
                const itemPrice = getCartItemPrice(item, book);
                const isBorrow = selection?.mode === "borrow";

                return (
                  <article
                    key={id}
                    className={`grid gap-4 border-b border-openbook-line pb-5 ${
                      isBorrow
                        ? "sm:grid-cols-[96px_minmax(0,1fr)]"
                        : "sm:grid-cols-[96px_minmax(0,1fr)_auto]"
                    }`}
                  >
                    {/* Book Cover Thumbnail */}
                    <div className="h-36 w-24 overflow-hidden rounded-lg border border-openbook-line bg-openbook-50 flex items-center justify-center shadow-xs">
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
                          <p className="font-sans text-[11px] font-bold leading-tight line-clamp-2">
                            {book.title}
                          </p>
                        </div>
                      )}
                    </div>

                    <div className="min-w-0">
                      {book.bookType && (
                        <p className="text-xs font-semibold tracking-[0.14em] text-openbook-500 uppercase">
                          {book.bookType}
                        </p>
                      )}
                      <h2 className="mt-1 font-sans text-xl font-bold text-openbook-900 line-clamp-2">
                        <Link
                          to={`/gallery/view/${book.id}`}
                          className="hover:underline"
                        >
                          {book.title}
                        </Link>
                      </h2>
                      <p className="mt-1 text-[14px] text-openbook-600">
                        {authorsText}
                      </p>
                      {selection && (
                        <p className="mt-2 text-sm font-semibold text-openbook-600">
                          {isBorrow ? "Borrow" : "Buy"} ·{" "}
                          {selection.isNew ? "New" : "Used"}
                        </p>
                      )}
                      <div className="mt-3 flex items-center gap-2">
                        <p className="text-lg font-bold text-openbook-900">
                          {currency.format(itemPrice)}
                        </p>
                        {(selection ? !selection.isNew : priceInfo.isUsed) && (
                          <span className="rounded bg-amber-100 px-1.5 py-0.5 text-[10px] font-semibold uppercase tracking-wide text-amber-800">
                            Used
                          </span>
                        )}
                      </div>
                      {isBorrow && (
                        <p className="mt-2 text-sm text-openbook-600">
                          Pay the full book price of{" "}
                          {currency.format(itemPrice)} upfront.
                          {selection?.rentPrice != null && (
                            <>
                              {" "}
                              Borrowing costs{" "}
                              {currency.format(selection.rentPrice)} per week.
                            </>
                          )}
                        </p>
                      )}
                      {isBorrow && (
                        <button
                          type="button"
                          onClick={() => remove(id)}
                          className="mt-2 cursor-pointer text-sm font-medium text-openbook-500 transition-colors hover:text-openbook-badge"
                        >
                          Remove
                        </button>
                      )}
                    </div>

                    {!isBorrow && (
                      <div className="flex items-center justify-between gap-5 sm:flex-col sm:items-end">
                        <QuantitySelector
                          quantity={quantity}
                          setQuantity={(q) => updateQuantity(id, q)}
                          maxQuantity={
                            book.availableCopies?.find(
                              (c) =>
                                c.isNew === selection?.isNew &&
                                c.buyPrice === priceInfo.price,
                            )?.amount
                          }
                        />

                        <div className="text-right">
                          <p className="font-semibold text-openbook-900">
                            {currency.format(itemPrice * quantity)}
                          </p>
                          <button
                            type="button"
                            onClick={() => remove(id)}
                            className="mt-2 cursor-pointer text-sm font-medium text-openbook-500 transition-colors hover:text-openbook-badge"
                          >
                            Remove
                          </button>
                        </div>
                      </div>
                    )}
                  </article>
                );
              })}
            </section>

            <aside className="h-fit rounded-lg border border-openbook-line bg-openbook-50 p-6">
              <div className="flex items-center gap-3">
                <ShoppingBag className="h-7 w-7 text-openbook-600" />
                <h2 className="font-serif text-2xl font-bold text-openbook-900">
                  Order summary
                </h2>
              </div>

              <dl className="mt-6 space-y-4 text-[15px]">
                <SummaryRow
                  label={`Subtotal (${count} items)`}
                  value={currency.format(subtotal)}
                />
                <SummaryRow
                  label="Shipping"
                  value={shipping === 0 ? "Free" : currency.format(shipping)}
                />
                <SummaryRow
                  label="Estimated tax"
                  value={currency.format(tax)}
                />
              </dl>

              <div className="mt-5 flex items-center justify-between border-t border-openbook-line pt-5">
                <span className="text-lg font-bold text-openbook-900">
                  Total
                </span>
                <span className="text-2xl font-bold text-openbook-900">
                  {currency.format(total)}
                </span>
              </div>

              {error && (
                <p
                  role="alert"
                  className="mt-5 text-sm font-medium text-red-600"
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
                className="mt-6 block w-full cursor-pointer rounded-lg bg-openbook-600 px-5 py-3 text-center text-[15px] font-semibold text-white shadow-sm transition-colors hover:bg-openbook-700 disabled:cursor-not-allowed disabled:opacity-50"
              >
                {submitting ? "Redirecting..." : "Pay with Stripe"}
              </button>
              <button
                type="button"
                onClick={clear}
                className="mt-3 w-full cursor-pointer rounded-lg border border-openbook-600 px-5 py-3 text-[15px] font-semibold text-openbook-600 transition-colors hover:bg-openbook-100"
              >
                Clear cart
              </button>
            </aside>
          </div>
        )}
      </main>
    </div>
  );
}

function SummaryRow({ label, value }: { label: string; value: string }) {
  return (
    <div className="flex items-center justify-between gap-4">
      <dt className="text-openbook-500">{label}</dt>
      <dd className="font-semibold text-openbook-900">{value}</dd>
    </div>
  );
}
