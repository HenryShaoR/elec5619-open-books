import { useEffect, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import type { BookResponse } from "../../types/book";
import { listBooks, removeBook } from "../../api/admin";
import { ConfirmModal } from "../../components/ConfirmModal";
import { AdminTableShell } from "../../components/admin/AdminTableShell";
import { Pagination } from "../../components/Pagination";
import { Loading } from "../../components/Loading";
import { BookOpen, Plus, Search, Trash2, X } from "lucide-react";

const PAGE_SIZE = 50;

export function BooksPanel() {
  const navigate = useNavigate();
  const [books, setBooks] = useState<BookResponse[]>([]);
  const [page, setPage] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [searchInput, setSearchInput] = useState("");
  const [searchQuery, setSearchQuery] = useState("");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [bookToDelete, setBookToDelete] = useState<BookResponse | null>(null);
  const [deleting, setDeleting] = useState(false);
  const [refreshTrigger, setRefreshTrigger] = useState(0);

  useEffect(() => {
    let cancelled = false;

    listBooks(searchQuery, page, PAGE_SIZE)
      .then((res) => {
        if (cancelled) return;
        setBooks(res.content);
        setTotalElements(res.totalElements);
        setTotalPages(res.totalPages);
        setError("");
        setLoading(false);
      })
      .catch((err: unknown) => {
        if (cancelled) return;
        setError(
          err instanceof Error ? err.message : "Failed to load catalogue.",
        );
        setLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [searchQuery, page, refreshTrigger]);

  const handleSearchSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    setError("");
    setLoading(true);
    setPage(0);
    setSearchQuery(searchInput.trim());
  };

  const handleClearSearch = () => {
    setSearchInput("");
    setError("");
    setLoading(true);
    setSearchQuery("");
    setPage(0);
  };

  const handleConfirmDelete = async () => {
    if (!bookToDelete) return;
    setDeleting(true);
    try {
      await removeBook(bookToDelete.id);
      setBookToDelete(null);
      setLoading(true);
      const nextPage = books.length === 1 && page > 0 ? page - 1 : page;
      setPage(nextPage);
      setRefreshTrigger((prev) => prev + 1);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : "Failed to delete book.");
    } finally {
      setDeleting(false);
    }
  };

  const actionButton = (
    <Link
      to="/admin/books/add"
      className="inline-flex cursor-pointer items-center gap-2 rounded-xl bg-openbook-600 px-4 py-2.5 text-sm font-semibold text-white shadow-xs transition hover:bg-openbook-700"
    >
      <Plus className="h-4 w-4" />
      <span>Add Book</span>
    </Link>
  );

  const emptyState = (
    <div className="mt-6 rounded-2xl border border-dashed border-openbook-line bg-white/70 p-12 text-center">
      <BookOpen className="mx-auto h-12 w-12 text-openbook-300" />
      <p className="mt-3 text-base font-semibold text-openbook-800">
        {searchQuery
          ? "No matching books found"
          : "No book categories in catalogue"}
      </p>
      <p className="mt-1 text-sm text-openbook-500">
        {searchQuery
          ? "Try adjusting your search by title or ISBN-13."
          : 'Use the "Add Book" button to import or create book editions.'}
      </p>
      {searchQuery && (
        <button
          type="button"
          onClick={handleClearSearch}
          className="mt-4 inline-flex items-center gap-1.5 rounded-lg border border-openbook-line bg-white px-3.5 py-1.5 text-xs font-semibold text-openbook-700 hover:bg-openbook-50"
        >
          Clear Search
        </button>
      )}
    </div>
  );

  return (
    <>
      <AdminTableShell
        title="Category List"
        subtitle={`All registered book titles and editions in the system (${totalElements} total). Click any book to manage its physical copies.`}
        action={actionButton}
        maxWidthClassName="max-w-8xl mx-auto"
        isEmpty={!loading && books.length === 0}
        emptyState={emptyState}
      >
        {/* Search Bar */}
        <div className="border-b border-openbook-line/60 bg-openbook-50/30 px-5 py-3">
          <form
            onSubmit={handleSearchSubmit}
            className="flex items-center gap-2"
          >
            <div className="relative flex-1">
              <Search className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-openbook-400" />
              <input
                type="text"
                value={searchInput}
                onChange={(e) => setSearchInput(e.target.value)}
                placeholder="Search by Title or ISBN-13…"
                className="w-full rounded-xl border border-openbook-line bg-white py-2 pl-9 pr-8 text-xs text-openbook-900 placeholder:text-openbook-400 focus:border-openbook-600 focus:outline-hidden focus:ring-1 focus:ring-openbook-600"
              />
              {searchInput && (
                <button
                  type="button"
                  onClick={handleClearSearch}
                  className="absolute right-2.5 top-1/2 -translate-y-1/2 text-openbook-400 hover:text-openbook-700"
                >
                  <X className="h-3.5 w-3.5" />
                </button>
              )}
            </div>
            <button
              type="submit"
              className="cursor-pointer rounded-xl bg-openbook-600 px-3.5 py-2 text-xs font-semibold text-white transition hover:bg-openbook-700 shadow-xs"
            >
              Search
            </button>
          </form>
        </div>

        {error && (
          <div className="m-4 rounded-xl border border-red-200 bg-red-50 p-3 text-xs text-red-700">
            {error}
          </div>
        )}

        {loading ? (
          <Loading
            className="flex flex-col items-center justify-center gap-3 py-16 text-openbook-500"
            spinnerClassName="h-7 w-7 text-openbook-600"
            message="Loading catalogue…"
          />
        ) : (
          <table className="w-full text-left border-collapse text-[14px]">
            <thead className="border-b border-openbook-line bg-openbook-50/60 text-[11px] font-bold uppercase tracking-wider text-openbook-600">
              <tr>
                <th className="px-5 py-3.5 text-left font-semibold">Title</th>
                <th className="px-5 py-3.5 text-left font-semibold">Authors</th>
                <th className="w-40 px-3 py-3.5 text-center font-semibold whitespace-nowrap">
                  ISBN-13
                </th>
                <th className="w-16 px-3 py-3.5 text-center font-semibold whitespace-nowrap">
                  Delete
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-openbook-line/50">
              {books.map((book) => (
                <tr
                  key={book.id}
                  onClick={() => navigate(`/admin/books/${book.id}/copies`)}
                  className="group cursor-pointer transition-colors hover:bg-openbook-50/70"
                  title="Click to view and manage copies"
                >
                  <td className="px-5 py-3.5 text-left font-semibold text-openbook-900 leading-snug">
                    <div className="flex items-center gap-2">
                      <span className="group-hover:text-openbook-700 transition-colors">
                        {book.title}
                      </span>
                      {book.bookType === "EBOOK" && (
                        <span className="rounded bg-sky-100 px-1.5 py-0.5 text-[10px] font-bold text-sky-800">
                          eBook
                        </span>
                      )}
                    </div>
                  </td>
                  <td className="px-5 py-3.5 text-left text-openbook-700">
                    {book.authors && book.authors.length > 0
                      ? book.authors.join(", ")
                      : "—"}
                  </td>
                  <td className="px-3 py-3.5 text-center font-mono text-xs text-openbook-700 whitespace-nowrap">
                    {book.isbn13 ?? "—"}
                  </td>
                  <td
                    className="px-3 py-3.5 text-center whitespace-nowrap"
                    onClick={(e) => e.stopPropagation()}
                  >
                    <button
                      type="button"
                      onClick={() => setBookToDelete(book)}
                      title="Delete book"
                      aria-label="Delete book"
                      className="inline-flex h-8 w-8 items-center justify-center rounded-lg text-red-600 transition hover:bg-red-50 hover:text-red-700 focus:outline-hidden cursor-pointer"
                    >
                      <Trash2 className="h-4 w-4" />
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}

        {/* Pagination Navigator - Always Visible */}
        <div className="border-t border-openbook-line/60 bg-white px-4 py-3">
          <Pagination
            currentPage={page + 1}
            totalPages={totalPages}
            totalItems={totalElements}
            pageSize={PAGE_SIZE}
            onPageChange={(p) => setPage(p - 1)}
            className="flex flex-col items-center justify-between gap-4 sm:flex-row"
            itemLabel="books"
          />
        </div>
      </AdminTableShell>

      {/* Pop-up Confirmation Modal */}
      <ConfirmModal
        isOpen={bookToDelete !== null}
        title="Confirm Deletion"
        isLoading={deleting}
        confirmText="Delete Book"
        cancelText="Cancel"
        onConfirm={handleConfirmDelete}
        onClose={() => {
          if (!deleting) setBookToDelete(null);
        }}
        message={
          bookToDelete && (
            <div className="space-y-3">
              <p>
                Are you sure you want to delete{" "}
                <span className="font-semibold text-openbook-900">
                  {bookToDelete.title}
                </span>{" "}
                from the catalogue?
              </p>
              <div className="rounded-xl bg-openbook-50/70 p-3.5 text-xs text-openbook-700 border border-openbook-line space-y-1.5">
                <div className="flex justify-between">
                  <span className="text-openbook-500">Authors:</span>
                  <span className="font-medium text-openbook-900 truncate max-w-[220px]">
                    {bookToDelete.authors && bookToDelete.authors.length > 0
                      ? bookToDelete.authors.join(", ")
                      : "—"}
                  </span>
                </div>
                <div className="flex justify-between">
                  <span className="text-openbook-500">ISBN-13:</span>
                  <span className="font-mono text-openbook-900">
                    {bookToDelete.isbn13 ?? "—"}
                  </span>
                </div>
              </div>
              <p className="text-xs text-openbook-500">
                This action removes the title and its catalogue category. This
                cannot be undone.
              </p>
            </div>
          )
        }
      />
    </>
  );
}
