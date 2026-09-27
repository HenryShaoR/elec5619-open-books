import { useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { Header } from "../components/Header";
import { StarRating } from "../components/StarRating";
import { Loading } from "../components/Loading";
import { getBookPriceInfo } from "../utils/pricing";
import { fetchBookById, type BookResponse } from "../api/books";
import { getDefaultCartSelection, remainingStock } from "../utils/cart";
import { useCart } from "../hooks/useCart";

const SAMPLE_COMMENTS = [
  { name: "Alex", rating: 5, text: "An engaging read that kept me coming back. I'm glad I picked this one up." },
  { name: "Sam", rating: 4, text: "Plenty to think about after the final page. A great choice for our next book club discussion." },
];

export default function BookViewPage() {
  const { id } = useParams<{ id: string }>();
  const [prevId, setPrevId] = useState(id);
  const [book, setBook] = useState<BookResponse | null>(null);
  const [loading, setLoading] = useState(Boolean(id));

  if (id !== prevId) {
    setPrevId(id);
    setLoading(Boolean(id));
  }

  useEffect(() => {
    if (!id) return;

    let active = true;
    fetchBookById(id)
      .then((data) => {
        if (active) {
          setBook(data);
        }
      })
      .catch(() => {
        if (active) {
          setBook(null);
        }
      })
      .finally(() => {
        if (active) {
          setLoading(false);
        }
      });

    return () => {
      active = false;
    };
  }, [id]);

  return (
    <div className="min-h-screen bg-white">
      <Header />
      <main className="mx-auto max-w-[1200px] px-6 py-10 sm:px-10 lg:px-16">
        <Link to="/gallery" className="text-sm font-semibold text-openbook-600 underline-offset-4 hover:underline">
          &larr; Back to browse
        </Link>

        {loading ? (
          <Loading
            className="my-24 flex flex-col items-center justify-center gap-3 text-openbook-600"
            spinnerClassName="h-8 w-8 text-openbook-600"
            message="Loading book details…"
          />
        ) : book ? (
          <BookDetails key={book.id} book={book} />
        ) : (
          <section className="py-20 text-center">
            <h1 className="font-sans text-3xl font-bold text-openbook-900">Book not found</h1>
            <p className="mt-4 text-openbook-600">Return to browse to find your next read.</p>
          </section>
        )}
      </main>
    </div>
  );
}

function BookDetails({ book }: { book: BookResponse }) {
  const { add, items } = useCart();
  const [addedCount, setAddedCount] = useState(0);

  const authorsText = book.authors?.length ? book.authors.join(", ") : "Unknown Author";
  const priceInfo = getBookPriceInfo(book);
  const selection = getDefaultCartSelection(book);
  const canAdd = selection != null && remainingStock(items, String(book.id), selection) > 0;

  return (
    <>
      <section className="mt-8 grid gap-10 md:grid-cols-[minmax(0,320px)_minmax(0,1fr)] md:gap-14">
        {/* Book Jacket / Cover */}
        <div className="self-start justify-self-center w-full max-w-80">
          {book.coverImage ? (
            <div className="overflow-hidden rounded-2xl border border-openbook-line shadow-lg bg-openbook-50">
              <img
                src={book.coverImage}
                alt={`${book.title} book cover`}
                className="aspect-[2/3] w-full object-cover"
                onError={(e) => {
                  (e.currentTarget as HTMLElement).style.display = "none";
                }}
              />
            </div>
          ) : (
            <div className="flex aspect-[2/3] w-full flex-col justify-end rounded-2xl bg-gradient-to-br from-openbook-800 to-openbook-950 p-8 text-white shadow-lg">
              {book.bookType && (
                <span className="mb-2 self-start rounded bg-black/30 px-2.5 py-1 text-[11px] font-bold tracking-wider uppercase text-openbook-200">
                  {book.bookType}
                </span>
              )}
              <p className="font-sans text-2xl font-bold leading-tight text-white">{book.title}</p>
              <p className="mt-3 text-sm text-white/85">{authorsText}</p>
            </div>
          )}
        </div>

        {/* Book Info */}
        <div>
          {book.bookType && (
            <p className="text-xs font-bold tracking-widest text-openbook-500 uppercase">{book.bookType}</p>
          )}
          <h1 className="mt-2 font-sans text-3xl sm:text-4xl font-bold text-openbook-900 leading-tight">
            {book.title}
          </h1>
          <p className="mt-3 text-base text-openbook-600">by <span className="font-semibold text-openbook-800">{authorsText}</span></p>

          <div className="mt-4 flex flex-wrap items-center gap-3">
            <StarRating rating={book.rating ?? 5.0} size={18} />
            <span className="font-semibold text-sm">{(book.rating ?? 5.0).toFixed(1)} / 5</span>
            <span className="text-xs text-openbook-500">({book.ratingNumber || 0} reviews)</span>
          </div>

          {/* Metadata Specs Pill Row */}
          <div className="mt-5 flex flex-wrap gap-2 text-xs text-openbook-700">
            {book.isbn13 && (
              <span className="rounded-md border border-openbook-200 bg-openbook-50 px-2.5 py-1 font-mono">
                ISBN-13: {book.isbn13}
              </span>
            )}
            {book.pageNumber && (
              <span className="rounded-md border border-openbook-200 bg-openbook-50 px-2.5 py-1">
                {book.pageNumber} pages
              </span>
            )}
          </div>

          <section className="mt-6 border-t border-openbook-line pt-6" aria-labelledby="description-heading">
            <h2 id="description-heading" className="font-sans text-xl font-bold text-openbook-900">Description</h2>
            <p className="mt-3 leading-relaxed text-openbook-800 whitespace-pre-line text-sm sm:text-base">
              {book.description || "No synopsis available for this catalogue edition."}
            </p>
          </section>

          <div className="mt-8 flex flex-wrap items-baseline gap-2.5">
            <p className="font-sans text-3xl font-bold text-openbook-900">{priceInfo.displayPrice}</p>
            {priceInfo.isUsed && (
              <span className="rounded-md bg-amber-100 px-2.5 py-1 text-xs font-semibold uppercase tracking-wide text-amber-800">
                Used
              </span>
            )}
            <Link to={`/gallery/view/${book.id}/prices`} className="text-sm font-semibold text-openbook-600 underline underline-offset-4 hover:text-openbook-800">
              View more prices
            </Link>
          </div>
          <div className="mt-5 flex flex-wrap items-center gap-4">
            <button
              type="button"
              disabled={!canAdd}
              onClick={() => {
                if (!canAdd) return;
                add(String(book.id), selection);
                setAddedCount((count) => count + 1);
              }}
              className="disabled:cursor-not-allowed disabled:opacity-50 w-full cursor-pointer rounded-lg bg-openbook-600 px-8 py-3.5 font-semibold text-white transition-colors hover:bg-openbook-700 focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-openbook-600 sm:w-auto"
            >
              Add to shopping cart
            </button>
            <Link to="/shopping-cart" className="font-semibold text-openbook-600 underline underline-offset-4 text-sm">
              View cart
            </Link>
          </div>
          <p role="status" className="mt-3 min-h-6 text-xs text-openbook-600">
            {addedCount > 0 && `${addedCount} ${addedCount === 1 ? "copy" : "copies"} of ${book.title} added to your cart.`}
          </p>
        </div>
      </section>

      <section className="mt-14 border-t border-openbook-line pt-8" aria-labelledby="comments-heading">
        <h2 id="comments-heading" className="font-sans text-2xl font-bold text-openbook-900">Customer Comments</h2>
        <div className="mt-6 grid gap-5 sm:grid-cols-2">
          {SAMPLE_COMMENTS.map((comment) => (
            <article key={comment.name} className="rounded-xl border border-openbook-line bg-openbook-50 p-6">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <h3 className="font-semibold text-openbook-900">{comment.name}</h3>
                <StarRating rating={comment.rating} />
              </div>
              <p className="mt-4 leading-relaxed text-sm text-openbook-800">{comment.text}</p>
            </article>
          ))}
        </div>
      </section>
    </>
  );
}
