import { useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { StarRating } from "../components/StarRating";
import { Loading } from "../components/Loading";
import { getBookPriceInfo } from "../utils/pricing";
import {
  fetchBookById,
  fetchComments,
  postComment,
  deleteComment,
  type BookResponse,
} from "../api/books";
import { matchesSelection } from "../utils/cart";
import { groupAvailableCopies } from "../utils/copies";
import type { CartSelection } from "../context/cartContext";
import { useCart } from "../hooks/useCart";
import { useAuth } from "../hooks/useAuth";
import { BookCard } from "../components/BookCard";
import { ConfirmModal } from "../components/ConfirmModal";
import type { CommentResponse } from "../types/book";
import { Star, SquarePen, ChevronDown, Trash2 } from "lucide-react";
import { QuantitySelector } from "../components/QuantitySelector";

const RATING_LABELS: Record<number, string> = {
  1: "1 - Terrible",
  2: "2 - Poor",
  3: "3 - Average",
  4: "4 - Good",
  5: "5 - Excellent",
};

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
      <main className="mx-auto max-w-[1200px] px-6 py-10 sm:px-10 lg:px-16">
        <Link
          to="/gallery"
          className="text-sm font-semibold text-openbook-600 underline-offset-4 hover:underline"
        >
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
            <h1 className="font-sans text-3xl font-bold text-openbook-900">
              Book not found
            </h1>
            <p className="mt-4 text-openbook-600">
              Return to browse to find your next read.
            </p>
          </section>
        )}
      </main>
    </div>
  );
}

function BookDetails({ book }: { book: BookResponse }) {
  const { add, updateQuantity, remove, items } = useCart();
  const { user } = useAuth();

  const [activeTab, setActiveTab] = useState<"description" | "details">(
    "description",
  );

  const [comments, setComments] = useState<CommentResponse[]>(
    book.comments || [],
  );
  const [commentText, setCommentText] = useState("");
  const [commentRating, setCommentRating] = useState(5);
  const [submitting, setSubmitting] = useState(false);
  const [showReviewForm, setShowReviewForm] = useState(false);
  const [sortBy, setSortBy] = useState<"recent" | "highest" | "lowest">(
    "recent",
  );
  const [commentToDelete, setCommentToDelete] = useState<number | null>(null);
  const [deleting, setDeleting] = useState(false);

  useEffect(() => {
    if (!book.comments) {
      fetchComments(book.id).then(setComments).catch(console.error);
    }
  }, [book.id, book.comments]);

  const authorsText = book.authors?.length
    ? book.authors.join(", ")
    : "Unknown Author";

  // Buyable copies ordered: new books (low to high), then used books (low to high)
  const buyableGroups = groupAvailableCopies(book.availableCopies)
    .filter((g) => g.buyPrice != null)
    .sort((a, b) => {
      if (a.isNew !== b.isNew) {
        return a.isNew ? -1 : 1;
      }
      return (a.buyPrice ?? 0) - (b.buyPrice ?? 0);
    });

  const groupSelections = buyableGroups.map((group) => {
    const selection: CartSelection = {
      ...group,
      stock: group.amount,
      mode: "buy",
    };
    const buyItem = items.find(
      (item) =>
        matchesSelection(item, String(book.id), selection) &&
        item.selection?.mode === "buy",
    );
    const borrowItem = items.find(
      (item) =>
        matchesSelection(item, String(book.id), selection) &&
        item.selection?.mode === "borrow",
    );
    const borrowedQty = borrowItem?.quantity || 0;
    const buyQty = buyItem?.quantity || 0;
    const maxBuyableStock = Math.max(0, group.amount - borrowedQty);
    const remaining = Math.max(0, maxBuyableStock - buyQty);

    return {
      group,
      selection,
      buyItem,
      buyQty,
      maxBuyableStock,
      remaining,
    };
  });

  const otherBuyItems = items.filter(
    (item) =>
      item.bookId === String(book.id) &&
      item.selection?.mode !== "borrow" &&
      !groupSelections.some((g) => g.buyItem?.id === item.id),
  );
  const otherBuyQty = otherBuyItems.reduce(
    (sum, item) => sum + item.quantity,
    0,
  );

  const currentCartQuantity =
    groupSelections.reduce((sum, g) => sum + g.buyQty, 0) + otherBuyQty;
  const maxCartQuantity = groupSelections.reduce(
    (sum, g) => sum + g.maxBuyableStock,
    0,
  );

  // Lowest book in stock: new books (low to high), then used books (low to high)
  const inStockNewGroup = groupSelections.find(
    (g) => g.group.isNew && g.remaining > 0,
  );
  const inStockUsedGroup = groupSelections.find(
    (g) => !g.group.isNew && g.remaining > 0,
  );
  const inStockGroup = inStockNewGroup ?? inStockUsedGroup;
  const fallbackGroup = groupSelections[groupSelections.length - 1];
  const activeGroup = inStockGroup ?? fallbackGroup;

  const fallbackPriceInfo = getBookPriceInfo(book);
  const displayPrice =
    activeGroup?.group.buyPrice != null
      ? `$${activeGroup.group.buyPrice.toFixed(2)}`
      : fallbackPriceInfo.displayPrice;
  const isUsed = activeGroup
    ? !activeGroup.group.isNew
    : fallbackPriceInfo.isUsed;

  const handleQuantityChange = (newVal: number) => {
    if (newVal > currentCartQuantity) {
      let delta = newVal - currentCartQuantity;
      for (const item of groupSelections) {
        if (delta <= 0) break;
        if (item.remaining <= 0) continue;
        const toAdd = Math.min(delta, item.remaining);
        for (let i = 0; i < toAdd; i++) {
          add(String(book.id), item.selection);
        }
        delta -= toAdd;
      }
    } else if (newVal < currentCartQuantity) {
      let delta = currentCartQuantity - newVal;
      for (let i = groupSelections.length - 1; i >= 0; i--) {
        if (delta <= 0) break;
        const item = groupSelections[i];
        if (!item.buyItem || item.buyQty <= 0) continue;
        const toRemove = Math.min(delta, item.buyQty);
        if (toRemove >= item.buyQty) {
          remove(item.buyItem.id);
        } else {
          updateQuantity(item.buyItem.id, item.buyQty - toRemove);
        }
        delta -= toRemove;
      }
      if (delta > 0) {
        for (const item of otherBuyItems) {
          if (delta <= 0) break;
          const toRemove = Math.min(delta, item.quantity);
          if (toRemove >= item.quantity) {
            remove(item.id);
          } else {
            updateQuantity(item.id, item.quantity - toRemove);
          }
          delta -= toRemove;
        }
      }
    }
  };

  // Ratings distribution & summary calculations
  const totalReviews =
    comments.length > 0 ? comments.length : book.ratingNumber || 0;
  const averageRating =
    comments.length > 0
      ? (
          comments.reduce((sum, c) => sum + (c.rating || 0), 0) /
          comments.length
        ).toFixed(1)
      : book.rating != null
        ? Number(book.rating).toFixed(1)
        : "5.0";

  const ratingCounts: Record<number, number> = { 5: 0, 4: 0, 3: 0, 2: 0, 1: 0 };
  comments.forEach((c) => {
    const r = Math.min(5, Math.max(1, Math.round(c.rating || 5)));
    ratingCounts[r] = (ratingCounts[r] || 0) + 1;
  });

  const sortedComments = [...comments].sort((a, b) => {
    if (sortBy === "highest") return (b.rating || 0) - (a.rating || 0);
    if (sortBy === "lowest") return (a.rating || 0) - (b.rating || 0);
    const dateA = a.createdAt ? new Date(a.createdAt).getTime() : 0;
    const dateB = b.createdAt ? new Date(b.createdAt).getTime() : 0;
    if (dateA !== dateB) return dateB - dateA;
    return b.id - a.id;
  });

  const handleReviewSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!commentText.trim()) return;

    setSubmitting(true);
    try {
      await postComment(book.id, {
        rating: commentRating,
        text: commentText.trim(),
      });
      const updated = await fetchComments(book.id);
      setComments(updated);
      setCommentText("");
      setCommentRating(5);
      setShowReviewForm(false);
    } catch (err) {
      console.error("Failed to post comment:", err);
    } finally {
      setSubmitting(false);
    }
  };

  const handleDeleteComment = async () => {
    if (!commentToDelete) return;

    setDeleting(true);
    try {
      await deleteComment(book.id, commentToDelete);
      const updated = await fetchComments(book.id);
      setComments(updated);
      setCommentToDelete(null);
    } catch (err) {
      console.error("Failed to delete comment:", err);
    } finally {
      setDeleting(false);
    }
  };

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
              <p className="font-sans text-2xl font-bold leading-tight text-white">
                {book.title}
              </p>
              <p className="mt-3 text-sm text-white/85">{authorsText}</p>
            </div>
          )}
        </div>

        {/* Book Info */}
        <div className="flex flex-col h-full">
          <div>
            {book.bookType && (
              <p className="text-xs font-bold tracking-widest text-openbook-500 uppercase">
                {book.bookType}
              </p>
            )}
            <h1 className="mt-2 font-sans text-3xl sm:text-4xl font-bold text-openbook-900 leading-tight">
              {book.title}
            </h1>
            <p className="mt-3 text-base text-openbook-600">
              by{" "}
              <span className="font-semibold text-openbook-800">
                {authorsText}
              </span>
            </p>

            <div className="mt-4 flex flex-wrap items-center gap-2">
              <StarRating rating={Number(averageRating)} size={18} />
              <span className="text-xs text-openbook-500">
                ({totalReviews} {totalReviews === 1 ? "review" : "reviews"})
              </span>
            </div>
          </div>

          <div className="mt-auto pt-8">
            <div className="flex flex-wrap items-baseline gap-2.5">
              <p className="font-sans text-3xl font-bold text-openbook-900">
                {displayPrice}
              </p>
              {isUsed && (
                <span className="rounded-md bg-amber-100 px-2.5 py-1 text-xs font-semibold uppercase tracking-wide text-amber-800">
                  Used
                </span>
              )}
              {book.bookType?.toUpperCase() !== "EBOOK" && <Link
                to={`/gallery/view/${book.id}/prices`}
                className="text-sm font-semibold text-openbook-600 underline underline-offset-4 hover:text-openbook-800"
              >
                View more prices
              </Link>}
            </div>
            {book.bookType?.toUpperCase() === "EBOOK" ? (
              <div className="mt-5 rounded-xl border border-openbook-line bg-openbook-50 p-4 text-sm text-openbook-800">
                {book.price != null && <p>Buy: ${Number(book.price).toFixed(2)}</p>}
                <p className="mt-2">eBook checkout and access will be available after the order module is connected.</p>
              </div>
            ) : <div className="mt-5 flex flex-wrap items-center gap-4">
              <QuantitySelector
                quantity={currentCartQuantity}
                setQuantity={handleQuantityChange}
                maxQuantity={maxCartQuantity}
                addText={
                  maxCartQuantity === 0
                    ? "Out of stock"
                    : "Add to shopping cart"
                }
                className="w-50"
              />
              <Link
                to="/shopping-cart"
                className="font-semibold text-openbook-600 underline underline-offset-4 text-sm"
              >
                View cart
              </Link>
            </div>}
          </div>
        </div>
      </section>

      <section className="mt-14">
        <div className="border-b border-openbook-line">
          <nav className="-mb-px flex space-x-8" aria-label="Tabs">
            <button
              onClick={() => setActiveTab("description")}
              className={`whitespace-nowrap border-b-2 py-4 px-1 text-sm font-semibold transition-colors cursor-pointer ${
                activeTab === "description"
                  ? "border-openbook-900 text-openbook-900"
                  : "border-transparent text-openbook-500 hover:border-openbook-300 hover:text-openbook-700"
              }`}
            >
              Description
            </button>
            <button
              onClick={() => setActiveTab("details")}
              className={`whitespace-nowrap border-b-2 py-4 px-1 text-sm font-semibold transition-colors cursor-pointer ${
                activeTab === "details"
                  ? "border-openbook-900 text-openbook-900"
                  : "border-transparent text-openbook-500 hover:border-openbook-300 hover:text-openbook-700"
              }`}
            >
              Product Details
            </button>
          </nav>
        </div>

        <div className="mt-6">
          {activeTab === "description" && (
            <p className="leading-relaxed text-openbook-800 whitespace-pre-line text-sm sm:text-base">
              {book.description ||
                "No synopsis available for this catalogue edition."}
            </p>
          )}
          {activeTab === "details" && (
            <ul className="flex flex-col gap-1.5 text-base text-openbook-900">
              <BookDetailsRow attr="ISBN" value={book.isbn13} />
              <BookDetailsRow attr="ISBN-10" value={book.isbn10} />
              <BookDetailsRow attr="Format" value={book.bookType} />
              <BookDetailsRow attr="Number of Pages" value={book.pageNumber} />
              <BookDetailsRow attr="Publisher" value={book.publisher} />
              <BookDetailsRow
                attr="Publication Date"
                value={new Date(book.publishDate || "").toLocaleDateString(
                  undefined,
                  { year: "numeric", month: "long", day: "numeric" },
                )}
              />
              <BookDetailsRow
                attr="Added to Catalogue"
                value={new Date(book.createdAt).toLocaleDateString(undefined, {
                  year: "numeric",
                  month: "long",
                  day: "numeric",
                })}
              />
            </ul>
          )}
        </div>
      </section>

      <section
        className="mt-14 border-t border-openbook-line pt-8"
        aria-labelledby="recommended-heading"
      >
        <h2
          id="recommended-heading"
          className="font-sans text-2xl font-bold text-openbook-900"
        >
          Also for you
        </h2>
        <div className="mt-6 grid grid-cols-2 sm:grid-cols-3 md:grid-cols-5 gap-4 md:gap-6">
          {(book.recommendations || []).map((b) => (
            <div key={b.id} className="w-full">
              <BookCard book={b} minimal />
            </div>
          ))}
        </div>
      </section>

      {/* Customer Reviews Section */}
      <section
        className="mt-14 border-t border-neutral-100 pt-8"
        aria-label="Customer Reviews"
      >
        {/* Rating Breakdown & Write Review Button Bar */}
        <div className="rounded-xl border border-neutral-100 bg-[#fafafa]/80 p-6 sm:p-8">
          <div className="flex flex-col gap-6 md:flex-row md:items-center md:justify-between">
            {/* Left: Overall score & stars */}
            <div className="flex flex-col gap-1">
              <div className="flex items-center gap-3">
                <span className="text-4xl sm:text-5xl font-bold tracking-tight text-neutral-900">
                  {averageRating}
                </span>
                <StarRating rating={Number(averageRating)} size={20} />
              </div>
              <span className="text-xs sm:text-sm text-neutral-500 font-normal">
                Based on {totalReviews}{" "}
                {totalReviews === 1 ? "Review" : "Reviews"}
              </span>
            </div>

            {/* Center: Rating Distribution bars */}
            <div className="flex flex-col gap-1.5 min-w-[240px]">
              {[5, 4, 3, 2, 1].map((stars) => {
                const count = ratingCounts[stars] || 0;
                const pct = totalReviews > 0 ? (count / totalReviews) * 100 : 0;
                return (
                  <div key={stars} className="flex items-center gap-3 text-xs">
                    {/* 5 mini grey stars */}
                    <DistributionStars count={stars} />

                    {/* Bar track and fill */}
                    <div className="h-2.5 w-32 sm:w-44 bg-neutral-200/70 rounded-xs overflow-hidden">
                      <div
                        className="h-full bg-amber-400 transition-all duration-300"
                        style={{ width: `${pct}%` }}
                      />
                    </div>

                    {/* Count */}
                    <span className="text-neutral-500 text-[11px] min-w-[24px]">
                      ({count})
                    </span>
                  </div>
                );
              })}
            </div>

            {/* Right: Write a Review button */}
            <div className="flex items-center self-start md:self-auto">
              <button
                type="button"
                onClick={() => setShowReviewForm((prev) => !prev)}
                className="flex items-center gap-2 rounded-lg bg-[#008a3c] px-5 py-2.5 text-sm font-semibold text-white shadow-xs hover:bg-[#007332] transition-colors cursor-pointer"
              >
                <SquarePen className="h-4 w-4" />
                <span>
                  {showReviewForm ? "Close Review" : "Write a Review"}
                </span>
              </button>
            </div>
          </div>

          {/* Smooth Slide-out Review Form */}
          <div
            className={`grid transition-[grid-template-rows,opacity] duration-300 ease-in-out ${
              showReviewForm
                ? "grid-rows-[1fr] opacity-100 mt-6 pt-6 border-t border-neutral-200/80"
                : "grid-rows-[0fr] opacity-0 mt-0 pointer-events-none"
            }`}
          >
            <div className="overflow-hidden">
              {user ? (
                <form
                  onSubmit={handleReviewSubmit}
                  className="flex flex-col gap-4"
                >
                  <h3 className="font-bold text-neutral-900 text-base">
                    Write a Review
                  </h3>

                  {/* Interactive Star Rating */}
                  <div>
                    <label className="block text-xs font-semibold text-neutral-600 uppercase tracking-wider mb-1.5">
                      Rating
                    </label>
                    <div className="flex items-center gap-2">
                      <div className="flex items-center gap-1">
                        {[1, 2, 3, 4, 5].map((star) => (
                          <button
                            type="button"
                            key={star}
                            onClick={() => setCommentRating(star)}
                            className="cursor-pointer p-0.5 transition-transform hover:scale-110 active:scale-95"
                            aria-label={`Rate ${star} stars`}
                          >
                            <Star
                              className={`h-6 w-6 ${
                                star <= commentRating
                                  ? "fill-amber-400 text-amber-400"
                                  : "fill-transparent text-neutral-300 stroke-[1.5]"
                              }`}
                            />
                          </button>
                        ))}
                      </div>
                      <span className="text-xs font-medium text-neutral-500 ml-2">
                        {RATING_LABELS[commentRating]}
                      </span>
                    </div>
                  </div>

                  {/* Review Textarea */}
                  <div>
                    <label className="block text-xs font-semibold text-neutral-600 uppercase tracking-wider mb-1.5">
                      Review Content
                    </label>
                    <textarea
                      rows={4}
                      value={commentText}
                      onChange={(e) => setCommentText(e.target.value)}
                      placeholder="Share your thoughts about this book..."
                      required
                      className="w-full rounded-lg border border-neutral-200 bg-white p-3 text-sm focus:border-[#008a3c] focus:outline-none focus:ring-1 focus:ring-[#008a3c]"
                    />
                  </div>

                  <div className="flex items-center justify-end gap-3 pt-2">
                    <button
                      type="button"
                      onClick={() => setShowReviewForm(false)}
                      className="cursor-pointer rounded-lg border border-neutral-300 px-4 py-2 text-sm font-semibold text-neutral-700 hover:bg-neutral-50 transition-colors"
                    >
                      Cancel
                    </button>
                    <button
                      type="submit"
                      disabled={submitting || !commentText.trim()}
                      className="cursor-pointer rounded-lg bg-[#008a3c] px-5 py-2 text-sm font-semibold text-white hover:bg-[#007332] disabled:opacity-50 transition-colors shadow-xs"
                    >
                      {submitting ? "Submitting..." : "Submit Review"}
                    </button>
                  </div>
                </form>
              ) : (
                <div className="rounded-lg border border-neutral-200 bg-white p-5 text-center">
                  <p className="text-sm font-medium text-neutral-700">
                    Please sign in to share your review.
                  </p>
                  <Link
                    to="/signin"
                    className="mt-3 inline-block rounded-lg bg-[#008a3c] px-5 py-2 text-sm font-semibold text-white hover:bg-[#007332] transition-colors"
                  >
                    Sign In
                  </Link>
                </div>
              )}
            </div>
          </div>
        </div>

        {/* Tab & Filter Bar */}
        <div className="mt-10 flex items-center justify-between border-b border-neutral-200">
          <div className="flex items-center gap-2 border-b-2 border-neutral-900 pb-2.5 -mb-[1px]">
            <span className="text-base font-bold text-neutral-900">
              Reviews
            </span>
            <span className="rounded bg-neutral-100 px-2 py-0.5 text-xs font-semibold text-neutral-700">
              {comments.length}
            </span>
          </div>
          <div className="relative pb-2">
            <div className="flex items-center gap-1 rounded-md border border-neutral-200 bg-white px-3 py-1.5 shadow-2xs hover:border-neutral-300">
              <select
                value={sortBy}
                onChange={(e) =>
                  setSortBy(e.target.value as "recent" | "highest" | "lowest")
                }
                className="cursor-pointer bg-transparent text-xs font-medium text-neutral-700 focus:outline-none pr-4"
              >
                <option value="recent">Most Recent</option>
                <option value="highest">Highest Rating</option>
                <option value="lowest">Lowest Rating</option>
              </select>
              <ChevronDown className="pointer-events-none -ml-3 h-3.5 w-3.5 text-neutral-500" />
            </div>
          </div>
        </div>

        {/* Reviews List */}
        <div className="mt-4 flex flex-col">
          {sortedComments.length === 0 ? (
            <div className="py-12 text-center text-sm text-neutral-500">
              No reviews yet. Be the first to review this book!
            </div>
          ) : (
            sortedComments.map((comment) => {
              const initial = (comment.userName || "U")
                .trim()
                .charAt(0)
                .toUpperCase();
              const formattedDate = comment.createdAt
                ? new Date(comment.createdAt).toLocaleDateString("en-GB")
                : "";
              const isOwnComment = Boolean(
                user &&
                ((comment.userId != null && comment.userId === user.id) ||
                  (user.username && comment.userName === user.username)),
              );

              return (
                <article
                  key={comment.id}
                  className="border-b border-neutral-100 py-6 last:border-b-0"
                >
                  <div className="flex items-center justify-between gap-4">
                    <div className="flex items-center gap-3">
                      <div className="flex h-9 w-9 items-center justify-center rounded-full bg-neutral-100 text-sm font-medium text-neutral-600">
                        {initial}
                      </div>
                      <span className="font-semibold text-sm text-neutral-900">
                        {comment.userName || "Anonymous"}
                      </span>
                    </div>
                    <span className="text-xs text-neutral-400 font-normal">
                      {formattedDate}
                    </span>
                  </div>

                  <div className="mt-2.5">
                    <StarRating rating={comment.rating} size={16} />
                  </div>

                  <div className="mt-3 text-sm text-neutral-800 leading-relaxed whitespace-pre-line">
                    {comment.text}
                  </div>

                  {isOwnComment && (
                    <div className="mt-3 flex justify-end">
                      <button
                        type="button"
                        onClick={() => setCommentToDelete(comment.id)}
                        className="inline-flex items-center gap-1.5 rounded px-2.5 py-1 text-xs font-medium text-neutral-400 hover:text-red-600 hover:bg-red-50/60 transition-colors cursor-pointer"
                        title="Delete your review"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                        <span>Delete</span>
                      </button>
                    </div>
                  )}
                </article>
              );
            })
          )}
        </div>
      </section>

      <ConfirmModal
        isOpen={commentToDelete !== null}
        title="Delete Review"
        message="Are you sure you want to delete this review? This action cannot be undone."
        confirmText="Delete"
        cancelText="Cancel"
        isDestructive={true}
        isLoading={deleting}
        onConfirm={handleDeleteComment}
        onClose={() => setCommentToDelete(null)}
      />
    </>
  );
}

function DistributionStars({ count }: { count: number }) {
  return (
    <div className="flex items-center gap-0.5 w-[68px]">
      {[1, 2, 3, 4, 5].map((i) => (
        <Star
          key={i}
          className={`h-3 w-3 ${
            i <= count
              ? "fill-neutral-500 text-neutral-500"
              : "fill-transparent text-neutral-300 stroke-[1.5]"
          }`}
        />
      ))}
    </div>
  );
}

function BookDetailsRow({
  attr,
  value,
}: {
  attr: string;
  value: string | number | null;
}) {
  return (
    value !== null &&
    value !== undefined && (
      <li>
        <span className="font-bold">{attr}:</span> {value}
      </li>
    )
  );
}
