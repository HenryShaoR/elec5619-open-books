import { useEffect, useState } from "react";
import { useSearchParams } from "react-router-dom";
import {
  BookCard,
  AddToCartBtn,
  ConsumeDigitalBookBtn,
} from "../components/BookCard.tsx";
import { Loading } from "../components/Loading";
import { Pagination } from "../components/Pagination";
import { fetchBooksPage, type BookResponse } from "../api/books";
import type { SortKey } from "../types/book";
import { getBookPriceInfo } from "../utils/pricing.ts";
import { BookFormats, type FormatFilterKey } from "../models/BookFormat.ts";
import TabSelector from "../components/TabSelector.tsx";
import { SORT_OPTIONS } from "../data/sortOptions.ts";
import DropDownList from "../components/DropDownList.tsx";

export default function BrowsePage() {
  const [searchParams, setSearchParams] = useSearchParams();
  const query = searchParams.get("q") ?? "";
  const requestedFormat = searchParams.get("format");
  const format: FormatFilterKey = BookFormats.isValidFilter(requestedFormat)
    ? requestedFormat
    : "all";
  const pageParam = parseInt(searchParams.get("page") ?? "1", 10);
  const parsedPage = isNaN(pageParam) || pageParam < 1 ? 1 : pageParam;

  const PAGE_SIZE = 25; // 25 books per page for backend pagination
  const [sort, setSort] = useState<SortKey>("top-rated");

  const paramsKey = `${query}|${format}|${sort}|${parsedPage}`;
  const [prevParamsKey, setPrevParamsKey] = useState(paramsKey);
  const [loading, setLoading] = useState(true);

  if (paramsKey !== prevParamsKey) {
    setPrevParamsKey(paramsKey);
    setLoading(true);
  }

  const [books, setBooks] = useState<BookResponse[]>([]);
  const [totalElements, setTotalElements] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let active = true;

    fetchBooksPage({
      search: query,
      format,
      sort,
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
          setError(err instanceof Error ? err.message : "Failed to load books");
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
  }, [query, format, sort, parsedPage]);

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

  const handleBookTypeChange = (bookType: string) => {
    bookType = bookType as FormatFilterKey;
    const nextParams = new URLSearchParams(searchParams);
    if (bookType === "all") nextParams.delete("format");
    else nextParams.set("format", bookType);
    nextParams.delete("page");
    setSearchParams(nextParams);
  };

  const handleSortChange = (newSort: string) => {
    setSort(newSort as SortKey);
    const nextParams = new URLSearchParams(searchParams);
    nextParams.delete("page");
    setSearchParams(nextParams);
  };

  return (
    <main className="mx-auto max-w-[1800px] px-6 py-8 sm:px-10 lg:px-16">
      {/* Compact Editorial Header */}
      <div className="mb-8 flex flex-col gap-2 sm:flex-row sm:items-end sm:justify-between border-b border-openbook-line/80 pb-6">
        <div>
          <p className="eyebrow">Books</p>
          <h1 className="mt-1 font-serif text-3xl sm:text-4xl font-bold tracking-tight text-openbook-900">
            {query ? `Search results for "${query}"` : "Explore the Collection"}
          </h1>
          <p className="mt-1.5 text-sm text-openbook-600">
            Browse pre-owned books, bestsellers, digital eBooks, and audiobooks.
          </p>
        </div>
      </div>

      <div className="flex flex-wrap items-center justify-between gap-4">
        <TabSelector
          options={BookFormats.getFilterOptions()}
          value={format}
          setValue={handleBookTypeChange}
        />

        <DropDownList
          srText="Sort By"
          options={SORT_OPTIONS}
          value={sort}
          setValue={handleSortChange}
        />
      </div>

      {loading ? (
        <Loading fullPage message="Loading books…" />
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
            No books match this filter
          </p>
          <p className="mt-2 text-sm text-openbook-600">
            Try another book type, search term, or ISBN.
          </p>
        </div>
      ) : (
        <>
          <div className="mt-8 grid grid-cols-2 gap-4 sm:grid-cols-3 sm:gap-5 md:grid-cols-4 lg:grid-cols-5 xl:grid-cols-6 2xl:grid-cols-7">
            {books.map((book) => {
              const bookFormat = BookFormats.from(book.bookType);
              return (
                <BookCard
                  key={book.id}
                  book={book}
                  actionBtn={
                    bookFormat.isDigital && book.hasOrdered ? (
                      <ConsumeDigitalBookBtn
                        editionId={book.id}
                        bookType={book.bookType}
                        title={book.title}
                      />
                    ) : (
                      <AddToCartBtn book={book} />
                    )
                  }
                  badgeSlot={
                    <>
                      {book.bookType && (
                        <span
                          className={`chip absolute top-2.5 left-2.5 tracking-wider uppercase text-[10px] ${bookFormat.badgeClass}`}
                        >
                          {bookFormat.label}
                        </span>
                      )}
                      {getBookPriceInfo(book).isUsed && (
                        <span className="chip absolute top-2.5 right-2.5 bg-gold-100 text-gold-600 uppercase tracking-wide text-[10px]">
                          Pre-Owned
                        </span>
                      )}
                    </>
                  }
                />
              );
            })}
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
