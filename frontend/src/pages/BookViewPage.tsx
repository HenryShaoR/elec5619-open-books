import { useCallback, useEffect, useRef, useState } from "react";
import { Link, Navigate, useParams, useNavigate } from "react-router-dom";
import ReactMarkdown from "react-markdown";
import remarkGfm from "remark-gfm";
import { StarRating } from "../components/StarRating";
import { getBookPriceInfo } from "../utils/pricing";
import {
  fetchBookById,
  fetchBookComments,
  postComment,
  deleteComment,
  type BookResponse,
} from "../api/books";
import { matchesSelection, getDefaultCartSelection } from "../utils/cart";
import { groupAvailableCopies } from "../utils/copies";
import type { CartSelection } from "../context/cartContext";
import { useCart } from "../hooks/useCart";
import { useAuth } from "../hooks/useAuth";
import { AddToCartBtn, BookCard } from "../components/BookCard";
import { ConfirmModal } from "../components/ConfirmModal";
import { formatBookTag, type CommentResponse } from "../types/book";
import { checkDigitalBookEntitlement } from "../api/digitalBooks.ts";
import { useAudioPlayer } from "../hooks/useAudioPlayer";
import { BookFormats } from "../models/BookFormat.ts";
import {
  Star,
  SquarePen,
  Trash2,
  BookX,
  MessageSquare,
  ArrowRight,
  User,
} from "lucide-react";
import { QuantitySelector } from "../components/QuantitySelector";
import { BackButton } from "../components/BackButton.tsx";
import DropDownList from "../components/DropDownList.tsx";
import TabSelector from "../components/TabSelector.tsx";

const RATING_LABELS: Record<number, string> = {
  1: "1 - Terrible",
  2: "2 - Poor",
  3: "3 - Average",
  4: "4 - Good",
  5: "5 - Excellent",
};

export default function BookViewPage() {
  const { user } = useAuth();
  const { id } = useParams<{ id: string }>();
  const [prevId, setPrevId] = useState(id);
  const [book, setBook] = useState<BookResponse | null>(null);
  const [loading, setLoading] = useState(Boolean(id));

  if (id !== prevId) {
    setPrevId(id);
    setLoading(Boolean(id));
  }

  useEffect(() => {
    if (!id || user?.role === "ADMIN") return;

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
  }, [id, user?.role]);

  if (user?.role === "ADMIN") {
    return <Navigate to="/admin" replace />;
  }

  return (
    <div className="min-h-screen">
      <main className="mx-auto max-w-300 px-6 py-10 sm:px-10 lg:px-16">
        <BackButton />

        {loading ? (
          <BookDetailsSkeleton />
        ) : book ? (
          <BookDetails key={book.id} book={book} />
        ) : (
          <section className="mx-auto flex max-w-md flex-col items-center py-24 text-center">
            <div className="flex h-20 w-20 items-center justify-center rounded-full bg-openbook-100 shadow-inset-line">
              <BookX aria-hidden="true" className="h-9 w-9 text-openbook-600" />
            </div>
            <h1 className="mt-6 font-serif text-3xl font-bold text-openbook-900">
              Book not found
            </h1>
            <p className="mt-3 text-openbook-600">
              Return to browse to find your next read.
            </p>
          </section>
        )}
      </main>
    </div>
  );
}

function BookDetailsSkeleton() {
  return (
    <div role="status" aria-live="polite">
      <span className="sr-only">Loading book details…</span>
      <div
        aria-hidden="true"
        className="mt-4 grid gap-10 md:grid-cols-[minmax(0,320px)_minmax(0,1fr)] md:gap-14"
      >
        <div className="skeleton aspect-2/3 w-full max-w-80 justify-self-center rounded-2xl" />
        <div className="flex flex-col">
          <div className="skeleton h-3 w-20" />
          <div className="skeleton mt-4 h-9 w-4/5" />
          <div className="skeleton mt-3 h-9 w-3/5" />
          <div className="skeleton mt-5 h-4 w-48" />
          <div className="skeleton mt-5 h-4 w-36" />
          <div className="mt-auto pt-10">
            <div className="skeleton h-9 w-32" />
            <div className="skeleton mt-5 h-11 w-52 rounded-xl" />
          </div>
        </div>
      </div>
      <div aria-hidden="true" className="mt-14 space-y-3">
        <div className="skeleton h-5 w-56" />
        <div className="skeleton mt-6 h-4 w-full" />
        <div className="skeleton h-4 w-11/12" />
        <div className="skeleton h-4 w-4/5" />
      </div>
    </div>
  );
}

function BookDetails({ book }: { book: BookResponse }) {
  type SortOption = "recent" | "highest" | "lowest";
  const navigate = useNavigate();
  const { add, updateQuantity, remove, items } = useCart();
  const { user } = useAuth();
  const { playAudiobook } = useAudioPlayer();
  const bookFormat = BookFormats.from(book.bookType);

  const [activeTab, setActiveTab] = useState<"description" | "details">(
    "description",
  );

  const COMMENTS_PAGE_SIZE = 50;

  const initialComments = Array.isArray(book.comments)
    ? book.comments
    : (book.comments?.content ?? []);
  const initialHasMore = Array.isArray(book.comments)
    ? false
    : (book.comments?.hasMore ?? initialComments.length >= COMMENTS_PAGE_SIZE);
  const initialTotal = Array.isArray(book.comments)
    ? initialComments.length
    : (book.comments?.totalElements ?? book.ratingNumber ?? 0);

  const [comments, setComments] = useState<CommentResponse[]>(initialComments);
  const [commentsPage, setCommentsPage] = useState<number>(0);
  const [hasMoreComments, setHasMoreComments] =
    useState<boolean>(initialHasMore);
  const [totalComments, setTotalComments] = useState<number>(initialTotal);
  const [loadingComments, setLoadingComments] = useState(!book.comments);
  const [loadingMore, setLoadingMore] = useState(false);

  const [commentText, setCommentText] = useState("");
  const [commentRating, setCommentRating] = useState(5);
  const [submitting, setSubmitting] = useState(false);
  const [showReviewForm, setShowReviewForm] = useState(false);
  const [sortBy, setSortBy] = useState<SortOption>("recent");
  const [commentToDelete, setCommentToDelete] = useState<number | null>(null);
  const [deleting, setDeleting] = useState(false);
  const [isOwned, setIsOwned] = useState(false);
  const [reviewError, setReviewError] = useState<string | null>(null);

  const sentinelRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    let active = true;
    if (bookFormat.isDigital && user) {
      checkDigitalBookEntitlement(book.id).then((res) => {
        if (active) setIsOwned(res.owned);
      });
    } else {
      Promise.resolve().then(() => {
        if (active) setIsOwned(false);
      });
    }
    return () => {
      active = false;
    };
  }, [book.id, bookFormat.isDigital, user]);

  useEffect(() => {
    if (!book.comments) {
      let active = true;
      fetchBookComments(book.id, 0, COMMENTS_PAGE_SIZE, sortBy)
        .then((data) => {
          if (active) {
            setComments(data.content);
            setCommentsPage(0);
            setHasMoreComments(data.hasMore ?? false);
            setTotalComments(data.totalElements);
          }
        })
        .catch(console.error)
        .finally(() => {
          if (active) {
            setLoadingComments(false);
          }
        });

      return () => {
        active = false;
      };
    }
  }, [book.id, book.comments, sortBy]);

  const loadMoreComments = useCallback(async () => {
    if (loadingMore || !hasMoreComments) return;
    setLoadingMore(true);
    try {
      const nextPage = commentsPage + 1;
      const data = await fetchBookComments(
        book.id,
        nextPage,
        COMMENTS_PAGE_SIZE,
        sortBy,
      );
      setComments((prev) => [...prev, ...data.content]);
      setCommentsPage(data.page);
      setHasMoreComments(data.hasMore ?? false);
      setTotalComments(data.totalElements);
    } catch (err) {
      console.error("Failed to load more comments:", err);
    } finally {
      setLoadingMore(false);
    }
  }, [book.id, commentsPage, hasMoreComments, loadingMore, sortBy]);

  useEffect(() => {
    const sentinel = sentinelRef.current;
    if (!sentinel) return;

    const observer = new IntersectionObserver(
      (entries) => {
        const [entry] = entries;
        if (
          entry.isIntersecting &&
          hasMoreComments &&
          !loadingMore &&
          !loadingComments
        ) {
          loadMoreComments();
        }
      },
      { rootMargin: "300px" },
    );

    observer.observe(sentinel);
    return () => observer.disconnect();
  }, [hasMoreComments, loadingMore, loadingComments, loadMoreComments]);

  const handleSortChange = async (newSort: SortOption) => {
    setSortBy(newSort);
    setLoadingComments(true);
    try {
      const data = await fetchBookComments(
        book.id,
        0,
        COMMENTS_PAGE_SIZE,
        newSort,
      );
      setComments(data.content);
      setCommentsPage(0);
      setHasMoreComments(data.hasMore ?? false);
      setTotalComments(data.totalElements);
    } catch (err) {
      console.error("Failed to change comments sort:", err);
    } finally {
      setLoadingComments(false);
    }
  };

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
    totalComments > 0 ? totalComments : book.ratingNumber || 0;
  const averageRating =
    book.rating != null
      ? Number(book.rating).toFixed(1)
      : comments.length > 0
        ? (
            comments.reduce((sum, c) => sum + (c.rating || 0), 0) /
            comments.length
          ).toFixed(1)
        : "5.0";

  const ratingCounts: Record<number, number> = { 5: 0, 4: 0, 3: 0, 2: 0, 1: 0 };
  comments.forEach((c) => {
    const r = Math.min(5, Math.max(1, Math.round(c.rating || 5)));
    ratingCounts[r] = (ratingCounts[r] || 0) + 1;
  });

  const handleReviewSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!commentText.trim()) return;

    setSubmitting(true);
    setReviewError(null);
    try {
      await postComment(book.id, {
        rating: commentRating,
        text: commentText.trim(),
      });
      const data = await fetchBookComments(
        book.id,
        0,
        COMMENTS_PAGE_SIZE,
        sortBy,
      );
      setComments(data.content);
      setCommentsPage(0);
      setHasMoreComments(data.hasMore ?? false);
      setTotalComments(data.totalElements);
      setCommentText("");
      setCommentRating(5);
      setShowReviewForm(false);
    } catch (err) {
      console.error("Failed to post comment:", err);
      setReviewError(
        err instanceof Error
          ? err.message
          : "Failed to post review. You can only review books you have purchased or borrowed.",
      );
    } finally {
      setSubmitting(false);
    }
  };

  const handleDeleteComment = async () => {
    if (!commentToDelete) return;

    setDeleting(true);
    try {
      await deleteComment(book.id, commentToDelete);
      const data = await fetchBookComments(
        book.id,
        0,
        COMMENTS_PAGE_SIZE,
        sortBy,
      );
      setComments(data.content);
      setCommentsPage(0);
      setHasMoreComments(data.hasMore ?? false);
      setTotalComments(data.totalElements);
      setCommentToDelete(null);
    } catch (err) {
      console.error("Failed to delete comment:", err);
    } finally {
      setDeleting(false);
    }
  };

  return (
    <div>
      <section className="mt-4 grid gap-10 md:grid-cols-[minmax(0,320px)_minmax(0,1fr)] md:gap-14">
        {/* Book Jacket / Cover */}
        <div className="self-start justify-self-center w-full max-w-80">
          {book.coverImage ? (
            <div className="group relative overflow-hidden rounded-2xl border border-openbook-line bg-paper-100 shadow-pop">
              <img
                src={book.coverImage}
                alt={`${book.title} book cover`}
                className="aspect-2/3 w-full object-cover"
                onError={(e) => {
                  (e.currentTarget as HTMLElement).style.display = "none";
                }}
              />
              {book.bookType && (
                <span
                  className={`chip absolute top-3 left-3 tracking-wider uppercase text-[10px] ${bookFormat.badgeClass}`}
                >
                  {bookFormat.label}
                </span>
              )}
            </div>
          ) : (
            <div className="relative flex aspect-2/3 w-full flex-col justify-end overflow-hidden rounded-2xl bg-gradient-to-br from-openbook-700 via-openbook-800 to-openbook-950 p-8 text-white shadow-pop">
              <div
                aria-hidden="true"
                className="absolute inset-y-0 left-0 w-3 bg-gradient-to-r from-black/25 to-transparent"
              />
              {book.bookType && (
                <span
                  className={`mb-3 self-start rounded-full px-2.5 py-1 text-[11px] font-bold tracking-wider uppercase backdrop-blur-sm ${bookFormat.badgeClass}`}
                >
                  {bookFormat.label}
                </span>
              )}
              <p className="font-serif text-2xl font-bold leading-tight text-white">
                {book.title}
              </p>
              <p className="mt-3 text-sm text-white/80">{authorsText}</p>
            </div>
          )}
        </div>

        {/* Book Info */}
        <div className="flex flex-col h-full">
          <div>
            {book.bookType && <p className="eyebrow">{bookFormat.label}</p>}
            <h1 className="mt-2 font-serif text-3xl sm:text-4xl lg:text-[2.75rem] font-bold text-openbook-900 leading-tight text-balance">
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

            {book.tags && book.tags.length > 0 && (
              <div className="mt-3.5 flex flex-wrap items-center gap-1.5">
                {book.tags.map((tag) => (
                  <span
                    key={tag}
                    className="chip bg-openbook-100 text-openbook-800 text-xs font-medium px-2.5 py-0.5 rounded-full"
                  >
                    {formatBookTag(tag)}
                  </span>
                ))}
              </div>
            )}
          </div>

          <div className="mt-auto pt-8">
            <div className="surface-card p-5 sm:p-6">
              <div className="flex flex-wrap items-baseline gap-2.5">
                <p className="font-serif text-3xl sm:text-4xl font-bold text-openbook-900">
                  {displayPrice}
                </p>
                {isUsed && (
                  <span className="chip bg-gold-100 uppercase text-gold-600">
                    Pre-Owned
                  </span>
                )}
                {!bookFormat.isDigital && (
                  <Link
                    to={`/gallery/view/${book.id}/prices`}
                    className="group ml-auto inline-flex items-center gap-1 text-sm font-semibold text-openbook-600 transition-colors hover:text-openbook-800"
                  >
                    <span className="underline decoration-openbook-300 underline-offset-4 transition-colors group-hover:decoration-openbook-600">
                      View more prices
                    </span>
                    <ArrowRight
                      aria-hidden="true"
                      className="h-3.5 w-3.5 transition-transform group-hover:translate-x-0.5"
                    />
                  </Link>
                )}
              </div>
              {bookFormat.isDigital ? (
                isOwned ? (
                  bookFormat.key === "AUDIOBOOK" ? (
                    <button
                      type="button"
                      onClick={() => void playAudiobook(book.id, book)}
                      className="btn mt-5 px-4 py-2 text-md font-semibold bg-purple-700 hover:bg-purple-800 text-white shadow-xs"
                    >
                      {bookFormat.ownedButtonText}
                    </button>
                  ) : (
                    <Link
                      to={bookFormat.getConsumptionRoute(book.id)}
                      className="btn btn-primary mt-5 px-4 py-2 text-md font-semibold"
                    >
                      {bookFormat.ownedButtonText}
                    </Link>
                  )
                ) : (
                  <div className="mt-5 flex flex-wrap items-center gap-4">
                    {items.some(
                      (item) => String(item.bookId) === String(book.id),
                    ) ? (
                      <div className="flex items-center gap-3">
                        <span className="chip bg-paper-100 text-openbook-800 border border-openbook-line">
                          1 in cart ({bookFormat.label})
                        </span>
                        <button
                          type="button"
                          onClick={() => {
                            const cartItem = items.find(
                              (item) => String(item.bookId) === String(book.id),
                            );
                            if (cartItem) remove(cartItem.id);
                          }}
                          className="text-xs font-semibold text-red-600 hover:text-red-700 underline"
                        >
                          Remove
                        </button>
                      </div>
                    ) : (
                      <button
                        type="button"
                        onClick={() => {
                          const selection = getDefaultCartSelection(book);
                          if (selection) add(String(book.id), selection);
                        }}
                        disabled={book.price == null}
                        className="btn btn-primary px-6 py-2.5 text-sm font-semibold"
                      >
                        {book.price == null
                          ? "Unavailable"
                          : "Add to shopping cart"}
                      </button>
                    )}
                  </div>
                )
              ) : (
                <div className="mt-5 flex flex-wrap items-center gap-4">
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
                </div>
              )}
            </div>
          </div>
        </div>
      </section>

      <section className="mt-16">
        <TabSelector<"description" | "details">
          variant="full"
          options={[
            { value: "description", label: "Description" },
            { value: "details", label: "Product Details" },
          ]}
          value={activeTab}
          setValue={setActiveTab}
        />

        <div className="mt-6">
          {activeTab === "description" && (
            <div
              key="description"
              className="max-w-3xl leading-relaxed text-openbook-800 text-sm sm:text-base prose prose-sm sm:prose-base prose-neutral max-w-none [&>p]:mb-3 [&>p:last-child]:mb-0 [&>ul]:list-disc [&>ul]:pl-5 [&>ol]:list-decimal [&>ol]:pl-5 [&>li]:my-1 [&_a]:text-openbook-600 [&_a]:underline"
            >
              {book.description ? (
                <ReactMarkdown remarkPlugins={[remarkGfm]}>
                  {book.description}
                </ReactMarkdown>
              ) : (
                <p className="italic text-openbook-500">
                  No synopsis available for this book.
                </p>
              )}
            </div>
          )}
          {activeTab === "details" && (
            <ul
              key="details"
              className="surface-card grid gap-x-8 divide-y divide-openbook-line/70 px-5 py-1 text-sm text-openbook-900 sm:text-base"
            >
              <BookDetailsRow attr="ISBN" value={book.isbn13} />
              <BookDetailsRow attr="Format" value={bookFormat.label} />
              <BookDetailsRow
                attr={bookFormat.lengthLabel}
                value={bookFormat.formatLength(book.pageNumber)}
              />
              <BookDetailsRow attr="Publisher" value={book.publisher} />
              <BookDetailsRow
                attr="Publication Date"
                value={new Date(book.publishDate || "").toLocaleDateString(
                  undefined,
                  { year: "numeric", month: "long", day: "numeric" },
                )}
              />
              <BookDetailsRow
                attr="Date Added"
                value={new Date(book.createdAt).toLocaleDateString(undefined, {
                  year: "numeric",
                  month: "long",
                  day: "numeric",
                })}
              />
              {book.tags && book.tags.length > 0 && (
                <BookDetailsRow
                  attr="Tags"
                  value={book.tags.map(formatBookTag).join(", ")}
                />
              )}
            </ul>
          )}
        </div>
      </section>

      <section
        className="mt-16 border-t border-openbook-line pt-10"
        aria-labelledby="recommended-heading"
      >
        <p className="eyebrow">Recommended</p>
        <h2
          id="recommended-heading"
          className="mt-1 font-serif text-2xl sm:text-3xl font-bold text-openbook-900"
        >
          Also for you
        </h2>
        <div className="mt-6 grid grid-cols-2 sm:grid-cols-3 md:grid-cols-5 gap-4 md:gap-6">
          {(book.recommendations || []).map((b) => (
            <div key={b.id} className="w-full">
              <BookCard book={b} actionBtn={<AddToCartBtn book={b} />} />
            </div>
          ))}
        </div>
      </section>

      {/* Customer Reviews Section */}
      <section
        className="mt-16 border-t border-openbook-line pt-10"
        aria-label="Customer Reviews"
      >
        {/* Rating Breakdown & Write Review Button Bar */}
        <div className="surface-card bg-gradient-to-br from-white to-paper-100 p-6 sm:p-8">
          <div className="flex flex-col gap-6 md:flex-row md:items-center md:justify-between">
            {/* Left: Overall score & stars */}
            <div className="flex flex-col gap-1">
              <div className="flex items-center gap-3">
                <span className="font-serif text-4xl sm:text-5xl font-bold tracking-tight text-openbook-900">
                  {averageRating}
                </span>
                <StarRating rating={Number(averageRating)} size={20} />
              </div>
              <span className="text-xs sm:text-sm text-openbook-500 font-normal">
                Based on {totalReviews}{" "}
                {totalReviews === 1 ? "Review" : "Reviews"}
              </span>
            </div>

            {/* Center: Rating Distribution bars */}
            <div className="flex flex-col gap-1.5 min-w-60">
              {[5, 4, 3, 2, 1].map((stars) => {
                const count = ratingCounts[stars] || 0;
                const pct = totalReviews > 0 ? (count / totalReviews) * 100 : 0;
                return (
                  <div key={stars} className="flex items-center gap-3 text-xs">
                    {/* 5 mini grey stars */}
                    <DistributionStars count={stars} />

                    {/* Bar track and fill */}
                    <div className="h-2 w-32 sm:w-44 overflow-hidden rounded-full bg-paper-200 shadow-inset-line">
                      <div
                        className="h-full rounded-full bg-gradient-to-r from-gold-400 to-gold-600 transition-all duration-500 ease-out"
                        style={{ width: `${pct}%` }}
                      />
                    </div>

                    {/* Count */}
                    <span className="text-openbook-500 text-[11px] tabular-nums min-w-6">
                      ({count})
                    </span>
                  </div>
                );
              })}
            </div>

            {/* Right: Write a Review button */}
            {!user ? (
              <div className="flex items-center self-start md:self-auto">
                <button
                  type="button"
                  onClick={() => navigate("/login")}
                  className="btn btn-secondary"
                >
                  <User className="h-4 w-4" />
                  <span>Login to Review</span>
                </button>
              </div>
            ) : !book.hasOrdered ? (
              <div className="flex items-center self-start md:self-auto">
                <button className="btn btn-secondary cursor-not-allowed">
                  Review After Order
                </button>
              </div>
            ) : (
              <div className="flex items-center self-start md:self-auto">
                <button
                  type="button"
                  onClick={() => setShowReviewForm((prev) => !prev)}
                  aria-expanded={showReviewForm}
                  className="btn btn-primary"
                >
                  <SquarePen className="h-4 w-4" />
                  <span>
                    {showReviewForm ? "Close Review" : "Write a Review"}
                  </span>
                </button>
              </div>
            )}
          </div>

          {/* Smooth Slide-out Review Form */}
          <div
            className={`grid transition-[grid-template-rows,opacity,margin,padding] duration-300 ease-in-out ${
              showReviewForm
                ? "grid-rows-[1fr] opacity-100 mt-6 pt-6 border-t border-openbook-line"
                : "grid-rows-[0fr] opacity-0 mt-0 pointer-events-none"
            }`}
          >
            <div className="overflow-hidden">
              <form
                onSubmit={handleReviewSubmit}
                className="flex flex-col gap-4"
              >
                <h3 className="font-serif text-lg font-bold text-openbook-900">
                  Write a Review
                </h3>

                {reviewError && (
                  <div className="rounded-lg border border-red-200 bg-red-50 p-3 text-xs font-semibold text-openbook-badge">
                    {reviewError}
                  </div>
                )}

                {/* Interactive Star Rating */}
                <div>
                  <label className="field-label">Rating</label>
                  <div className="flex items-center gap-2">
                    <div className="flex items-center gap-1">
                      {[1, 2, 3, 4, 5].map((star) => (
                        <button
                          type="button"
                          key={star}
                          onClick={() => setCommentRating(star)}
                          className="cursor-pointer rounded-md p-0.5"
                          aria-label={`Rate ${star} stars`}
                        >
                          <Star
                            className={`h-6 w-6 transition-colors ${
                              star <= commentRating
                                ? "fill-gold-400 text-gold-400"
                                : "fill-transparent text-paper-300 stroke-[1.5]"
                            }`}
                          />
                        </button>
                      ))}
                    </div>
                    <span className="text-xs font-medium text-openbook-600 ml-2">
                      {RATING_LABELS[commentRating]}
                    </span>
                  </div>
                </div>

                {/* Review Textarea */}
                <div>
                  <label className="field-label">Review Content</label>
                  <textarea
                    rows={4}
                    value={commentText}
                    onChange={(e) => setCommentText(e.target.value)}
                    placeholder="Share your thoughts about this book..."
                    required
                    className="field-input resize-y"
                  />
                </div>

                <div className="flex items-center justify-end gap-3 pt-2">
                  <button
                    type="button"
                    onClick={() => setShowReviewForm(false)}
                    className="btn btn-secondary"
                  >
                    Cancel
                  </button>
                  <button
                    type="submit"
                    disabled={submitting || !commentText.trim()}
                    className="btn btn-primary"
                  >
                    {submitting ? "Submitting..." : "Submit Review"}
                  </button>
                </div>
              </form>
            </div>
          </div>
        </div>

        {/* Tab & Filter Bar */}
        <div className="mt-10 flex items-center justify-between border-b border-openbook-line">
          <div className="flex items-center gap-2 border-b-2 border-openbook-600 pb-2.5 -mb-px">
            <span className="text-base font-bold text-openbook-900">
              Reviews
            </span>
            <span className="chip bg-openbook-100 text-openbook-800">
              {totalReviews}
            </span>
          </div>
          <div className="relative pb-2">
            <DropDownList
              srText="Sort Reviews"
              options={[
                { value: "recent", label: "Most Recent" },
                { value: "highest", label: "Highest Rating" },
                { value: "lowest", label: "Lowest Rating" },
              ]}
              value={sortBy}
              setValue={handleSortChange}
            />
          </div>
        </div>

        {/* Reviews List */}
        <div className="mt-4 flex flex-col">
          {loadingComments ? (
            <div className="flex flex-col items-center py-12 text-center text-openbook-600">
              <div className="h-6 w-6 animate-spin rounded-full border-2 border-openbook-600 border-t-transparent" />
              <p className="mt-3 text-sm">Loading reviews…</p>
            </div>
          ) : comments.length === 0 ? (
            <div className="flex flex-col items-center py-14 text-center">
              <div className="flex h-14 w-14 items-center justify-center rounded-full bg-openbook-100 shadow-inset-line">
                <MessageSquare
                  aria-hidden="true"
                  className="h-6 w-6 text-openbook-600"
                />
              </div>
              <p className="mt-4 text-sm text-openbook-600">
                No reviews yet. Be the first to review this book!
              </p>
            </div>
          ) : (
            <>
              {comments.map((comment) => {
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
                    className="border-b border-openbook-line/70 py-6 last:border-b-0"
                  >
                    <div className="flex items-center justify-between gap-4">
                      <div className="flex items-center gap-3">
                        <div className="flex h-9 w-9 items-center justify-center rounded-full bg-gradient-to-br from-openbook-100 to-openbook-200 text-sm font-semibold text-openbook-800 shadow-inset-line">
                          {initial}
                        </div>
                        <span className="font-semibold text-sm text-openbook-900">
                          {comment.userName || "Anonymous"}
                        </span>
                      </div>
                      <span className="text-xs text-openbook-500 font-normal tabular-nums">
                        {formattedDate}
                      </span>
                    </div>

                    <div className="mt-2.5">
                      <StarRating rating={comment.rating} size={16} />
                    </div>

                    <div className="mt-3 text-sm text-openbook-800 leading-relaxed whitespace-pre-line">
                      {comment.text}
                    </div>

                    {isOwnComment && (
                      <div className="mt-3 flex justify-end">
                        <button
                          type="button"
                          onClick={() => setCommentToDelete(comment.id)}
                          className="inline-flex items-center gap-1.5 rounded-lg px-2.5 py-1 text-xs font-medium text-openbook-500 hover:text-red-600 hover:bg-red-50 transition-colors cursor-pointer"
                          title="Delete your review"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                          <span>Delete</span>
                        </button>
                      </div>
                    )}
                  </article>
                );
              })}

              {/* Infinite Scroll Sentinel */}
              <div ref={sentinelRef} className="h-4" aria-hidden="true" />

              {/* Loading More Indicator */}
              {loadingMore && (
                <div className="flex items-center justify-center gap-2 py-6 text-sm text-openbook-600">
                  <div className="h-4 w-4 animate-spin rounded-full border-2 border-openbook-600 border-t-transparent" />
                  <span>Loading more reviews…</span>
                </div>
              )}

              {/* End of reviews note */}
              {!hasMoreComments && comments.length > 0 && (
                <div className="py-8 text-center text-xs text-openbook-500">
                  Showing all {totalReviews} reviews
                </div>
              )}
            </>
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
    </div>
  );
}

function DistributionStars({ count }: { count: number }) {
  return (
    <div className="flex items-center gap-0.5 w-17">
      {[1, 2, 3, 4, 5].map((i) => (
        <Star
          key={i}
          className={`h-3 w-3 ${
            i <= count
              ? "fill-openbook-500 text-openbook-500"
              : "fill-transparent text-paper-300 stroke-[1.5]"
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
      <li className="flex flex-wrap justify-between gap-x-6 gap-y-1 py-3">
        <span className="font-semibold text-openbook-600">{attr}:</span>{" "}
        <span className="text-openbook-900">{value}</span>
      </li>
    )
  );
}
