import { Link, useNavigate } from "react-router-dom";
import { useState, type ReactNode } from "react";
import { BookOpen } from "lucide-react";
import { StarRating } from "./StarRating.tsx";
import { getDefaultCartSelection, remainingStock } from "../utils/cart.ts";
import { useCart } from "../hooks/useCart.ts";
import { getBookPriceInfo, type PriceableBook } from "../utils/pricing.ts";
import type { BookResponse } from "../types/book.ts";
import { BookFormats } from "../models/BookFormat.ts";
import { useAudioPlayer } from "../hooks/useAudioPlayer.ts";

export function AddToCartBtn({
  book,
  className,
}: {
  book: BookCardItem;
  className?: string;
}) {
  const { add, items } = useCart();
  const selection = getDefaultCartSelection({
    ...book,
    price: book.price ?? null,
  });
  const canAdd =
    selection != null &&
    book.id != null &&
    remainingStock(items, String(book.id), selection) > 0;

  return (
    <button
      type="button"
      disabled={!canAdd}
      onClick={(e) => {
        e.preventDefault();
        e.stopPropagation();
        if (!canAdd || book.id == null) return;
        add(String(book.id), selection);
      }}
      aria-label={`Add ${book.title} to cart`}
      className={`btn px-2.5 py-1 text-xs font-semibold rounded-lg shadow-xs backdrop-blur-md transition-all active:scale-95 disabled:cursor-not-allowed disabled:opacity-40 ${
        canAdd
          ? "bg-white/95 hover:bg-white text-openbook-800 hover:text-openbook-900 border border-white/60 hover:border-white hover:shadow-md"
          : "bg-white/50 text-openbook-900/60 border border-white/30"
      } ${className ?? ""}`}
    >
      + Cart
    </button>
  );
}

export function ConsumeDigitalBookBtn({
  editionId,
  bookType,
  title,
  className,
}: {
  editionId: string | number;
  bookType?: string | null;
  title?: string;
  className?: string;
}) {
  const navigate = useNavigate();
  const { playAudiobook } = useAudioPlayer();
  const format = BookFormats.from(bookType);

  return (
    <button
      type="button"
      onClick={(e) => {
        e.preventDefault();
        e.stopPropagation();
        if (format.key === "AUDIOBOOK") {
          void playAudiobook(editionId);
        } else {
          navigate(format.getConsumptionRoute(editionId));
        }
      }}
      aria-label={
        title ? `${format.consumptionVerb} ${title}` : format.ownedButtonText
      }
      className={`btn px-2.5 py-1 text-xs font-semibold rounded-lg shadow-xs backdrop-blur-xs transition-all active:scale-95 ${
        format.key === "AUDIOBOOK"
          ? "bg-purple-700/95 hover:bg-purple-600 text-white border border-purple-400/40 hover:shadow-md"
          : "bg-openbook-600/95 hover:bg-openbook-500 text-white border border-openbook-400/40 hover:shadow-md"
      } ${className ?? ""}`}
    >
      {format.consumptionVerb}
    </button>
  );
}

export function ReadEbookBtn({
  editionId,
  title,
  className,
}: {
  editionId: string | number;
  title?: string;
  className?: string;
}) {
  return (
    <ConsumeDigitalBookBtn
      editionId={editionId}
      bookType="EBOOK"
      title={title}
      className={className}
    />
  );
}

export interface BookCardItem extends PriceableBook {
  price?: BookResponse["price"];
  availableCopies?: BookResponse["availableCopies"];
  id?: string | number | null;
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
  badgeSlot?: ReactNode;
  className?: string;
}

export function BookCard({
  book,
  minimal = false,
  actionBtn,
  badgeSlot,
  className,
}: BookCardProps) {
  const [imageError, setImageError] = useState(false);

  const authorsText = book.authors?.length
    ? book.authors.join(", ")
    : book.author || "";

  const cardContent = (
    <>
      {/* Background Image / Cover Art */}
      <div className="absolute inset-0 bg-paper-200">
        {book.coverImage && !imageError ? (
          <img
            src={book.coverImage}
            alt={book.title}
            className="h-full w-full object-cover transition-transform duration-500 ease-out group-hover:scale-105"
            onError={() => setImageError(true)}
          />
        ) : (
          <div className="flex h-full w-full flex-col items-center justify-center bg-gradient-to-br from-openbook-900 via-openbook-800 to-openbook-950 p-4 text-center">
            <div className="flex h-12 w-12 items-center justify-center rounded-xl border border-gold-400/30 bg-openbook-950/40 shadow-inner">
              <BookOpen className="h-6 w-6 text-gold-400/70" />
            </div>
            <p className="mt-3 line-clamp-3 font-serif text-xs font-bold text-paper-100">
              {book.title}
            </p>
          </div>
        )}

        {/* Tactile Book Spine depth on left edge */}
        <div
          aria-hidden="true"
          className="pointer-events-none absolute inset-y-0 left-0 w-3 bg-gradient-to-r from-black/35 via-black/15 to-transparent z-10"
        />

        {/* Subtle right page edge reflection */}
        <div
          aria-hidden="true"
          className="pointer-events-none absolute inset-y-0 right-0 w-px bg-white/20 z-10"
        />
      </div>

      {/* Top Badges (Format / Ownership / Condition) */}
      {badgeSlot && <div className="pointer-events-auto z-20">{badgeSlot}</div>}

      {/* Bottom Progressive Blur Overlay */}
      <div className="absolute inset-x-0 bottom-0 z-10 flex flex-col justify-end px-3 pb-3 pt-6 sm:px-3.5 sm:pb-3.5 sm:pt-8 transition-all duration-300 ease-out rounded-b-2xl">
        {/* Progressive Blur Layered Backdrop */}
        <div className="progressive-blur-container">
          <div className="progressive-blur-layer progressive-blur-1" />
          <div className="progressive-blur-layer progressive-blur-2" />
          <div className="progressive-blur-layer progressive-blur-3" />
          <div className="progressive-blur-layer progressive-blur-scrim" />
        </div>

        {/* Card Interactive Content */}
        <div className="relative z-10 flex flex-col">
          {/* Always Visible: Title */}
          <h3
            className="font-serif text-xs sm:text-sm font-bold text-white line-clamp-2 leading-snug drop-shadow-xs transition-colors group-hover:text-gold-100"
            title={book.title}
          >
            {book.title}
          </h3>

          {!minimal ? (
            <>
              {/* Reveal on Hover: Author */}
              {authorsText ? (
                <div className="grid grid-rows-[0fr] transition-[grid-template-rows] duration-300 ease-out group-hover:grid-rows-[1fr] group-focus-within:grid-rows-[1fr]">
                  <div className="overflow-hidden">
                    <p
                      className="mt-1 text-[11px] sm:text-xs text-paper-200/90 line-clamp-1 font-medium transition-opacity duration-300 delay-75 opacity-0 group-hover:opacity-100 group-focus-within:opacity-100"
                      title={authorsText}
                    >
                      {authorsText}
                    </p>
                  </div>
                </div>
              ) : null}

              {/* Bottom Bar: Action button + Hover-revealed Price & Rating */}
              <div
                className={`flex items-end justify-between gap-2 border-t border-white/0 group-hover:border-white/15 transition-colors duration-300 ${
                  actionBtn
                    ? "mt-2 pt-1.5"
                    : "group-hover:mt-2 group-hover:pt-1.5"
                }`}
              >
                {/* Reveal on Hover: Rating & Price */}
                <div className="min-w-0 flex-1 grid grid-rows-[0fr] transition-[grid-template-rows] duration-300 ease-out group-hover:grid-rows-[1fr] group-focus-within:grid-rows-[1fr]">
                  <div className="overflow-hidden">
                    <div className="flex flex-col gap-0.5 opacity-0 group-hover:opacity-100 group-focus-within:opacity-100 transition-opacity duration-300 delay-100">
                      <StarRating rating={book.rating ?? 5.0} size={11} />
                      <p className="font-['Times_New_Roman',serif] text-xs sm:text-sm font-bold text-white tabular-nums drop-shadow-xs">
                        {getBookPriceInfo(book).displayPrice}
                      </p>
                    </div>
                  </div>
                </div>

                {/* Always Visible: Action Button */}
                {actionBtn ? (
                  <div
                    className="shrink-0 transition-transform duration-200 hover:scale-[1.03] active:scale-[0.97]"
                    onClick={(e) => {
                      e.stopPropagation();
                    }}
                  >
                    {actionBtn}
                  </div>
                ) : null}
              </div>
            </>
          ) : actionBtn ? (
            /* Minimal mode with action button: static layout, no reveal animation */
            <div
              className="mt-2 flex justify-end shrink-0"
              onClick={(e) => {
                e.stopPropagation();
              }}
            >
              {actionBtn}
            </div>
          ) : null}
        </div>
      </div>
    </>
  );

  const cardClassName = `surface-card group relative block aspect-[2/3] aspect-book w-full overflow-hidden transition-all duration-300 hover:shadow-pop hover:border-openbook-400/60 hover:-translate-y-1 ${
    book.id ? "cursor-pointer" : ""
  } ${className ?? ""}`;

  if (book.id) {
    return (
      <Link
        to={`/gallery/view/${book.id}`}
        className={cardClassName}
        style={{ aspectRatio: "2/3" }}
      >
        {cardContent}
      </Link>
    );
  }

  return (
    <div className={cardClassName} style={{ aspectRatio: "2/3" }}>
      {cardContent}
    </div>
  );
}
