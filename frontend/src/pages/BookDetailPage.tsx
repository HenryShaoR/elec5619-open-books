import { useMemo, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import { Header } from "../components/Header";
import { StarRating } from "../components/StarRating";
import { BookCard } from "../components/BookCard";
import { BOOKS } from "../data/books";
import { getBookDetail } from "../data/bookDetails";
import { useCart } from "../hooks/useCart";

type Format = "Hardcover" | "Paperback" | "eBook" | "Audiobook";

export default function BookDetailPage() {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const { add } = useCart();

  const [quantity, setQuantity] = useState(1);
  const [selectedFormat, setSelectedFormat] = useState<Format>("Hardcover");
  const [activeTab, setActiveTab] = useState<"synopsis" | "specs" | "shipping">("synopsis");
  const [addedToast, setAddedToast] = useState(false);

  const bookData = useMemo(() => {
    if (!id) return null;
    return getBookDetail(id);
  }, [id]);

  // Related books from the same category or other popular books
  const relatedBooks = useMemo(() => {
    if (!bookData) return [];
    return BOOKS.filter((b) => b.id !== bookData.book.id).slice(0, 4);
  }, [bookData]);

  if (!bookData) {
    return (
      <div className="min-h-screen bg-white">
        <Header />
        <main className="mx-auto max-w-4xl px-6 py-24 text-center">
          <p className="text-sm font-semibold tracking-widest text-openbook-500 uppercase">
            Book Not Found
          </p>
          <h1 className="mt-3 font-serif text-3xl font-bold text-openbook-900">
            We couldn't find that book
          </h1>
          <p className="mt-3 text-openbook-600">
            The book you are looking for might have been moved or is currently unavailable.
          </p>
          <Link
            to="/gallery"
            className="mt-8 inline-block rounded-lg bg-openbook-600 px-6 py-3 text-sm font-semibold text-white shadow-sm transition hover:bg-openbook-700"
          >
            ← Back to Gallery
          </Link>
        </main>
      </div>
    );
  }

  const { book, detail } = bookData;

  const formatMultipliers: Record<Format, number> = {
    Hardcover: 1,
    Paperback: 0.78,
    eBook: 0.55,
    Audiobook: 0.9,
  };

  const currentPrice = Number((book.price * formatMultipliers[selectedFormat]).toFixed(2));
  const listPrice = Number((currentPrice * 1.25).toFixed(2));
  const discountAmount = Number((listPrice - currentPrice).toFixed(2));

  const handleAddToCart = () => {
    for (let i = 0; i < quantity; i++) {
      add(book.id);
    }
    setAddedToast(true);
    setTimeout(() => setAddedToast(false), 2400);
  };

  const handleBuyNow = () => {
    for (let i = 0; i < quantity; i++) {
      add(book.id);
    }
    navigate("/shopping-cart");
  };

  return (
    <div className="min-h-screen bg-stone-50/50 pb-24 text-openbook-900">
      <Header />

      {/* Floating Toast Notification */}
      {addedToast && (
        <div className="fixed top-20 right-6 z-50 flex items-center gap-3 rounded-xl border border-openbook-300 bg-white px-5 py-3.5 shadow-xl transition-all animate-bounce">
          <div className="flex h-7 w-7 items-center justify-center rounded-full bg-openbook-500 text-white">
            <svg
              className="h-4 w-4"
              fill="none"
              stroke="currentColor"
              viewBox="0 0 24 24"
              strokeWidth="2.5"
            >
              <path strokeLinecap="round" strokeLinejoin="round" d="M5 13l4 4L19 7" />
            </svg>
          </div>
          <div>
            <p className="text-sm font-semibold text-openbook-900">Added to your cart!</p>
            <p className="text-xs text-openbook-600">
              {quantity}x {book.title} ({selectedFormat})
            </p>
          </div>
          <Link
            to="/shopping-cart"
            className="ml-2 text-xs font-bold text-openbook-600 underline hover:text-openbook-800"
          >
            View Cart
          </Link>
        </div>
      )}

      {/* Breadcrumb & Navigation Bar */}
      <div className="border-b border-openbook-line bg-white/70 backdrop-blur-sm">
        <div className="mx-auto flex max-w-[1600px] items-center justify-between px-6 py-4 sm:px-10 lg:px-16">
          <nav aria-label="Breadcrumb" className="flex items-center gap-2 text-sm text-openbook-500">
            <Link to="/gallery" className="transition hover:text-openbook-900">
              Gallery
            </Link>
            <span>/</span>
            <span className="font-medium text-openbook-700">{book.category}</span>
            <span>/</span>
            <span className="max-w-[200px] truncate text-openbook-900 sm:max-w-md font-medium">
              {book.title}
            </span>
          </nav>

          <Link
            to="/gallery"
            className="inline-flex items-center gap-1.5 text-sm font-semibold text-openbook-600 transition hover:text-openbook-800"
          >
            <svg
              className="h-4 w-4"
              fill="none"
              stroke="currentColor"
              viewBox="0 0 24 24"
              strokeWidth="2"
            >
              <path strokeLinecap="round" strokeLinejoin="round" d="M10 19l-7-7m0 0l7-7m-7 7h18" />
            </svg>
            Back to browse
          </Link>
        </div>
      </div>

      {/* Main Book Detail Section */}
      <main className="mx-auto mt-8 max-w-[1600px] px-6 sm:px-10 lg:px-16">
        <div className="rounded-3xl border border-openbook-line bg-white p-6 shadow-sm sm:p-10 lg:p-12">
          <div className="grid grid-cols-1 gap-10 lg:grid-cols-12 lg:gap-14">
            {/* Left Column: Book Cover Presentation */}
            <div className="lg:col-span-5 flex flex-col items-center">
              <div className="w-full max-w-[380px]">
                <div className="relative aspect-[1/1.45] w-full rounded-2xl p-7 shadow-2xl shadow-openbook-900/25 transition-transform duration-300 hover:scale-[1.01]">
                  {/* Gradient Background matching Book card */}
                  <div
                    className={`absolute inset-0 rounded-2xl bg-linear-to-b ${book.cover} shadow-inner`}
                  />

                  {/* Left Spine Book-Lighting Effect */}
                  <div className="pointer-events-none absolute inset-y-0 left-0 w-8 rounded-l-2xl bg-gradient-to-r from-black/35 via-white/10 to-transparent" />
                  <div className="pointer-events-none absolute inset-y-0 left-3 w-[1px] bg-white/20" />

                  {/* Badge */}
                  {book.badge && (
                    <div className="relative z-10 flex justify-start">
                      <span className="rounded-md bg-black/35 px-3 py-1.5 text-xs font-semibold tracking-wider text-white backdrop-blur-md">
                        {book.badge}
                      </span>
                    </div>
                  )}

                  {/* Book Content Over Cover */}
                  <div className="relative z-10 flex h-full flex-col justify-end">
                    <span className="text-xs font-medium tracking-widest text-white/70 uppercase">
                      {book.category}
                    </span>
                    <h1 className="mt-1 font-serif text-3xl font-bold leading-tight text-white drop-shadow-sm sm:text-4xl">
                      {book.title}
                    </h1>
                    <p className="mt-2 text-base font-medium text-white/90 drop-shadow-sm">
                      {book.author}
                    </p>
                    <div className="mt-4 flex items-center gap-2 border-t border-white/20 pt-3 text-xs text-white/75">
                      <span>{detail.publisher}</span>
                      <span>•</span>
                      <span>{book.releasedAt.split("-")[0]}</span>
                    </div>
                  </div>
                </div>

                {/* Trust Highlights */}
                <div className="mt-8 grid grid-cols-3 gap-3 border-t border-openbook-line pt-6 text-center">
                  <div className="flex flex-col items-center">
                    <div className="flex h-10 w-10 items-center justify-center rounded-full bg-openbook-100 text-openbook-600">
                      <svg
                        className="h-5 w-5"
                        fill="none"
                        stroke="currentColor"
                        viewBox="0 0 24 24"
                        strokeWidth="2"
                      >
                        <path
                          strokeLinecap="round"
                          strokeLinejoin="round"
                          d="M5 8h14M5 8a2 2 0 110-4h14a2 2 0 110 4M5 8v10a2 2 0 002 2h10a2 2 0 002-2V8m-9 4h4"
                        />
                      </svg>
                    </div>
                    <p className="mt-2 text-xs font-semibold text-openbook-900">Free Shipping</p>
                    <p className="text-[11px] text-openbook-500">Orders over $35</p>
                  </div>

                  <div className="flex flex-col items-center">
                    <div className="flex h-10 w-10 items-center justify-center rounded-full bg-openbook-100 text-openbook-600">
                      <svg
                        className="h-5 w-5"
                        fill="none"
                        stroke="currentColor"
                        viewBox="0 0 24 24"
                        strokeWidth="2"
                      >
                        <path
                          strokeLinecap="round"
                          strokeLinejoin="round"
                          d="M4 4v5h.582m15.356 2A8.001 8.001 0 004.582 9m0 0H9m11 11v-5h-.581m0 0a8.003 8.003 0 01-15.357-2m15.357 2H15"
                        />
                      </svg>
                    </div>
                    <p className="mt-2 text-xs font-semibold text-openbook-900">30-Day Returns</p>
                    <p className="text-[11px] text-openbook-500">Hassle-free guarantee</p>
                  </div>

                  <div className="flex flex-col items-center">
                    <div className="flex h-10 w-10 items-center justify-center rounded-full bg-openbook-100 text-openbook-600">
                      <svg
                        className="h-5 w-5"
                        fill="none"
                        stroke="currentColor"
                        viewBox="0 0 24 24"
                        strokeWidth="2"
                      >
                        <path
                          strokeLinecap="round"
                          strokeLinejoin="round"
                          d="M9 12l2 2 4-4m5.618-4.016A11.955 11.955 0 0112 2.944a11.955 11.955 0 01-8.618 3.04A12.02 12.02 0 003 9c0 5.591 3.824 10.29 9 11.622 5.176-1.332 9-6.03 9-11.622 0-1.042-.133-2.052-.382-3.016z"
                        />
                      </svg>
                    </div>
                    <p className="mt-2 text-xs font-semibold text-openbook-900">100% Genuine</p>
                    <p className="text-[11px] text-openbook-500">Direct from publisher</p>
                  </div>
                </div>
              </div>
            </div>

            {/* Right Column: Book Information & Ordering */}
            <div className="lg:col-span-7 flex flex-col justify-between">
              <div>
                {/* Category & Metadata header */}
                <div className="flex flex-wrap items-center gap-2.5">
                  <span className="rounded-full bg-openbook-100 px-3.5 py-1 text-xs font-semibold tracking-wide text-openbook-700 uppercase">
                    {book.category}
                  </span>
                  {book.badge && (
                    <span className="rounded-full bg-amber-100 px-3.5 py-1 text-xs font-bold tracking-wide text-amber-800 uppercase">
                      ★ {book.badge}
                    </span>
                  )}
                  <span className="text-xs text-openbook-500">Released {book.releasedAt}</span>
                </div>

                {/* Title and Author */}
                <h1 className="mt-3 font-serif text-3xl font-bold text-openbook-900 sm:text-4xl lg:text-5xl">
                  {book.title}
                </h1>
                <p className="mt-2 text-lg text-openbook-600">
                  By <span className="font-semibold text-openbook-900">{book.author}</span>
                </p>

                {/* Rating Bar */}
                <div className="mt-4 flex flex-wrap items-center gap-3">
                  <StarRating rating={book.rating} size={18} />
                  <span className="text-sm font-bold text-openbook-900">{book.rating.toFixed(1)}</span>
                  <span className="text-sm text-openbook-500">
                    ({book.reviewCount.toLocaleString()} ratings & reviews)
                  </span>
                  <span className="text-xs text-openbook-400">•</span>
                  <span className="rounded bg-emerald-50 px-2 py-0.5 text-xs font-semibold text-emerald-700">
                    In Stock
                  </span>
                </div>

                {/* Quote block if available */}
                {detail.quote && (
                  <div className="mt-6 rounded-2xl border-l-4 border-openbook-500 bg-openbook-50/70 p-4">
                    <p className="font-serif italic text-openbook-800">
                      "{detail.quote.text}"
                    </p>
                    <p className="mt-1 text-xs font-semibold text-openbook-600">
                      — {detail.quote.source}
                    </p>
                  </div>
                )}

                {/* Pricing section */}
                <div className="mt-6 flex items-baseline gap-3">
                  <span className="font-serif text-4xl font-bold text-openbook-900">
                    ${currentPrice.toFixed(2)}
                  </span>
                  <span className="text-lg text-openbook-400 line-through">
                    ${listPrice.toFixed(2)}
                  </span>
                  <span className="rounded-md bg-rose-100 px-2.5 py-1 text-xs font-bold text-rose-700">
                    Save ${discountAmount.toFixed(2)} (20%)
                  </span>
                </div>

                {/* Format Selector */}
                <div className="mt-6">
                  <p className="text-xs font-semibold tracking-wider text-openbook-500 uppercase">
                    Select Edition / Format
                  </p>
                  <div className="mt-2.5 grid grid-cols-2 gap-3 sm:grid-cols-4">
                    {(["Hardcover", "Paperback", "eBook", "Audiobook"] as Format[]).map((fmt) => {
                      const fmtPrice = (book.price * formatMultipliers[fmt]).toFixed(2);
                      const isSelected = selectedFormat === fmt;
                      return (
                        <button
                          key={fmt}
                          type="button"
                          onClick={() => setSelectedFormat(fmt)}
                          className={`cursor-pointer rounded-xl border p-3 text-left transition-all ${
                            isSelected
                              ? "border-openbook-600 bg-openbook-50/70 ring-2 ring-openbook-500/30"
                              : "border-openbook-line bg-white hover:border-openbook-300"
                          }`}
                        >
                          <p className="text-xs font-medium text-openbook-500">{fmt}</p>
                          <p className="mt-1 font-serif text-base font-bold text-openbook-900">
                            ${fmtPrice}
                          </p>
                        </button>
                      );
                    })}
                  </div>
                </div>

                {/* Quantity and Actions */}
                <div className="mt-8 flex flex-col gap-4 sm:flex-row sm:items-center">
                  <div className="flex items-center rounded-xl border border-openbook-line bg-white p-1">
                    <button
                      type="button"
                      onClick={() => setQuantity((q) => Math.max(1, q - 1))}
                      disabled={quantity <= 1}
                      aria-label="Decrease quantity"
                      className="flex h-10 w-10 items-center justify-center rounded-lg text-lg font-semibold text-openbook-700 transition hover:bg-openbook-100 disabled:opacity-40"
                    >
                      −
                    </button>
                    <span className="w-12 text-center font-serif text-lg font-bold text-openbook-900">
                      {quantity}
                    </span>
                    <button
                      type="button"
                      onClick={() => setQuantity((q) => q + 1)}
                      aria-label="Increase quantity"
                      className="flex h-10 w-10 items-center justify-center rounded-lg text-lg font-semibold text-openbook-700 transition hover:bg-openbook-100"
                    >
                      +
                    </button>
                  </div>

                  <button
                    type="button"
                    onClick={handleAddToCart}
                    className="flex flex-1 cursor-pointer items-center justify-center gap-2 rounded-xl bg-openbook-600 px-6 py-3.5 text-[15px] font-semibold text-white shadow-md transition hover:bg-openbook-700 active:scale-[0.98]"
                  >
                    <svg
                      className="h-5 w-5"
                      fill="none"
                      stroke="currentColor"
                      viewBox="0 0 24 24"
                      strokeWidth="2"
                    >
                      <path
                        strokeLinecap="round"
                        strokeLinejoin="round"
                        d="M3 3h2l.4 2M7 13h10l4-8H5.4M7 13L5.4 5M7 13l-2.293 2.293c-.63.63-.184 1.707.707 1.707H17m0 0a2 2 0 100 4 2 2 0 000-4zm-8 2a2 2 0 11-4 0 2 2 0 014 0z"
                      />
                    </svg>
                    Add to Cart • ${(currentPrice * quantity).toFixed(2)}
                  </button>

                  <button
                    type="button"
                    onClick={handleBuyNow}
                    className="cursor-pointer rounded-xl border border-openbook-600 px-6 py-3.5 text-[15px] font-semibold text-openbook-600 transition hover:bg-openbook-100 active:scale-[0.98]"
                  >
                    Buy Now
                  </button>
                </div>
              </div>

              {/* Quick specs pill row */}
              <div className="mt-8 grid grid-cols-2 gap-3 border-t border-openbook-line pt-6 text-xs text-openbook-600 sm:grid-cols-4">
                <div>
                  <span className="block text-openbook-400">Publisher</span>
                  <span className="font-medium text-openbook-900">{detail.publisher}</span>
                </div>
                <div>
                  <span className="block text-openbook-400">Pages</span>
                  <span className="font-medium text-openbook-900">{detail.pages} pages</span>
                </div>
                <div>
                  <span className="block text-openbook-400">Language</span>
                  <span className="font-medium text-openbook-900">{detail.language}</span>
                </div>
                <div>
                  <span className="block text-openbook-400">ISBN-13</span>
                  <span className="font-medium text-openbook-900">{detail.isbn13}</span>
                </div>
              </div>
            </div>
          </div>
        </div>

        {/* Tabbed Content: Synopsis, Specs, Shipping */}
        <section className="mt-12 rounded-3xl border border-openbook-line bg-white p-6 shadow-sm sm:p-10">
          <div className="flex border-b border-openbook-line gap-8">
            <button
              type="button"
              onClick={() => setActiveTab("synopsis")}
              className={`cursor-pointer pb-4 text-base font-semibold transition ${
                activeTab === "synopsis"
                  ? "border-b-2 border-openbook-600 text-openbook-900"
                  : "text-openbook-500 hover:text-openbook-800"
              }`}
            >
              Book Synopsis
            </button>
            <button
              type="button"
              onClick={() => setActiveTab("specs")}
              className={`cursor-pointer pb-4 text-base font-semibold transition ${
                activeTab === "specs"
                  ? "border-b-2 border-openbook-600 text-openbook-900"
                  : "text-openbook-500 hover:text-openbook-800"
              }`}
            >
              Product Details & Specs
            </button>
            <button
              type="button"
              onClick={() => setActiveTab("shipping")}
              className={`cursor-pointer pb-4 text-base font-semibold transition ${
                activeTab === "shipping"
                  ? "border-b-2 border-openbook-600 text-openbook-900"
                  : "text-openbook-500 hover:text-openbook-800"
              }`}
            >
              Delivery & Returns
            </button>
          </div>

          <div className="pt-8">
            {activeTab === "synopsis" && (
              <div className="space-y-4 max-w-4xl text-base leading-relaxed text-openbook-800">
                {detail.synopsis.map((paragraph, idx) => (
                  <p key={idx}>{paragraph}</p>
                ))}
              </div>
            )}

            {activeTab === "specs" && (
              <div className="max-w-2xl">
                <dl className="divide-y divide-openbook-line text-sm">
                  <div className="grid grid-cols-3 py-3">
                    <dt className="text-openbook-500">Title</dt>
                    <dd className="col-span-2 font-medium text-openbook-900">{book.title}</dd>
                  </div>
                  <div className="grid grid-cols-3 py-3">
                    <dt className="text-openbook-500">Author</dt>
                    <dd className="col-span-2 font-medium text-openbook-900">{book.author}</dd>
                  </div>
                  <div className="grid grid-cols-3 py-3">
                    <dt className="text-openbook-500">Category</dt>
                    <dd className="col-span-2 font-medium text-openbook-900">{book.category}</dd>
                  </div>
                  <div className="grid grid-cols-3 py-3">
                    <dt className="text-openbook-500">Publisher</dt>
                    <dd className="col-span-2 font-medium text-openbook-900">{detail.publisher}</dd>
                  </div>
                  <div className="grid grid-cols-3 py-3">
                    <dt className="text-openbook-500">Publication Date</dt>
                    <dd className="col-span-2 font-medium text-openbook-900">{book.releasedAt}</dd>
                  </div>
                  <div className="grid grid-cols-3 py-3">
                    <dt className="text-openbook-500">Page Count</dt>
                    <dd className="col-span-2 font-medium text-openbook-900">{detail.pages} pages</dd>
                  </div>
                  <div className="grid grid-cols-3 py-3">
                    <dt className="text-openbook-500">ISBN-13</dt>
                    <dd className="col-span-2 font-medium text-openbook-900">{detail.isbn13}</dd>
                  </div>
                  <div className="grid grid-cols-3 py-3">
                    <dt className="text-openbook-500">Dimensions</dt>
                    <dd className="col-span-2 font-medium text-openbook-900">{detail.dimensions}</dd>
                  </div>
                  <div className="grid grid-cols-3 py-3">
                    <dt className="text-openbook-500">Shipping Weight</dt>
                    <dd className="col-span-2 font-medium text-openbook-900">{detail.weight}</dd>
                  </div>
                </dl>
              </div>
            )}

            {activeTab === "shipping" && (
              <div className="max-w-3xl space-y-4 text-sm text-openbook-700">
                <div className="rounded-xl bg-openbook-50 p-4">
                  <h4 className="font-semibold text-openbook-900">Standard & Express Delivery</h4>
                  <p className="mt-1">
                    Orders placed before 2:00 PM AEST ship the same business day. Standard delivery
                    takes 2-4 business days across Australia. Express shipping options available at checkout.
                  </p>
                </div>
                <div className="rounded-xl bg-openbook-50 p-4">
                  <h4 className="font-semibold text-openbook-900">Hassle-Free 30-Day Returns</h4>
                  <p className="mt-1">
                    If you're not completely satisfied with your purchase, you may return the book in
                    its original condition within 30 days for a full refund or exchange.
                  </p>
                </div>
              </div>
            )}
          </div>
        </section>

        {/* Customer Reviews Section */}
        <section className="mt-12 rounded-3xl border border-openbook-line bg-white p-6 shadow-sm sm:p-10">
          <div className="flex flex-col gap-6 sm:flex-row sm:items-center sm:justify-between border-b border-openbook-line pb-8">
            <div>
              <p className="text-xs font-semibold tracking-widest text-openbook-500 uppercase">
                Reader Feedback
              </p>
              <h2 className="mt-1 font-serif text-2xl sm:text-3xl font-bold text-openbook-900">
                Customer Reviews
              </h2>
            </div>
            <div className="flex items-center gap-4">
              <div className="text-right">
                <p className="font-serif text-3xl font-bold text-openbook-900">
                  {book.rating.toFixed(1)}
                </p>
                <p className="text-xs text-openbook-500">out of 5 stars</p>
              </div>
              <StarRating rating={book.rating} size={20} />
            </div>
          </div>

          {/* Review List */}
          <div className="mt-8 divide-y divide-openbook-line">
            {detail.reviews.map((rev) => (
              <article key={rev.id} className="py-6 first:pt-0 last:pb-0">
                <div className="flex items-center justify-between">
                  <div className="flex items-center gap-3">
                    <div className="flex h-9 w-9 items-center justify-center rounded-full bg-openbook-200 text-sm font-bold text-openbook-800">
                      {rev.author[0]}
                    </div>
                    <div>
                      <p className="text-sm font-semibold text-openbook-900">{rev.author}</p>
                      <div className="flex items-center gap-2">
                        {rev.verified && (
                          <span className="text-[11px] font-medium text-emerald-700">
                            ✓ Verified Purchase
                          </span>
                        )}
                        <span className="text-xs text-openbook-400">•</span>
                        <span className="text-xs text-openbook-500">{rev.date}</span>
                      </div>
                    </div>
                  </div>
                  <StarRating rating={rev.rating} size={14} />
                </div>

                <h3 className="mt-3 text-base font-semibold text-openbook-900">{rev.title}</h3>
                <p className="mt-1.5 text-sm leading-relaxed text-openbook-700">{rev.content}</p>

                <div className="mt-3 flex items-center gap-2 text-xs text-openbook-500">
                  <span>Helpful?</span>
                  <button
                    type="button"
                    className="cursor-pointer rounded border border-openbook-line px-2 py-0.5 hover:bg-openbook-100"
                  >
                    Yes ({rev.likes})
                  </button>
                </div>
              </article>
            ))}
          </div>
        </section>

        {/* Recommended Books Section */}
        {relatedBooks.length > 0 && (
          <section className="mt-14">
            <div className="flex items-baseline justify-between">
              <div>
                <p className="text-xs font-semibold tracking-widest text-openbook-500 uppercase">
                  More Discoveries
                </p>
                <h2 className="mt-1 font-serif text-2xl sm:text-3xl font-bold text-openbook-900">
                  Readers Also Enjoyed
                </h2>
              </div>
              <Link
                to="/gallery"
                className="text-sm font-semibold text-openbook-600 hover:text-openbook-800"
              >
                View all books →
              </Link>
            </div>

            <div className="mt-6 grid grid-cols-1 gap-6 sm:grid-cols-2 md:grid-cols-3 lg:grid-cols-4">
              {relatedBooks.map((relBook) => (
                <BookCard key={relBook.id} book={relBook} />
              ))}
            </div>
          </section>
        )}
      </main>
    </div>
  );
}
