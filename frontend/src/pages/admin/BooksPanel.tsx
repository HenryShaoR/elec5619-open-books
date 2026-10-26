import { useEffect, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import type { BookResponse } from "../../types/book";
import { listBooks, removeBook } from "../../api/admin";
import { ConfirmModal } from "../../components/ConfirmModal";
import { AdminTableShell } from "../../components/admin/AdminTableShell";
import { Pagination } from "../../components/Pagination";
import {
  BookOpen,
  ChevronRight,
  Plus,
  Search,
  SquarePen,
  Trash2,
  X,
  ScanBarcode,
} from "lucide-react";
import { BarcodeScannerModal } from "../../components/common/BarcodeScannerModal";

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
  const [isScannerOpen, setIsScannerOpen] = useState(false);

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
        setError(err instanceof Error ? err.message : "Failed to load books.");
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

  const handleBarcodeScan = (scannedIsbn: string) => {
    setSearchInput(scannedIsbn);
    setError("");
    setLoading(true);
    setPage(0);
    setSearchQuery(scannedIsbn.trim());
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
    <Link to="/admin/books/add" className="btn btn-primary">
      <Plus className="h-4 w-4" />
      <span>Add Book</span>
    </Link>
  );

  const emptyState = (
    <div className="mt-6 rounded-2xl border border-dashed border-openbook-line bg-paper-50/80 p-12 text-center">
      <div className="mx-auto flex h-16 w-16 items-center justify-center rounded-2xl bg-openbook-50 ring-1 ring-openbook-100">
        <BookOpen className="h-8 w-8 text-openbook-400" />
      </div>
      <p className="mt-4 font-serif text-lg font-semibold text-openbook-900">
        {searchQuery ? "No matching books found" : "No books found"}
      </p>
      <p className="mx-auto mt-1 max-w-sm text-sm text-openbook-600">
        {searchQuery
          ? "Try adjusting your search by title or ISBN-13."
          : 'Use the "Add Book" button to import or add new books.'}
      </p>
      {searchQuery && (
        <button
          type="button"
          onClick={handleClearSearch}
          className="btn btn-secondary mt-5 px-3.5 py-1.5 text-xs"
        >
          <X className="h-3.5 w-3.5" />
          Clear Search
        </button>
      )}
    </div>
  );

  return (
    <>
      <AdminTableShell
        title="Books"
        subtitle={`All registered books in the system (${totalElements} total). Click any book to manage its physical copies.`}
        action={actionButton}
        maxWidthClassName="max-w-8xl mx-auto"
        isEmpty={!loading && books.length === 0}
        emptyState={emptyState}
      >
        {/* Search Bar */}
        <div className="border-b border-openbook-line/70 bg-paper-50 px-5 py-3.5">
          <form
            onSubmit={handleSearchSubmit}
            className="flex items-center gap-2"
          >
            <div className="relative flex-1">
              <Search className="pointer-events-none absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-openbook-400" />
              <input
                type="text"
                value={searchInput}
                onChange={(e) => setSearchInput(e.target.value)}
                placeholder="Search by Title or ISBN-13…"
                className={`field-input py-2 pl-10 ${searchInput ? "pr-16" : "pr-9"}`}
              />
              <div className="absolute right-2 top-1/2 -translate-y-1/2 flex items-center gap-1">
                {searchInput && (
                  <button
                    type="button"
                    onClick={handleClearSearch}
                    aria-label="Clear search"
                    className="inline-flex h-6 w-6 items-center justify-center rounded-md text-openbook-400 transition hover:bg-openbook-50 hover:text-openbook-700"
                  >
                    <X className="h-3.5 w-3.5" />
                  </button>
                )}
                <button
                  type="button"
                  onClick={() => setIsScannerOpen(true)}
                  title="Scan book barcode"
                  aria-label="Scan book barcode"
                  className="inline-flex h-6 w-6 items-center justify-center rounded-md text-openbook-400 transition hover:bg-openbook-50 hover:text-openbook-700 cursor-pointer"
                >
                  <ScanBarcode className="h-3.5 w-3.5" />
                </button>
              </div>
            </div>
            <button type="submit" className="btn btn-primary py-2">
              Search
            </button>
          </form>
          <BarcodeScannerModal
            isOpen={isScannerOpen}
            onClose={() => setIsScannerOpen(false)}
            onScan={handleBarcodeScan}
            title="Scan Book Barcode"
            description="Scan an ISBN barcode to filter registered books."
          />
        </div>

        {error && (
          <div
            role="alert"
            className="m-4 rounded-xl border border-red-200 bg-red-50 p-3 text-xs font-medium text-red-700"
          >
            {error}
          </div>
        )}

        <table className="w-full border-collapse text-left text-[14px]">
          <thead className="border-b border-openbook-line bg-paper-100/70 text-[11px] font-semibold uppercase tracking-wide text-openbook-600">
            <tr>
              <th className="px-5 py-3 text-left font-semibold">Title</th>
              <th className="px-5 py-3 text-left font-semibold">Authors</th>
              <th className="w-40 whitespace-nowrap px-3 py-3 text-center font-semibold">
                ISBN-13
              </th>
              <th className="w-24 whitespace-nowrap px-3 py-3 text-center font-semibold">
                Actions
              </th>
            </tr>
          </thead>
          <tbody className="divide-y divide-openbook-line/60">
            {loading
              ? Array.from({ length: 6 }).map((_, i) => (
                  <tr key={`skeleton-${i}`} aria-hidden>
                    <td className="px-5 py-4">
                      <div className="skeleton h-4 w-3/4" />
                    </td>
                    <td className="px-5 py-4">
                      <div className="skeleton h-4 w-1/2" />
                    </td>
                    <td className="px-3 py-4">
                      <div className="skeleton mx-auto h-4 w-28" />
                    </td>
                    <td className="px-3 py-4">
                      <div className="skeleton mx-auto h-7 w-7 rounded-lg" />
                    </td>
                  </tr>
                ))
              : books.map((book) => {
                  const isEbook = book.bookType === "EBOOK";
                  const isAudiobook = book.bookType === "AUDIOBOOK";
                  const isDigital = isEbook || isAudiobook;
                  return (
                    <tr
                      key={book.id}
                      onClick={
                        isDigital
                          ? undefined
                          : () => navigate(`/admin/books/${book.id}/copies`)
                      }
                      className={
                        isDigital
                          ? "transition-colors duration-150"
                          : "group cursor-pointer transition-colors duration-150 hover:bg-openbook-50/60"
                      }
                      title={
                        isAudiobook
                          ? "Digital Audiobook"
                          : isEbook
                            ? "Digital eBook"
                            : "Click to view and manage copies"
                      }
                    >
                      <td className="px-5 py-3.5 text-left font-semibold leading-snug text-openbook-900">
                        <div className="flex items-center gap-2">
                          <span
                            className={
                              isDigital
                                ? ""
                                : "transition-colors group-hover:text-openbook-700"
                            }
                          >
                            {book.title}
                          </span>
                          {isEbook && (
                            <span className="chip bg-sky-50 text-sky-800 ring-1 ring-sky-200/70">
                              eBook
                            </span>
                          )}
                          {isAudiobook && (
                            <span className="chip bg-purple-50 text-purple-800 ring-1 ring-purple-200/70">
                              Audiobook
                            </span>
                          )}
                          {!isDigital && (
                            <ChevronRight
                              className="h-4 w-4 shrink-0 text-openbook-400 opacity-0 transition-opacity duration-150 group-hover:opacity-100"
                              aria-hidden
                            />
                          )}
                        </div>
                      </td>
                      <td className="px-5 py-3.5 text-left text-openbook-700">
                        {book.authors && book.authors.length > 0
                          ? book.authors.join(", ")
                          : "—"}
                      </td>
                      <td className="whitespace-nowrap px-3 py-3.5 text-center font-mono text-xs tabular-nums text-openbook-700">
                        {book.isbn13 ?? "—"}
                      </td>
                      <td
                        className="whitespace-nowrap px-3 py-3.5 text-center"
                        onClick={(e) => e.stopPropagation()}
                      >
                        <div className="flex items-center justify-center gap-1">
                          <button
                            type="button"
                            onClick={() =>
                              navigate(`/admin/books/add?edit=${book.id}`)
                            }
                            title="Edit book metadata"
                            aria-label="Edit book metadata"
                            className="inline-flex h-8 w-8 cursor-pointer items-center justify-center rounded-lg text-openbook-400 transition hover:bg-openbook-100 hover:text-openbook-700 focus-visible:text-openbook-700"
                          >
                            <SquarePen className="h-4 w-4" />
                          </button>
                          <button
                            type="button"
                            onClick={() => setBookToDelete(book)}
                            title="Delete book"
                            aria-label="Delete book"
                            className="inline-flex h-8 w-8 cursor-pointer items-center justify-center rounded-lg text-openbook-400 transition hover:bg-red-50 hover:text-red-600 focus-visible:text-red-600"
                          >
                            <Trash2 className="h-4 w-4" />
                          </button>
                        </div>
                      </td>
                    </tr>
                  );
                })}
          </tbody>
        </table>
        {loading && <span className="sr-only">Loading books…</span>}

        {/* Pagination Navigator - Always Visible */}
        <div className="border-t border-openbook-line/70 bg-paper-50/60 px-4 py-3">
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
                from the system?
              </p>
              <div className="space-y-1.5 rounded-xl border border-openbook-line bg-paper-100/70 p-3.5 text-xs text-openbook-700">
                <div className="flex justify-between">
                  <span className="text-openbook-500">Authors:</span>
                  <span className="max-w-[220px] truncate font-medium text-openbook-900">
                    {bookToDelete.authors && bookToDelete.authors.length > 0
                      ? bookToDelete.authors.join(", ")
                      : "—"}
                  </span>
                </div>
                <div className="flex justify-between">
                  <span className="text-openbook-500">ISBN-13:</span>
                  <span className="font-mono tabular-nums text-openbook-900">
                    {bookToDelete.isbn13 ?? "—"}
                  </span>
                </div>
              </div>
              <p className="text-xs text-openbook-500">
                This action removes the book and all its copies. This cannot be
                undone.
              </p>
            </div>
          )
        }
      />
    </>
  );
}
