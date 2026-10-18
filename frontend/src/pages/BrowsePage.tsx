import { useEffect, useMemo, useState } from "react";
import { useSearchParams } from "react-router-dom";
import { BookCard } from "../components/BookCard";
import { FilterBar } from "../components/FilterBar";
import { Loading } from "../components/Loading";
import { Pagination } from "../components/Pagination";
import { fetchBooks, type BookResponse } from "../api/books";
import { getBookPriceInfo } from "../utils/pricing";
import type { Category, SortKey } from "../types/book";

export default function BrowsePage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const query = searchParams.get("q") ?? "";
  const requestedFormat = searchParams.get("format");
  const format = requestedFormat === "paper" || requestedFormat === "ebook" ? requestedFormat : "all";
  const pageParam = parseInt(searchParams.get("page") ?? "1", 10);
  const parsedPage = isNaN(pageParam) || pageParam < 1 ? 1 : pageParam;

  const PAGE_SIZE = 24; // 6 books per row × 4 rows = 24 per page
  const [category, setCategory] = useState<Category | "All">("All");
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
      .filter((book) => format === "all" ||
        (format === "ebook" ? book.bookType?.toUpperCase() === "EBOOK" : book.bookType?.toUpperCase() !== "EBOOK"))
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

  return (
    <div className="min-h-screen bg-white">
      <main className="mx-auto max-w-[1800px] px-6 py-10 sm:px-10 lg:px-16">
        <nav aria-label="Book format" className="mb-8 flex gap-2 text-sm font-semibold">
          {([ ["all", "All books"], ["paper", "Paper books"], ["ebook", "eBooks"] ] as const).map(([value, label]) => (
            <button key={value} type="button" aria-current={format === value ? "page" : undefined}
              className={format === value ? "rounded-full bg-openbook-600 px-4 py-2 text-white" : "rounded-full border border-openbook-line px-4 py-2 text-openbook-600 hover:bg-openbook-100"}
              onClick={() => { const next = new URLSearchParams(searchParams); if (value === "all") next.delete("format"); else next.set("format", value); next.delete("page"); setSearchParams(next); }}>
              {label}
            </button>
          ))}
        </nav>
        <FilterBar
          category={category}
          onCategoryChange={setCategory}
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
          <div className="my-20 mx-auto max-w-md rounded-2xl border border-red-200 bg-red-50 p-6 text-center">
            <p className="text-sm font-semibold text-openbook-badge">{error}</p>
            <button
              type="button"
              onClick={() => window.location.reload()}
              className="mt-4 rounded-lg bg-openbook-600 px-4 py-2 text-xs font-semibold text-white transition hover:bg-openbook-700"
            >
              Retry
            </button>
          </div>
        ) : books.length === 0 ? (
          <div className="my-24 text-center">
            <p className="text-lg font-semibold text-openbook-900">
              {allBooks.length === 0
                ? "No books in the catalogue yet"
                : "No books match your search"}
            </p>
            <p className="mt-2 text-sm text-openbook-600">
              {allBooks.length === 0 ? (
                <>No books available right now.</>
              ) : (
                "Try searching for another title, author, or ISBN."
              )}
            </p>
          </div>
        ) : (
          <>
            <div className="mt-12 grid grid-cols-2 gap-4 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 xl:grid-cols-6 2xl:grid-cols-7">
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
    </div>
  );
}
