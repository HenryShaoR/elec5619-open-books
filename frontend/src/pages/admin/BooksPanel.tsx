import { useState, type FormEvent } from "react";
import type { BookPayload, BookResponse } from "../../api/admin";

const EMPTY: BookPayload = {
  title: "",
  authors: [],
  isbn13: "",
  isbn10: "",
  price: null,
  bookType: "",
  pageNumber: null,
  description: "",
  coverImage: "",
};

export function BooksPanel({
  books,
  onAdd,
  onRemove,
}: {
  books: BookResponse[];
  onAdd: (payload: BookPayload) => Promise<void>;
  onRemove: (id: number) => Promise<void>;
}) {
  const [open, setOpen] = useState(false);
  const [form, setForm] = useState({ ...EMPTY, authorNames: "" });
  const [submitting, setSubmitting] = useState(false);
  // Deleting a book is not undoable from this screen, so it asks first.
  const [confirming, setConfirming] = useState<number | null>(null);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSubmitting(true);
    try {
      await onAdd({
        ...form,
        title: form.title.trim(),
        // One field, comma separated — a book with three authors should not
        // need three trips to an "add another" button.
        authors: form.authorNames
          .split(",")
          .map((name) => name.trim())
          .filter(Boolean),
      });
      setForm({ ...EMPTY, authorNames: "" });
      setOpen(false);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <section className="mt-6">
      <div className="flex items-center justify-between">
        <h2 className="font-serif text-2xl font-bold text-openbook-900">Catalogue</h2>
        <button
          type="button"
          onClick={() => setOpen((shown) => !shown)}
          className="cursor-pointer rounded-lg bg-openbook-600 px-4 py-2 text-sm font-semibold text-white transition-colors hover:bg-openbook-700"
        >
          {open ? "Cancel" : "Add a book"}
        </button>
      </div>

      {open && (
        <form
          onSubmit={handleSubmit}
          className="mt-5 grid gap-4 rounded-xl border border-openbook-line bg-white p-6 sm:grid-cols-2"
        >
          <Field label="Title" required className="sm:col-span-2">
            <input
              required
              value={form.title}
              onChange={(e) => setForm({ ...form, title: e.target.value })}
              className={inputClass}
            />
          </Field>

          <Field label="Authors" hint="Comma separated" required className="sm:col-span-2">
            <input
              required
              value={form.authorNames}
              onChange={(e) => setForm({ ...form, authorNames: e.target.value })}
              placeholder="Percival Everett, Someone Else"
              className={inputClass}
            />
          </Field>

          <Field label="ISBN-13" hint="13 digits, or leave empty">
            <input
              value={form.isbn13}
              onChange={(e) => setForm({ ...form, isbn13: e.target.value.replace(/\D/g, "") })}
              maxLength={13}
              className={inputClass}
            />
          </Field>

          <Field label="Price">
            <input
              type="number"
              step="0.01"
              min="0"
              value={form.price ?? ""}
              onChange={(e) =>
                setForm({ ...form, price: e.target.value === "" ? null : Number(e.target.value) })
              }
              className={inputClass}
            />
          </Field>

          <Field label="Format">
            <input
              value={form.bookType}
              onChange={(e) => setForm({ ...form, bookType: e.target.value })}
              placeholder="PAPERBACK"
              className={inputClass}
            />
          </Field>

          <Field label="Pages">
            <input
              type="number"
              min="1"
              value={form.pageNumber ?? ""}
              onChange={(e) =>
                setForm({
                  ...form,
                  pageNumber: e.target.value === "" ? null : Number(e.target.value),
                })
              }
              className={inputClass}
            />
          </Field>

          <Field label="Description" className="sm:col-span-2">
            <textarea
              rows={3}
              value={form.description}
              onChange={(e) => setForm({ ...form, description: e.target.value })}
              className={inputClass}
            />
          </Field>

          <div className="sm:col-span-2">
            <button
              type="submit"
              disabled={submitting}
              className="cursor-pointer rounded-lg bg-openbook-600 px-5 py-2.5 text-sm font-semibold text-white transition-colors hover:bg-openbook-700 disabled:cursor-not-allowed disabled:bg-openbook-400"
            >
              {submitting ? "Adding…" : "Add to catalogue"}
            </button>
          </div>
        </form>
      )}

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

const inputClass =
  "w-full rounded-lg border border-openbook-line bg-openbook-50 px-4 py-2.5 text-[15px] text-openbook-900 focus:border-openbook-500 focus:ring-2 focus:ring-openbook-400/40 focus:outline-none";

function Field({
  label,
  hint,
  required,
  className = "",
  children,
}: {
  label: string;
  hint?: string;
  required?: boolean;
  className?: string;
  children: React.ReactNode;
}) {
  return (
    <div className={className}>
      <label className="block text-xs font-semibold tracking-wider text-openbook-600">
        {label}
        {required && <span className="text-openbook-badge"> *</span>}
        {hint && <span className="ml-2 font-normal text-openbook-500">{hint}</span>}
      </label>
      <div className="mt-2">{children}</div>
    </div>
  );
}

function Th({ children }: { children?: React.ReactNode }) {
  return <th className="px-5 py-3 font-semibold">{children}</th>;
}

function Td({ children, className = "" }: { children?: React.ReactNode; className?: string }) {
  return <td className={`px-5 py-3.5 text-openbook-700 ${className}`}>{children}</td>;
}
