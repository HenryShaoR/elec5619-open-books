import { Link } from "react-router-dom";
import { Header } from "../components/Header";
import { BOOKS } from "../data/books";
import { useCart } from "../hooks/useCart";

const currency = new Intl.NumberFormat("en-US", {
  style: "currency",
  currency: "USD",
});

export default function ShoppingCartPage() {
  const { items, count, updateQuantity, remove, clear } = useCart();
  const cartBooks = items
    .map((item) => {
      const book = BOOKS.find((candidate) => candidate.id === item.bookId);
      return book ? { ...item, book } : null;
    })
    .filter((item) => item !== null);

  const subtotal = cartBooks.reduce((total, item) => total + item.book.price * item.quantity, 0);
  const shipping = subtotal > 0 && subtotal < 50 ? 4.99 : 0;
  const tax = subtotal * 0.08;
  const total = subtotal + shipping + tax;

  return (
    <div className="min-h-screen bg-white">
      <Header />

      <main className="mx-auto max-w-[1400px] px-6 py-10 sm:px-10 lg:px-16">
        <div className="flex flex-col gap-3 border-b border-openbook-line pb-8 md:flex-row md:items-end md:justify-between">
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

        {cartBooks.length === 0 ? (
          <section className="mx-auto flex max-w-xl flex-col items-center py-24 text-center">
            <ShoppingBagIcon className="h-16 w-16 text-openbook-500" />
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
              {cartBooks.map(({ book, quantity }) => (
                <article
                  key={book.id}
                  className="grid gap-4 border-b border-openbook-line pb-5 sm:grid-cols-[96px_minmax(0,1fr)_auto]"
                >
                  <div
                    className={`flex h-36 w-24 flex-col justify-end rounded-lg bg-linear-to-b p-3 ${book.cover}`}
                  >
                    <p className="font-serif text-sm leading-tight font-bold text-white">
                      {book.title}
                    </p>
                  </div>

                  <div className="min-w-0">
                    <p className="text-xs font-semibold tracking-[0.14em] text-openbook-500 uppercase">
                      {book.category}
                    </p>
                    <h2 className="mt-1 font-serif text-2xl font-bold text-openbook-900">
                      {book.title}
                    </h2>
                    <p className="mt-1 text-[15px] text-openbook-500">{book.author}</p>
                    <p className="mt-4 text-lg font-semibold text-openbook-900">
                      {currency.format(book.price)}
                    </p>
                  </div>

                  <div className="flex items-center justify-between gap-5 sm:flex-col sm:items-end">
                    <div className="flex items-center rounded-lg border border-openbook-line">
                      <button
                        type="button"
                        onClick={() => updateQuantity(book.id, quantity - 1)}
                        className="h-10 w-10 cursor-pointer text-xl font-medium text-openbook-600 transition-colors hover:bg-openbook-100"
                        aria-label={`Decrease quantity of ${book.title}`}
                      >
                        -
                      </button>
                      <span className="flex h-10 min-w-10 items-center justify-center border-x border-openbook-line px-3 text-sm font-semibold text-openbook-900">
                        {quantity}
                      </span>
                      <button
                        type="button"
                        onClick={() => updateQuantity(book.id, quantity + 1)}
                        className="h-10 w-10 cursor-pointer text-xl font-medium text-openbook-600 transition-colors hover:bg-openbook-100"
                        aria-label={`Increase quantity of ${book.title}`}
                      >
                        +
                      </button>
                    </div>

                    <div className="text-right">
                      <p className="font-semibold text-openbook-900">
                        {currency.format(book.price * quantity)}
                      </p>
                      <button
                        type="button"
                        onClick={() => remove(book.id)}
                        className="mt-2 cursor-pointer text-sm font-medium text-openbook-500 transition-colors hover:text-openbook-badge"
                      >
                        Remove
                      </button>
                    </div>
                  </div>
                </article>
              ))}
            </section>

            <aside className="h-fit rounded-lg border border-openbook-line bg-openbook-50 p-6">
              <div className="flex items-center gap-3">
                <ShoppingBagIcon className="h-7 w-7 text-openbook-600" />
                <h2 className="font-serif text-2xl font-bold text-openbook-900">
                  Order summary
                </h2>
              </div>

              <dl className="mt-6 space-y-4 text-[15px]">
                <SummaryRow label={`Subtotal (${count} items)`} value={currency.format(subtotal)} />
                <SummaryRow
                  label="Shipping"
                  value={shipping === 0 ? "Free" : currency.format(shipping)}
                />
                <SummaryRow label="Estimated tax" value={currency.format(tax)} />
              </dl>

              <div className="mt-5 flex items-center justify-between border-t border-openbook-line pt-5">
                <span className="text-lg font-bold text-openbook-900">Total</span>
                <span className="text-2xl font-bold text-openbook-900">
                  {currency.format(total)}
                </span>
              </div>

              <button
                type="button"
                className="mt-6 w-full cursor-pointer rounded-lg bg-openbook-600 px-5 py-3 text-[15px] font-semibold text-white shadow-sm transition-colors hover:bg-openbook-700"
              >
                Checkout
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

function ShoppingBagIcon({ className = "" }: { className?: string }) {
  return (
    <svg
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="1.7"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      className={className}
    >
      <path d="M4 7h16v13a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7z" />
      <path d="M9 10V6a3 3 0 0 1 6 0v4" />
    </svg>
  );
}
