import { useMemo, useState } from "react";
import { BookCard } from "../components/BookCard";
import { FilterBar } from "../components/FilterBar";
import { Header } from "../components/Header";
import { BOOKS } from "../data/books";
import type { Category, SortKey } from "../types/book";

export default function BrowsePage() {
  const [query, setQuery] = useState("");
  const [category, setCategory] = useState<Category | "All">("All");
  const [sort, setSort] = useState<SortKey>("top-rated");

  const books = useMemo(() => {
    const needle = query.trim().toLowerCase();

    const filtered = BOOKS.filter((book) => {
      const matchesCategory = category === "All" || book.category === category;
      const matchesQuery =
        needle === "" ||
        book.title.toLowerCase().includes(needle) ||
        book.author.toLowerCase().includes(needle);
      return matchesCategory && matchesQuery;
    });

    return [...filtered].sort((a, b) => {
      switch (sort) {
        case "price-low":
          return a.price - b.price;
        case "price-high":
          return b.price - a.price;
        case "title":
          return a.title.localeCompare(b.title);
        case "newest":
          return b.releasedAt.localeCompare(a.releasedAt);
        case "top-rated":
        default:
          return b.rating - a.rating;
      }
    });
  }, [query, category, sort]);

  return (
    <div className="min-h-screen bg-white">
      <Header query={query} onQueryChange={setQuery} />

      <main className="mx-auto max-w-[1800px] px-6 py-10 sm:px-10 lg:px-16">
        <FilterBar
          category={category}
          onCategoryChange={setCategory}
          sort={sort}
          onSortChange={setSort}
        />

        {books.length === 0 ? (
          <p className="mt-20 text-center text-lg text-openbook-500">
            No books match your search. Try another title or author.
          </p>
        ) : (
          <div className="mt-12 grid grid-cols-1 gap-6 sm:grid-cols-2 md:grid-cols-3 lg:grid-cols-4 xl:grid-cols-6">
            {books.map((book) => (
              <BookCard key={book.id} book={book} />
            ))}
          </div>
        )}
      </main>
    </div>
  );
}
