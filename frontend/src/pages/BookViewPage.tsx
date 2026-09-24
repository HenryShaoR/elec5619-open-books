import { useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { Header } from "../components/Header";
import { StarRating } from "../components/StarRating";
import { Loading } from "../components/Loading";
import { getBookPriceInfo } from "../utils/pricing";
import { fetchBookById, fetchComments, postComment, type BookResponse } from "../api/books";
import { useCart } from "../hooks/useCart";
import { useAuth } from "../hooks/useAuth";
import { BookCard } from "../components/BookCard";
import type { CommentResponse } from "../types/book";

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
  const { add } = useCart();
  const [addedCount, setAddedCount] = useState(0);
  const { user } = useAuth();
  
  const [activeTab, setActiveTab] = useState<"description" | "details">("description");
  
  const [comments, setComments] = useState<CommentResponse[]>([]);
  const [commentText, setCommentText] = useState("");
  const [commentRating, setCommentRating] = useState(5);
  const [submitting, setSubmitting] = useState(false);
  
  useEffect(() => {
    fetchComments(book.id).then(setComments).catch(console.error);
  }, [book.id]);

  const authorsText = book.authors?.length ? book.authors.join(", ") : "Unknown Author";
  const priceInfo = getBookPriceInfo(book);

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
        <div className="flex flex-col h-full">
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
          </div>

          <div className="mt-auto pt-8">
            <div className="flex flex-wrap items-baseline gap-2.5">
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
                onClick={() => {
                  add(String(book.id));
                  setAddedCount((count) => count + 1);
                }}
                className="w-full cursor-pointer rounded-lg bg-openbook-600 px-8 py-3.5 font-semibold text-white transition-colors hover:bg-openbook-700 focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-openbook-600 sm:w-auto"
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
        </div>
      </section>

      <section className="mt-14">
        <div className="border-b border-openbook-line">
          <nav className="-mb-px flex space-x-8" aria-label="Tabs">
            <button
              onClick={() => setActiveTab("description")}
              className={`whitespace-nowrap border-b-2 py-4 px-1 text-sm font-semibold transition-colors ${
                activeTab === "description"
                  ? "border-openbook-900 text-openbook-900"
                  : "border-transparent text-openbook-500 hover:border-openbook-300 hover:text-openbook-700"
              }`}
            >
              Description
            </button>
            <button
              onClick={() => setActiveTab("details")}
              className={`whitespace-nowrap border-b-2 py-4 px-1 text-sm font-semibold transition-colors ${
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
              {book.description || "No synopsis available for this catalogue edition."}
            </p>
          )}
          {activeTab === "details" && (
            <div className="flex flex-col gap-1.5 text-base text-openbook-900">
              {book.isbn13 && (
                <div>
                  <span className="font-bold">ISBN:</span> {book.isbn13}
                </div>
              )}
              {book.isbn10 && (
                <div>
                  <span className="font-bold">ISBN-10:</span> {book.isbn10}
                </div>
              )}
              {book.bookType && (
                <div>
                  <span className="font-bold">Format:</span> {book.bookType}
                </div>
              )}
              {book.pageNumber && (
                <div>
                  <span className="font-bold">Number of Pages:</span> {book.pageNumber}
                </div>
              )}
              {book.publisher && (
                <div>
                  <span className="font-bold">Publisher:</span> {book.publisher}
                </div>
              )}
              {book.publishDate && (
                <div>
                  <span className="font-bold">Publication Date:</span> {new Date(book.publishDate).toLocaleDateString(undefined, { year: 'numeric', month: 'long', day: 'numeric' })}
                </div>
              )}
              {book.createdAt && (
                <div>
                  <span className="font-bold">Added to Catalogue:</span> {new Date(book.createdAt).toLocaleDateString(undefined, { year: 'numeric', month: 'long', day: 'numeric' })}
                </div>
              )}
            </div>
          )}
        </div>
      </section>

      <section className="mt-14 border-t border-openbook-line pt-8" aria-labelledby="recommended-heading">
        <h2 id="recommended-heading" className="font-sans text-2xl font-bold text-openbook-900">Also for you</h2>
        <div className="mt-6 grid grid-cols-2 sm:grid-cols-3 md:grid-cols-5 gap-4 md:gap-6">
          {(book.recommendations || []).map((b) => (
            <div key={b.id} className="w-full">
              <BookCard book={b} minimal />
            </div>
          ))}
        </div>
      </section>

      <section className="mt-14 border-t border-openbook-line pt-8" aria-labelledby="comments-heading">
        <h2 id="comments-heading" className="font-sans text-2xl font-bold text-openbook-900">Customer Comments</h2>
        
        {user && (
          <form className="mt-6 mb-8 rounded-xl border border-openbook-line bg-openbook-50 p-6" onSubmit={(e) => {
            e.preventDefault();
            setSubmitting(true);
            postComment(book.id, { rating: commentRating, text: commentText })
              .then(() => fetchComments(book.id))
              .then(setComments)
              .then(() => setCommentText(""))
              .catch(console.error)
              .finally(() => setSubmitting(false));
          }}>
            <h3 className="font-semibold text-openbook-900 mb-4">Leave a comment</h3>
            <div className="flex items-center gap-2 mb-4">
              <label className="text-sm font-medium">Rating:</label>
              <select 
                value={commentRating} 
                onChange={e => setCommentRating(Number(e.target.value))}
                className="border rounded p-1 text-sm"
              >
                <option value="5">5 - Excellent</option>
                <option value="4">4 - Good</option>
                <option value="3">3 - Average</option>
                <option value="2">2 - Poor</option>
                <option value="1">1 - Terrible</option>
              </select>
            </div>
            <textarea
              className="w-full border rounded-lg p-3 text-sm focus:outline-none focus:ring-2 focus:ring-openbook-600 mb-4"
              rows={3}
              placeholder="What did you think of this book?"
              value={commentText}
              onChange={e => setCommentText(e.target.value)}
              required
            />
            <button
              type="submit"
              disabled={submitting}
              className="rounded-lg bg-openbook-600 px-4 py-2 text-sm font-semibold text-white hover:bg-openbook-700 disabled:opacity-50"
            >
              {submitting ? "Submitting..." : "Submit Comment"}
            </button>
          </form>
        )}

        <div className="mt-6 flex flex-col gap-5">
          {comments.length === 0 ? (
            <p className="text-sm text-openbook-600">No comments yet. {user ? "Be the first to share your thoughts!" : ""}</p>
          ) : (
            comments.map((comment) => (
              <article key={comment.id} className="rounded-xl border border-openbook-line bg-openbook-50 p-6">
                <div className="flex flex-wrap items-center justify-between gap-3">
                  <div>
                    <h3 className="font-semibold text-openbook-900">{comment.userName}</h3>
                    <span className="text-xs text-openbook-500">{comment.createdAt ? new Date(comment.createdAt).toLocaleDateString() : ""}</span>
                  </div>
                  <StarRating rating={comment.rating} />
                </div>
                <p className="mt-4 leading-relaxed text-sm text-openbook-800">{comment.text}</p>
              </article>
            ))
          )}
        </div>
      </section>
    </>
  );
}
