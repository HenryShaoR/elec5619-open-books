import { Link } from "react-router-dom";
import { StarRating } from "./StarRating";
import type { Book } from "../types/book";
import { useCart } from "../hooks/useCart";

export function BookCard({ book }: { book: Book }) {
  const { add } = useCart();

  return (
    <article className="relative overflow-hidden rounded-2xl border border-openbook-line bg-white transition-shadow hover:shadow-[0_8px_24px_rgba(24,54,16,0.13)]">
      <div className={`flex h-64 flex-col justify-end bg-linear-to-b p-4 ${book.cover}`}>
        {book.badge && (
          <span className="absolute top-3 left-3 rounded bg-black/25 px-2 py-1 text-[10px] font-semibold tracking-wider text-white backdrop-blur-sm">
            {book.badge}
          </span>
        )}
        <h3 className="font-serif text-xl leading-tight font-bold text-white">
          <Link
            to={`/gallery/view/${book.id}`}
            className="after:absolute after:inset-0 after:rounded-2xl focus-visible:outline-none focus-visible:after:ring-2 focus-visible:after:ring-inset focus-visible:after:ring-openbook-600"
            aria-label={`View ${book.title} by ${book.author}`}
          >
            {book.title}
          </Link>
        </h3>
        <p className="mt-1 text-[13px] text-white/85">{book.author}</p>
      </div>

      <div className="flex items-end justify-between gap-2 px-4 pt-3.5 pb-4">
        <div>
          <StarRating rating={book.rating} />
          <p className="mt-2 text-xl font-semibold text-openbook-900">${book.price.toFixed(2)}</p>
        </div>
        <button
          type="button"
          onClick={() => add(book.id)}
          aria-label={`Add ${book.title} to cart`}
          className="relative z-10 cursor-pointer rounded-lg bg-openbook-100 px-3.5 py-2 text-[13px] font-medium whitespace-nowrap text-openbook-600 transition-colors hover:bg-openbook-600 hover:text-white"
        >
          + Cart
        </button>
      </div>
    </article>
  );
}
