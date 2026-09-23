import { useEffect, useMemo, useState } from "react";
import { useSearchParams } from "react-router-dom";
import { BookCard, getBookPriceInfo } from "../components/BookCard";
import { FilterBar } from "../components/FilterBar";
import { Header } from "../components/Header";
import { fetchBooks, type BookResponse } from "../api/books";
import type { Category, SortKey } from "../types/book";

export default function BrowsePage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const query = searchParams.get("search") ?? "";
  const [category, setCategory] = useState<Category | "All">("All");
  const [sort, setSort] = useState<SortKey>("top-rated");

  const [allBooks, setAllBooks] = useState<BookResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;
    setLoading(true);
    fetchBooks(query)
      .then((data) => {
        if (active) {
          setAllBooks(data);
          setError(null);
        }
      })
      .catch((err) => {
        if (active) {
          setError(err instanceof Error ? err.message : "Failed to load catalogue");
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
    return [...allBooks].sort((a, b) => {
      const priceInfoA = getBookPriceInfo(a);
      const priceInfoB = getBookPriceInfo(b);
      const priceA = priceInfoA.price ?? (sort === "price-low" ? Infinity : -Infinity);
      const priceB = priceInfoB.price ?? (sort === "price-low" ? Infinity : -Infinity);

      switch (sort) {
        case "price-low":
          return priceA - priceB;
        case "price-high":
          return priceB - priceA;
        case "title":
          return a.title.localeCompare(b.title);
        case "newest":
          return new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime();
        case "top-rated":
        default:
          return (b.rating ?? 5.0) - (a.rating ?? 5.0);
      }
    });
  }, [allBooks, sort]);

  const handleQueryChange = (newQuery: string) => {
    const trimmed = newQuery.trim();
    if (trimmed) {
      setSearchParams({ search: trimmed });
    } else {
      setSearchParams({});
    }
  };

  return (
    <div className="min-h-screen bg-white">
      <Header query={query} onQueryChange={handleQueryChange} />

      <main className="mx-auto max-w-[1800px] px-6 py-10 sm:px-10 lg:px-16">
        <FilterBar
          category={category}
          onCategoryChange={setCategory}
          sort={sort}
          onSortChange={setSort}
        />

        {loading ? (
          <div className="my-24 flex flex-col items-center justify-center gap-3">
            <div className="h-8 w-8 animate-spin rounded-full border-3 border-openbook-200 border-t-openbook-600" />
            <p className="text-sm font-medium text-openbook-600">Loading bookstore catalogue…</p>
          </div>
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
              {allBooks.length === 0 ? "No books in the catalogue yet" : "No books match your search"}
            </p>
            <p className="mt-2 text-sm text-openbook-600">
              {allBooks.length === 0 ? (
                <>
                  No books available right now.
                </>
              ) : (
                "Try searching for another title, author, or ISBN."
              )}
            </p>
          </div>
        ) : (
          <div className="mt-12 grid grid-cols-2 gap-4 sm:grid-cols-3 md:grid-cols-4 lg:grid-cols-5 xl:grid-cols-6 2xl:grid-cols-7">
            {books.map((book) => (
              <BookCard key={book.id} book={book} />
            ))}
          </div>
        )}
      </main>
    </div>
  );
}
