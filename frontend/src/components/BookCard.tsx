import { Link } from "react-router-dom";
import { StarRating } from "./StarRating";
import { getDefaultCartSelection, remainingStock } from "../utils/cart";
import { useCart } from "../hooks/useCart";
import { getBookPriceInfo, type PriceableBook } from "../utils/pricing";
import type { BookResponse } from "../types/book";

export interface BookCardItem extends PriceableBook {
  price: BookResponse["price"];
  availableCopies?: BookResponse["availableCopies"];
  id: string | number;
  title: string;
  author?: string;
  authors?: string[];
  cover?: string;
  coverImage?: string | null;
  bookType?: string | null;
  rating?: number | null;
  ratingNumber?: number;
}

export function BookCard({
  book,
  minimal = false,
}: {
  book: BookCardItem;
  minimal?: boolean;
}) {
  const { add, items } = useCart();
  const authorsText = book.authors?.length
    ? book.authors.join(", ")
    : book.author || "Unknown Author";

  const priceInfo = getBookPriceInfo(book);
  const selection = getDefaultCartSelection(book);
  const canAdd =
    selection != null && remainingStock(items, String(book.id), selection) > 0;
  const coverClass =
    book.cover || "bg-gradient-to-br from-openbook-800 to-openbook-950";

  return (
    <Link
      to={`/gallery/view/${book.id}`}
      className="group flex flex-col justify-between overflow-hidden rounded-2xl border border-openbook-line bg-white transition-shadow hover:shadow-[0_8px_24px_rgba(24,54,16,0.13)] cursor-pointer h-full"
    >
      <div className="relative h-48 w-full overflow-hidden bg-openbook-100 flex items-center justify-center shrink-0">
        {book.coverImage ? (
          <img
            src={book.coverImage}
            alt={book.title}
            className="h-full w-full object-cover transition-transform duration-300 group-hover:scale-105"
            onError={(e) => {
              (e.currentTarget as HTMLElement).style.display = "none";
            }}
          />
        ) : (
          <div
            className={`flex h-full w-full flex-col justify-end p-5 text-white ${coverClass}`}
          >
            {book.bookType && (
              <span className="text-[11px] font-semibold uppercase tracking-wider text-openbook-300">
                {book.bookType}
              </span>
            )}
            <h3 className="mt-1 font-sans text-lg font-bold leading-snug line-clamp-2">
              {book.title}
            </h3>
            <p className="mt-1 text-xs text-white/80 line-clamp-1">
              {authorsText}
            </p>
          </div>
        )}

        {book.bookType && (
          <span className="absolute top-3 left-3 rounded bg-black/40 px-2 py-1 text-[10px] font-semibold tracking-wider text-white backdrop-blur-sm uppercase">
            {book.bookType}
          </span>
        )}
      </div>

      <div className="flex flex-1 flex-col p-4">
        <div>
          <h3
            className="font-sans text-sm font-bold text-openbook-900 line-clamp-2 transition-colors group-hover:text-openbook-600"
            title={book.title}
          >
            {book.title}
          </h3>
          <p className="mt-1 text-[11px] text-openbook-600 line-clamp-1">
            {authorsText}
          </p>
        </div>

        {!minimal && (
          <div className="mt-auto flex items-end justify-between gap-2 border-t border-openbook-line/60 pt-3">
            <div>
              <StarRating rating={book.rating ?? 5.0} />
              <div className="mt-1 flex items-center gap-1.5">
                <p className="text-base font-bold text-openbook-900">
                  {priceInfo.displayPrice}
                </p>
                {priceInfo.isUsed && (
                  <span className="rounded bg-amber-100 px-1.5 py-0.5 text-[10px] font-semibold text-amber-800 uppercase tracking-wide">
                    Used
                  </span>
                )}
              </div>
            </div>
            {book.bookType?.toUpperCase() !== "EBOOK" && <button
              type="button"
              disabled={!canAdd}
              onClick={(e) => {
                e.preventDefault();
                e.stopPropagation();
                if (!canAdd) return;
                add(String(book.id), selection);
              }}
              aria-label={`Add ${book.title} to cart`}
              className="disabled:cursor-not-allowed disabled:opacity-50 relative z-10 cursor-pointer rounded-lg bg-openbook-100 px-3 py-1.5 text-xs font-medium whitespace-nowrap text-openbook-600 transition-colors hover:bg-openbook-600 hover:text-white"
            >
              + Cart
            </button>}
          </div>
        )}
      </div>
    </Link>
  );
}
