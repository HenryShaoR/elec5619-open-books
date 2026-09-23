import { Link } from "react-router-dom";
import { StarRating } from "./StarRating";
import { useCart } from "../hooks/useCart";

export interface BookCardItem {
  id: string | number;
  title: string;
  author?: string;
  authors?: string[];
  price?: number | null;
  cover?: string;
  coverImage?: string | null;
  bookType?: string | null;
  rating?: number | null;
  availableCopies?: {
    isNew: boolean;
    buyPrice: number | null;
    rentPrice?: number | null;
    isPlatformUpload?: boolean;
    amount?: number;
  }[];
}

export function getBookPriceInfo(book: {
  price?: number | null;
  availableCopies?: {
    isNew: boolean;
    buyPrice: number | null;
    rentPrice?: number | null;
  }[];
}) {
  const copies = book.availableCopies ?? [];

  const brandNewWithPrice = copies
    .filter((c) => c.isNew && c.buyPrice != null)
    .map((c) => Number(c.buyPrice));

  const usedWithPrice = copies
    .filter((c) => !c.isNew && c.buyPrice != null)
    .map((c) => Number(c.buyPrice));

  if (brandNewWithPrice.length > 0) {
    const positive = brandNewWithPrice.filter((p) => p > 0);
    const minPrice = positive.length > 0 ? Math.min(...positive) : Math.min(...brandNewWithPrice);
    return { price: minPrice, isUsed: false };
  }

  if (usedWithPrice.length > 0) {
    const positive = usedWithPrice.filter((p) => p > 0);
    const minPrice = positive.length > 0 ? Math.min(...positive) : Math.min(...usedWithPrice);
    return { price: minPrice, isUsed: true };
  }

  if (book.price != null) {
    return { price: Number(book.price), isUsed: false };
  }

  return { price: null, isUsed: false };
}

export function BookCard({ book }: { book: BookCardItem }) {
  const { add } = useCart();
  const authorsText = book.authors?.length
    ? book.authors.join(", ")
    : book.author || "Unknown Author";

  const { price, isUsed } = getBookPriceInfo(book);
  const displayPrice = price != null ? `$${price.toFixed(2)}` : "—";
  const coverClass = book.cover || "bg-gradient-to-br from-openbook-800 to-openbook-950";

  return (
    <Link
      to={`/gallery/view/${book.id}`}
      className="group flex flex-col justify-between overflow-hidden rounded-2xl border border-openbook-line bg-white transition-shadow hover:shadow-[0_8px_24px_rgba(24,54,16,0.13)] cursor-pointer"
    >
      <div className="relative h-48 w-full overflow-hidden bg-openbook-100 flex items-center justify-center">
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
          <div className={`flex h-full w-full flex-col justify-end p-5 text-white ${coverClass}`}>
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

      <div className="flex flex-1 flex-col justify-between p-4">
        <div>
          <h3
            className="font-sans text-sm font-bold text-openbook-900 line-clamp-1 transition-colors group-hover:text-openbook-600"
            title={book.title}
          >
            {book.title}
          </h3>
          <p className="mt-0.5 text-[11px] text-openbook-600 line-clamp-1">
            {authorsText}
          </p>
        </div>

        <div className="mt-3 flex items-end justify-between gap-2 border-t border-openbook-line/60 pt-3">
          <div>
            <StarRating rating={book.rating ?? 5.0} />
            <div className="mt-1 flex items-center gap-1.5">
              <p className="text-base font-bold text-openbook-900">
                {displayPrice}
              </p>
              {isUsed && (
                <span className="rounded bg-amber-100 px-1.5 py-0.5 text-[10px] font-semibold text-amber-800 uppercase tracking-wide">
                  Used
                </span>
              )}
            </div>
          </div>
          <button
            type="button"
            onClick={(e) => {
              e.preventDefault();
              e.stopPropagation();
              add(String(book.id));
            }}
            aria-label={`Add ${book.title} to cart`}
            className="relative z-10 cursor-pointer rounded-lg bg-openbook-100 px-3 py-1.5 text-xs font-medium whitespace-nowrap text-openbook-600 transition-colors hover:bg-openbook-600 hover:text-white"
          >
            + Cart
          </button>
        </div>
      </div>
    </Link>
  );
}
