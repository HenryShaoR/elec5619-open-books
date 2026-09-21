import { useState } from "react";
import { Link } from "react-router-dom";
import type { BookResponse } from "../../api/admin";
import { ConfirmModal } from "../../components/ConfirmModal";

export function BooksPanel({
  books,
  onRemove,
}: {
  books: BookResponse[];
  onRemove: (id: number) => Promise<void>;
}) {
  const [bookToDelete, setBookToDelete] = useState<BookResponse | null>(null);
  const [deleting, setDeleting] = useState(false);

  const handleConfirmDelete = async () => {
    if (!bookToDelete) return;
    setDeleting(true);
    try {
      await onRemove(bookToDelete.id);
      setBookToDelete(null);
    } finally {
      setDeleting(false);
    }
  };

  return (
    <section className="mt-6 max-w-[1150px] mx-auto">
      <div className="flex flex-wrap items-center justify-between gap-4 pb-2">
        <div>
          <h2 className="font-serif text-2xl font-bold text-openbook-900">Category List</h2>
          <p className="mt-1 text-sm text-openbook-600">
            All registered book titles and editions catalogue in the system.
          </p>
        </div>
        <div className="flex items-center gap-3">
          <Link
            to="/admin/books/add"
            className="inline-flex cursor-pointer items-center gap-2 rounded-xl bg-openbook-600 px-4 py-2.5 text-sm font-semibold text-white shadow-xs transition hover:bg-openbook-700"
          >
            <svg className="h-4 w-4" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M12 4v16m8-8H4" />
            </svg>
            <span>Add Book</span>
          </Link>
        </div>
      </div>

      {books.length === 0 ? (
        <div className="mt-6 rounded-2xl border border-dashed border-openbook-line bg-white/70 p-12 text-center">
          <svg
            className="mx-auto h-12 w-12 text-openbook-300"
            fill="none"
            viewBox="0 0 24 24"
            stroke="currentColor"
          >
            <path
              strokeLinecap="round"
              strokeLinejoin="round"
              strokeWidth={1.5}
              d="M12 6.253v13m0-13C10.832 5.477 9.246 5 7.5 5S4.168 5.477 3 6.253v13C4.168 18.477 5.754 18 7.5 18s3.332.477 4.5 1.253m0-13C13.168 5.477 14.754 5 16.5 5c1.747 0 3.332.477 4.5 1.253v13C19.832 18.477 18.247 18 16.5 18c-1.746 0-3.332.477-4.5 1.253"
            />
          </svg>
          <p className="mt-3 text-base font-semibold text-openbook-800">No book categories in catalogue</p>
          <p className="mt-1 text-sm text-openbook-500">
            Use the "Add Book" button to import or create book editions.
          </p>
        </div>
      ) : (
        <div className="mt-6 overflow-hidden rounded-2xl border border-openbook-line bg-white shadow-xs">
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse text-[14px]">
              <thead className="border-b border-openbook-line bg-openbook-50/60 text-[11px] font-bold uppercase tracking-wider text-openbook-600">
                <tr>
                  <th className="px-5 py-3.5 text-left font-semibold">Title</th>
                  <th className="px-5 py-3.5 text-left font-semibold">Authors</th>
                  <th className="w-[150px] px-3 py-3.5 text-center font-semibold whitespace-nowrap">ISBN-13</th>
                  <th className="w-[110px] px-3 py-3.5 text-center font-semibold whitespace-nowrap">Price</th>
                  <th className="w-[60px] px-2 py-3.5" />
                </tr>
              </thead>
              <tbody className="divide-y divide-openbook-line/50">
                {books.map((book) => (
                  <tr
                    key={book.id}
                    className="transition-colors hover:bg-openbook-50/40"
                  >
                    <td className="px-5 py-3.5 text-left font-semibold text-openbook-900 leading-snug">
                      {book.title}
                    </td>
                    <td className="px-5 py-3.5 text-left text-openbook-700">
                      {book.authors && book.authors.length > 0 ? book.authors.join(", ") : "—"}
                    </td>
                    <td className="px-3 py-3.5 text-center font-mono text-xs text-openbook-700 whitespace-nowrap">
                      {book.isbn13 ?? "—"}
                    </td>
                    <td className="px-3 py-3.5 text-center font-medium text-openbook-800 whitespace-nowrap">
                      {book.price == null ? "—" : `$${Number(book.price).toFixed(2)}`}
                    </td>
                    <td className="px-2 py-3.5 text-center whitespace-nowrap">
                      <button
                        type="button"
                        onClick={() => setBookToDelete(book)}
                        title="Delete book"
                        aria-label="Delete book"
                        className="inline-flex h-8 w-8 items-center justify-center rounded-lg text-red-600 transition-colors hover:bg-red-50 hover:text-red-700 focus:outline-none focus:ring-2 focus:ring-red-400 cursor-pointer"
                      >
                        <svg
                          className="h-4 w-4"
                          fill="none"
                          viewBox="0 0 24 24"
                          stroke="currentColor"
                          strokeWidth={2.5}
                        >
                          <path strokeLinecap="round" strokeLinejoin="round" d="M6 18L18 6M6 6l12 12" />
                        </svg>
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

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
                <span className="font-semibold text-openbook-900">{bookToDelete.title}</span> from the catalogue?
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
                  <span className="font-mono text-openbook-900">{bookToDelete.isbn13 ?? "—"}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-openbook-500">Price:</span>
                  <span className="font-medium text-openbook-900">
                    {bookToDelete.price == null ? "—" : `$${Number(bookToDelete.price).toFixed(2)}`}
                  </span>
                </div>
              </div>
              <p className="text-xs text-openbook-500">
                This action removes the title and its catalogue category. This cannot be undone.
              </p>
            </div>
          )
        }
      />
    </section>
  );
}
