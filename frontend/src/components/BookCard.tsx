import { Link, useNavigate } from "react-router-dom";
import type { ReactNode } from "react";
import { StarRating } from "./StarRating.tsx";
import { getDefaultCartSelection, remainingStock } from "../utils/cart.ts";
import { useCart } from "../hooks/useCart.ts";
import { getBookPriceInfo, type PriceableBook } from "../utils/pricing.ts";
import type { BookResponse } from "../types/book.ts";

export function AddToCartBtn({ book }: { book: BookCardItem }) {
  const { add, items } = useCart();
  const selection = getDefaultCartSelection(book);
  const canAdd =
    selection != null && remainingStock(items, String(book.id), selection) > 0;

  return (
    <button
      type="button"
      disabled={!canAdd}
      onClick={(e) => {
        e.preventDefault();
        e.stopPropagation();
        if (!canAdd) return;
        add(String(book.id), selection);
      }}
      aria-label={`Add ${book.title} to cart`}
      className="btn btn-secondary px-2.5 py-1 text-xs font-semibold text-openbook-700 hover:border-openbook-600 hover:bg-openbook-600 hover:text-white disabled:cursor-not-allowed disabled:opacity-40"
    >
      + Cart
    </button>
  );
}

export function ReadEbookBtn({ editionId, title }: {
  editionId: string | number;
  title?: string;
}) {
  const navigate = useNavigate();

  return (
    <button
      type="button"
      onClick={(e) => {
        e.preventDefault();
        e.stopPropagation();
        navigate(`/read/${editionId}`);
      }}
      aria-label={title ? `Read ${title}` : "Read eBook"}
      className="btn btn-primary px-2.5 py-1 text-xs font-semibold"
    >
      Read eBook
    </button>
  );
}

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

export interface BookCardProps {
  book: BookCardItem;
  minimal?: boolean;
  actionBtn?: ReactNode;
}

export function BookCard({
  book,
  minimal = false,
  actionBtn,
}: BookCardProps) {
  const authorsText = book.authors?.length
    ? book.authors.join(", ")
    : book.author || "Unknown Author";

  const priceInfo = getBookPriceInfo(book);

  return (
    <Link
      to={`/gallery/view/${book.id}`}
      className="surface-card group flex flex-col justify-between overflow-hidden transition-shadow duration-200 hover:shadow-pop hover:border-openbook-300 cursor-pointer h-full"
    >
      <div className="relative aspect-[2/3] w-full overflow-hidden bg-paper-100 flex items-center justify-center shrink-0 border-b border-openbook-line/60">
        <>
          <img
            src={book.coverImage ?? ""}
            alt={book.title}
            className="h-full w-full object-cover"
            onError={(e) => {
              (e.currentTarget as HTMLElement).style.display = "none";
            }}
          />
          {/* Subtle spine depth on left edge */}
          <div
            aria-hidden="true"
            className="pointer-events-none absolute inset-y-0 left-0 w-2.5 bg-gradient-to-r from-black/20 to-transparent"
          />
        </>

        {book.bookType && (
          <span className="chip absolute top-2.5 left-2.5 bg-black/50 text-white backdrop-blur-xs tracking-wider uppercase text-[10px]">
            {book.bookType}
          </span>
        )}

        {priceInfo.isUsed && (
          <span className="chip absolute top-2.5 right-2.5 bg-gold-100 text-gold-600 uppercase tracking-wide text-[10px]">
            Pre-Owned
          </span>
        )}
      </div>

      <div className="flex flex-1 flex-col p-4">
        <div>
          <h3
            className="font-serif text-sm sm:text-base font-bold text-openbook-900 line-clamp-2 transition-colors group-hover:text-openbook-700"
            title={book.title}
          >
            {book.title}
          </h3>
          <p className="mt-1 text-xs text-openbook-600 line-clamp-1">
            {authorsText}
          </p>
        </div>

        {!minimal && (
          <div className="mt-auto flex items-end justify-between gap-2 border-t border-openbook-line/60 pt-3">
            <div>
              <StarRating rating={book.rating ?? 5.0} />
              <div className="mt-1.5 flex items-center gap-1.5">
                <p className="font-['Times_New_Roman',serif] text-base font-bold text-openbook-900 tabular-nums">
                  {priceInfo.displayPrice}
                </p>
              </div>
            </div>
            {actionBtn}
          </div>
        )}
      </div>
    </Link>
  );
}
