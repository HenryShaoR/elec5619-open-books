import { useState } from "react";
import { Link } from "react-router-dom";
import type { BookResponse } from "../../api/admin";

export function BooksPanel({
  books,
  onRemove,
}: {
  books: BookResponse[];
  onRemove: (id: number) => Promise<void>;
}) {
  // Deleting a book is not undoable from this screen, so it asks first.
  const [confirming, setConfirming] = useState<number | null>(null);

  return (
    <section className="mt-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h2 className="font-serif text-2xl font-bold text-openbook-900">Catalogue</h2>
        <Link
          to="/admin/books/add"
          className="inline-flex cursor-pointer items-center gap-2 rounded-lg bg-openbook-600 px-4 py-2 text-sm font-semibold text-white shadow-xs transition-colors hover:bg-openbook-700"
        >
          <svg className="h-4 w-4" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M12 4v16m8-8H4" />
          </svg>
          <span>Add Book</span>
        </Link>
      </div>

      {books.length === 0 ? (
        <p className="mt-8 text-[15px] text-openbook-500">
          Nothing in the catalogue yet.
        </p>
      ) : (
        <div className="mt-6 overflow-x-auto rounded-xl border border-openbook-line bg-white">
          <table className="w-full min-w-[640px] text-left text-[15px]">
            <thead className="border-b border-openbook-line text-xs tracking-wider text-openbook-600">
              <tr>
                <Th>TITLE</Th>
                <Th>AUTHORS</Th>
                <Th>ISBN-13</Th>
                <Th>PRICE</Th>
                <Th />
              </tr>
            </thead>
            <tbody>
              {books.map((book) => (
                <tr key={book.id} className="border-b border-openbook-line/60 last:border-0">
                  <Td className="font-semibold text-openbook-900">{book.title}</Td>
                  <Td>{book.authors.join(", ")}</Td>
                  <Td className="font-mono text-sm">{book.isbn13 ?? "—"}</Td>
                  <Td>{book.price == null ? "—" : `$${Number(book.price).toFixed(2)}`}</Td>
                  <Td className="text-right">
                    {confirming === book.id ? (
                      <span className="flex items-center justify-end gap-2">
                        <button
                          type="button"
                          onClick={() => {
                            setConfirming(null);
                            void onRemove(book.id);
                          }}
                          className="cursor-pointer rounded-lg bg-openbook-badge px-3 py-1.5 text-xs font-bold text-white"
                        >
                          Delete
                        </button>
                        <button
                          type="button"
                          onClick={() => setConfirming(null)}
                          className="cursor-pointer text-xs font-semibold text-openbook-500 hover:underline"
                        >
                          Keep
                        </button>
                      </span>
                    ) : (
                      <button
                        type="button"
                        onClick={() => setConfirming(book.id)}
                        className="cursor-pointer text-sm font-semibold text-openbook-badge hover:underline"
                      >
                        Remove
                      </button>
                    )}
                  </Td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}

function Th({ children }: { children?: React.ReactNode }) {
  return <th className="px-5 py-3 font-semibold">{children}</th>;
}

function Td({ children, className = "" }: { children?: React.ReactNode; className?: string }) {
  return <td className={`px-5 py-3.5 text-openbook-700 ${className}`}>{children}</td>;
}
