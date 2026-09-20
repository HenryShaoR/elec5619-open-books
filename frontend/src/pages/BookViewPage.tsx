import { useState } from "react";
import { Link, useParams } from "react-router-dom";
import { Header } from "../components/Header";
import { StarRating } from "../components/StarRating";
import { BOOKS } from "../data/books";
import { useCart } from "../hooks/useCart";
import type { Book } from "../types/book";

const SAMPLE_COMMENTS = [
  { name: "Alex", rating: 5, text: "An engaging read that kept me coming back. I'm glad I picked this one up." },
  { name: "Sam", rating: 4, text: "Plenty to think about after the final page. A great choice for our next book club discussion." },
];

export default function BookViewPage() {
  const { id } = useParams<{ id: string }>();
  const book = BOOKS.find((candidate) => candidate.id === id);

  return (
    <div className="min-h-screen bg-white">
      <Header />
      <main className="mx-auto max-w-[1200px] px-6 py-10 sm:px-10 lg:px-16">
        <Link to="/gallery" className="text-sm font-semibold text-openbook-600 underline-offset-4 hover:underline">
          &larr; Back to browse
        </Link>

        {book ? (
          <BookDetails key={book.id} book={book} />
        ) : (
          <section className="py-20 text-center">
            <h1 className="font-serif text-4xl font-bold text-openbook-900">Book not found</h1>
            <p className="mt-4 text-openbook-600">Return to browse to find your next read.</p>
          </section>
        )}
      </main>
    </div>
  );
}

function BookDetails({ book }: { book: Book }) {
  const { add } = useCart();
  const [addedCount, setAddedCount] = useState(0);

  return (
    <>
      <section className="mt-8 grid gap-10 md:grid-cols-[minmax(0,320px)_minmax(0,1fr)] md:gap-14">
        <div
          role="img"
          aria-label={`${book.title} book cover`}
          className={`relative flex aspect-[2/3] w-full max-w-80 flex-col justify-end self-start justify-self-center rounded-2xl bg-linear-to-b p-8 shadow-lg ${book.cover}`}
        >
          {book.badge && (
            <span className="absolute top-5 left-5 rounded bg-black/25 px-3 py-1 text-xs font-semibold tracking-wider text-white">
              {book.badge}
            </span>
          )}
          <p className="font-serif text-4xl leading-tight font-bold text-white">{book.title}</p>
          <p className="mt-4 text-lg text-white/85">{book.author}</p>
        </div>

        <div>
          <p className="text-sm font-semibold tracking-widest text-openbook-500 uppercase">{book.category}</p>
          <h1 className="mt-3 font-serif text-4xl leading-tight font-bold text-openbook-900 sm:text-5xl">{book.title}</h1>
          <p className="mt-4 text-lg text-openbook-600">by {book.author}</p>
          <div className="mt-5 flex flex-wrap items-center gap-3">
            <StarRating rating={book.rating} size={20} />
            <span className="font-semibold">{book.rating.toFixed(1)} / 5</span>
            <span className="text-sm text-openbook-600">({book.reviewCount.toLocaleString("en-US")} ratings)</span>
          </div>

          <section className="mt-8 border-t border-openbook-line pt-6" aria-labelledby="description-heading">
            <h2 id="description-heading" className="font-serif text-2xl font-bold">Description</h2>
            <p className="mt-3 leading-relaxed text-openbook-800">{book.description}</p>
          </section>

          <p className="mt-8 text-3xl font-semibold">${book.price.toFixed(2)}</p>
          <div className="mt-5 flex flex-wrap items-center gap-4">
            <button
              type="button"
              onClick={() => {
                add(book.id);
                setAddedCount((count) => count + 1);
              }}
              className="w-full cursor-pointer rounded-lg bg-openbook-600 px-8 py-3.5 font-semibold text-white transition-colors hover:bg-openbook-700 focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-openbook-600 sm:w-auto"
            >
              Add to shopping cart
            </button>
            <Link to="/shopping-cart" className="font-semibold text-openbook-600 underline underline-offset-4">View cart</Link>
          </div>
          <p role="status" className="mt-3 min-h-6 text-sm text-openbook-600">
            {addedCount > 0 && `${addedCount} ${addedCount === 1 ? "copy" : "copies"} of ${book.title} added to your cart.`}
          </p>
        </div>
      </section>

      <section className="mt-14 border-t border-openbook-line pt-8" aria-labelledby="comments-heading">
        <h2 id="comments-heading" className="font-serif text-3xl font-bold">Comments</h2>
        <div className="mt-6 grid gap-5 sm:grid-cols-2">
          {SAMPLE_COMMENTS.map((comment) => (
            <article key={comment.name} className="rounded-xl border border-openbook-line bg-openbook-50 p-6">
              <div className="flex flex-wrap items-center justify-between gap-3">
                <h3 className="font-semibold">{comment.name}</h3>
                <StarRating rating={comment.rating} />
              </div>
              <p className="mt-4 leading-relaxed text-openbook-800">{comment.text}</p>
            </article>
          ))}
        </div>
      </section>
    </>
  );
}
