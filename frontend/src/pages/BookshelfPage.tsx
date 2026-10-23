import { useEffect, useState } from "react";
import { Link, Navigate, useSearchParams } from "react-router-dom";
import { BookMarked } from "lucide-react";
import { BookCard, ConsumeDigitalBookBtn } from "../components/BookCard";
import { Loading } from "../components/Loading";
import { Pagination } from "../components/Pagination";
import { BackButton } from "../components/BackButton";
import { fetchBooksPage, type BookResponse } from "../api/books";
import { useAuth } from "../hooks/useAuth";
import { BookFormats, type FormatFilterKey } from "../models/BookFormat";

export default function BookshelfPage() {
  const { user } = useAuth();
  const [searchParams, setSearchParams] = useSearchParams();

  const pageParam = parseInt(searchParams.get("page") ?? "1", 10);
  const parsedPage = isNaN(pageParam) || pageParam < 1 ? 1 : pageParam;
  const PAGE_SIZE = 25;

  const requestedFormat = searchParams.get("format");
  const formatFilter: FormatFilterKey = BookFormats.isValidFilter(
    requestedFormat,
  )
    ? requestedFormat
    : "all";

  const [prevPage, setPrevPage] = useState(parsedPage);
  const [prevFormat, setPrevFormat] = useState(formatFilter);
  const [books, setBooks] = useState<BookResponse[]>([]);
  const [totalElements, setTotalElements] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  if (parsedPage !== prevPage || formatFilter !== prevFormat) {
    setPrevPage(parsedPage);
    setPrevFormat(formatFilter);
    setLoading(true);
  }

  useEffect(() => {
    if (!user) {
      return;
    }

    let active = true;

    fetchBooksPage({
      orderedOnly: true,
      format: formatFilter !== "all" ? formatFilter : undefined,
      page: parsedPage - 1,
      size: PAGE_SIZE,
    })
      .then((data) => {
        if (active) {
          setBooks(data.content);
          setTotalElements(data.totalElements);
          setTotalPages(Math.max(1, data.totalPages));
          setError(null);
        }
      })
      .catch((err) => {
        if (active) {
          setError(
            err instanceof Error ? err.message : "Failed to load bookshelf",
          );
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
  }, [user, parsedPage, formatFilter]);

  const handlePageChange = (newPage: number) => {
    const nextParams = new URLSearchParams(searchParams);
    if (newPage > 1) {
      nextParams.set("page", String(newPage));
    } else {
      nextParams.delete("page");
    }
    setSearchParams(nextParams);
    window.scrollTo({ top: 0, behavior: "smooth" });
  };

  const handleFormatChange = (newFormat: FormatFilterKey) => {
    const nextParams = new URLSearchParams(searchParams);
    if (newFormat === "all") {
      nextParams.delete("format");
    } else {
      nextParams.set("format", newFormat);
    }
    nextParams.delete("page");
    setSearchParams(nextParams);
  };

  if (!user) {
    return <Navigate to="/signin" replace />;
  }

  return (
    <main className="mx-auto max-w-[1800px] px-6 py-8 sm:px-10 lg:px-16">
      <div className="mb-8 border-b border-openbook-line/80 pb-6">
        <BackButton />
        <div className="mt-4 flex flex-col gap-4 sm:flex-row sm:items-end sm:justify-between">
          <div>
            <p className="eyebrow">Personal Collection</p>
            <h1 className="mt-1 font-serif text-3xl sm:text-4xl font-bold tracking-tight text-openbook-900">
              My Bookshelf
            </h1>
            <p className="mt-1.5 text-sm text-openbook-600">
              All books you have purchased or borrowed from OpenBooks.
            </p>
          </div>
          <div className="flex items-center gap-2">
            <span className="chip bg-paper-100 text-openbook-700 ring-1 ring-openbook-line">
              {totalElements} {totalElements === 1 ? "book" : "books"}
            </span>
          </div>
        </div>

        {/* Format Filter Tabs */}
        <div className="mt-6 flex flex-wrap gap-2">
          {BookFormats.getFilterOptions().map((opt) => {
            const active = formatFilter === opt.value;
            return (
              <button
                key={opt.value}
                type="button"
                onClick={() => handleFormatChange(opt.value)}
                className={`cursor-pointer rounded-full px-3.5 py-1.5 text-xs font-semibold transition-all ${
                  active
                    ? opt.value === "audiobook"
                      ? "bg-purple-700 text-white shadow-xs"
                      : "bg-openbook-900 text-white shadow-xs"
                    : "border border-openbook-line bg-paper-100/80 text-openbook-700 hover:bg-paper-200"
                }`}
              >
                {opt.label}
              </button>
            );
          })}
        </div>
      </div>

      {loading ? (
        <Loading fullPage message="Loading bookshelf…" />
      ) : error ? (
        <div className="surface-card my-20 mx-auto max-w-md border-red-200 bg-red-50/50 p-6 text-center">
          <p className="text-sm font-semibold text-openbook-badge">{error}</p>
          <button
            type="button"
            onClick={() => window.location.reload()}
            className="btn btn-primary mt-4 px-4 py-2 text-xs"
          >
            Retry
          </button>
        </div>
      ) : books.length === 0 ? (
        <section className="surface-card my-16 mx-auto flex max-w-xl flex-col items-center p-12 text-center">
          <div className="flex h-16 w-16 items-center justify-center rounded-2xl bg-paper-100 text-openbook-600 shadow-inset-line">
            <BookMarked className="h-8 w-8" />
          </div>
          <h2 className="mt-5 font-serif text-2xl sm:text-3xl font-bold text-openbook-900">
            Your bookshelf is empty
          </h2>
          <p className="mt-2 text-sm text-openbook-600 max-w-md">
            Books you purchase or borrow will appear here with quick access to
            their details and history.
          </p>
          <Link
            to="/gallery"
            className="btn btn-primary mt-6 px-6 py-2.5 text-xs font-semibold"
          >
            Explore Books
          </Link>
        </section>
      ) : (
        <>
          <div className="mt-8 grid grid-cols-2 gap-4 sm:grid-cols-3 sm:gap-5 md:grid-cols-4 lg:grid-cols-5 xl:grid-cols-6 2xl:grid-cols-7">
            {books.map((book) => (
              <BookCard
                key={book.id}
                book={book}
                actionBtn={
                  BookFormats.isDigital(book.bookType) ? (
                    <ConsumeDigitalBookBtn
                      editionId={book.id}
                      bookType={book.bookType}
                      title={book.title}
                    />
                  ) : null
                }
              />
            ))}
          </div>

          <Pagination
            currentPage={parsedPage}
            totalPages={totalPages}
            totalItems={totalElements}
            pageSize={PAGE_SIZE}
            onPageChange={handlePageChange}
          />
        </>
      )}
    </main>
  );
}
