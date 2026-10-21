import { useEffect, useMemo, useState } from "react";
import { useSearchParams } from "react-router-dom";
import { BookCard } from "../components/BookCard";
import { FilterBar, type BookTypeFilter } from "../components/FilterBar";
import { Loading } from "../components/Loading";
import { Pagination } from "../components/Pagination";
import { fetchBooks, type BookResponse } from "../api/books";
import { getBookPriceInfo } from "../utils/pricing";
import type { SortKey } from "../types/book";

export default function BrowsePage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const query = searchParams.get("q") ?? "";
  const requestedFormat = searchParams.get("format");
  const format: BookTypeFilter =
    requestedFormat === "paper" || requestedFormat === "ebook"
      ? requestedFormat
      : "all";
  const pageParam = parseInt(searchParams.get("page") ?? "1", 10);
  const parsedPage = isNaN(pageParam) || pageParam < 1 ? 1 : pageParam;

  const PAGE_SIZE = 24; // 6 books per row × 4 rows = 24 per page
  const [sort, setSort] = useState<SortKey>("top-rated");

  const [prevQuery, setPrevQuery] = useState(query);
  const [allBooks, setAllBooks] = useState<BookResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  if (query !== prevQuery) {
    setPrevQuery(query);
    setLoading(true);
  }

  useEffect(() => {
    let active = true;
    fetchBooks(query)
      .then((data) => {
        if (active) {
          setAllBooks(data);
          setError(null);
        }
      })
      .catch((err) => {
        if (active) {
          setError(
            err instanceof Error ? err.message : "Failed to load catalogue",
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
  }, [query]);

  const books = useMemo(() => {
    return allBooks
      .filter(
        (book) =>
          format === "all" ||
          (format === "ebook"
            ? book.bookType?.toUpperCase() === "EBOOK"
            : book.bookType?.toUpperCase() !== "EBOOK"),
      )
      .sort((a, b) => {
        const priceInfoA = getBookPriceInfo(a);
        const priceInfoB = getBookPriceInfo(b);
        const priceA =
          priceInfoA.price ?? (sort === "price-low" ? Infinity : -Infinity);
        const priceB =
          priceInfoB.price ?? (sort === "price-low" ? Infinity : -Infinity);

        switch (sort) {
          case "price-low":
            return priceA - priceB;
          case "price-high":
            return priceB - priceA;
          case "title":
            return a.title.localeCompare(b.title);
          case "newest":
            return (
              new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime()
            );
          case "top-rated":
          default:
            return (b.rating ?? 5.0) - (a.rating ?? 5.0);
        }
      });
  }, [allBooks, sort, format]);

  // Pagination calculation (4 rows × 6 columns = 24 books per page)
  const totalItems = books.length;
  const totalPages = Math.max(1, Math.ceil(totalItems / PAGE_SIZE));
  const currentPage = Math.min(parsedPage, totalPages);
  const startIndex = (currentPage - 1) * PAGE_SIZE;
  const displayedBooks = books.slice(startIndex, startIndex + PAGE_SIZE);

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

  const handleBookTypeChange = (bookType: BookTypeFilter) => {
    const nextParams = new URLSearchParams(searchParams);
    if (bookType === "all") nextParams.delete("format");
    else nextParams.set("format", bookType);
    nextParams.delete("page");
    setSearchParams(nextParams);
  };

  return (
    <main className="mx-auto max-w-[1800px] px-6 py-8 sm:px-10 lg:px-16">
      {/* Compact Editorial Header */}
      <div className="mb-8 flex flex-col gap-2 sm:flex-row sm:items-end sm:justify-between border-b border-openbook-line/80 pb-6">
        <div>
          <p className="eyebrow">Catalogue</p>
          <h1 className="mt-1 font-serif text-3xl sm:text-4xl font-bold tracking-tight text-openbook-900">
            {query ? `Search results for "${query}"` : "Explore the Collection"}
          </h1>
          <p className="mt-1.5 text-sm text-openbook-600">
            Browse second-hand classics, contemporary bestsellers, and digital
            eBooks.
          </p>
        </div>
        <div className="flex items-center gap-2">
          <span className="chip bg-paper-100 text-openbook-700 ring-1 ring-openbook-line">
            {totalItems} {totalItems === 1 ? "edition" : "editions"}
          </span>
        </div>
      </div>

      <FilterBar
        bookType={format}
        onBookTypeChange={handleBookTypeChange}
        sort={sort}
        onSortChange={setSort}
      />

      {loading ? (
        <Loading
          className="my-24 flex flex-col items-center justify-center gap-3 text-openbook-600"
          spinnerClassName="h-8 w-8 text-openbook-600"
          message="Loading bookstore catalogue…"
        />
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
        <div className="surface-card my-20 mx-auto max-w-lg p-10 text-center">
          <p className="font-serif text-xl font-bold text-openbook-900">
            {allBooks.length === 0
              ? "No books in the catalogue yet"
              : "No books match this filter"}
          </p>
          <p className="mt-2 text-sm text-openbook-600">
            {allBooks.length === 0
              ? "Check back soon for new arrivals."
              : "Try another book type, search term, or ISBN."}
          </p>
        </div>
      ) : (
        <>
          <div className="mt-8 grid grid-cols-2 gap-4 sm:grid-cols-3 sm:gap-5 md:grid-cols-4 lg:grid-cols-5 xl:grid-cols-6 2xl:grid-cols-7">
            {displayedBooks.map((book) => (
              <BookCard key={book.id} book={book} />
            ))}
          </div>

          <Pagination
            currentPage={currentPage}
            totalPages={totalPages}
            totalItems={totalItems}
            pageSize={PAGE_SIZE}
            onPageChange={handlePageChange}
          />
        </>
      )}
    </main>
  );
}
