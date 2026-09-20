import { useState, type FormEvent } from "react";
import { Link, Navigate, useNavigate } from "react-router-dom";
import { Logo } from "../../components/Logo";
import { useAuth } from "../../hooks/useAuth";
import {
  addBook,
  searchExternalBooks,
  type BookCandidate,
  type BookPayload,
} from "../../api/admin";
import { ApiError } from "../../api/auth";

const EMPTY_FORM: BookPayload & { authorNames: string } = {
  title: "",
  authors: [],
  authorNames: "",
  isbn13: "",
  isbn10: "",
  price: null,
  bookType: "PAPERBACK",
  pageNumber: null,
  description: "",
  coverImage: "",
  publishYear: null,
  publisher: null,
};

export default function AddBookPage() {
  const { user, signOut } = useAuth();
  const navigate = useNavigate();

  // Search state
  const [searchQuery, setSearchQuery] = useState("");
  const [searching, setSearching] = useState(false);
  const [candidates, setCandidates] = useState<BookCandidate[]>([]);
  const [searchError, setSearchError] = useState("");
  const [selectedCandidate, setSelectedCandidate] = useState<BookCandidate | null>(null);

  // Form state
  const [form, setForm] = useState(EMPTY_FORM);
  const [submitting, setSubmitting] = useState(false);
  const [formError, setFormError] = useState("");
  const [successBookTitle, setSuccessBookTitle] = useState<string | null>(null);

  if (!user) return <Navigate to="/admin/login" replace />;
  if (user.role !== "ADMIN") return <Navigate to="/" replace />;

  async function handleSearch(e?: FormEvent) {
    if (e) e.preventDefault();
    const query = searchQuery.trim();
    if (!query) return;

    const cleanQuery = query.replace(/[^0-9Xx]/g, "");
    if (cleanQuery.length !== 10 && cleanQuery.length !== 13) {
      setSearchError("Please enter a valid 10-digit or 13-digit ISBN.");
      return;
    }

    setSearching(true);
    setSearchError("");
    setSelectedCandidate(null);

    try {
      // Backend prioritizes local database for ISBNs before querying OpenLibrary
      const results = await searchExternalBooks(query, 12);
      setCandidates(results);
      if (results.length === 0) {
        setSearchError(`No books found for "${query}".`);
      }
    } catch (err) {
      setSearchError(err instanceof ApiError ? err.message : "Failed to retrieve book. Check connection.");
    } finally {
      setSearching(false);
    }
  }

  function handleSelect(candidate: BookCandidate) {
    setSelectedCandidate(candidate);
    setForm({
      title: candidate.title || "",
      authors: candidate.authors || [],
      authorNames: (candidate.authors || []).join(", "),
      isbn13: candidate.isbn13 || "",
      isbn10: candidate.isbn10 || "",
      price: null,
      bookType: form.bookType || "PAPERBACK",
      pageNumber: candidate.pageNumber || null,
      description: candidate.description || "",
      coverImage: candidate.coverImage || "",
      publishYear: candidate.publishYear || null,
      publisher: candidate.publisher || null,
      price: (candidate as any).price || null,
    });
    setFormError("");

    // Smoothly scroll to the form section
    const formElement = document.getElementById("book-details-form");
    if (formElement) {
      formElement.scrollIntoView({ behavior: "smooth" });
    }
  }

  function handleResetForm() {
    setSelectedCandidate(null);
    setForm(EMPTY_FORM);
    setFormError("");
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (!selectedCandidate) {
      setFormError("Please select a book from the search results above first.");
      return;
    }

    if (selectedCandidate.provider === "Local Database") {
      setFormError("This book already exists in your local catalogue. Duplicate ISBNs cannot be added.");
      return;
    }

    setSubmitting(true);
    setFormError("");

    const authorList = form.authorNames
      .split(",")
      .map((a) => a.trim())
      .filter(Boolean);

    if (authorList.length === 0) {
      setFormError("Book candidate must have at least one author.");
      setSubmitting(false);
      return;
    }

    try {
      const payload: BookPayload = {
        title: form.title.trim(),
        authors: authorList,
        isbn13: form.isbn13.trim(),
        isbn10: form.isbn10.trim(),
        price: form.price != null ? Number(form.price) : null,
        bookType: form.bookType.trim() || "PAPERBACK",
        pageNumber: form.pageNumber != null ? Number(form.pageNumber) : null,
        description: form.description.trim(),
        coverImage: form.coverImage.trim(),
        publishYear: form.publishYear,
        publisher: form.publisher,
      };

      await addBook(payload);
      setSuccessBookTitle(payload.title);
    } catch (err) {
      setFormError(err instanceof ApiError ? err.message : "Failed to add book to catalogue.");
    } finally {
      setSubmitting(false);
    }
  }

  const isLocalDb = selectedCandidate?.provider === "Local Database";

  return (
    <div className="min-h-screen bg-openbook-50 pb-16">
      {/* Top Navigation */}
      <header className="border-b border-openbook-line bg-white shadow-xs">
        <div className="mx-auto flex max-w-[1200px] flex-wrap items-center gap-4 px-6 py-4">
          <Logo />
          <span className="rounded-full bg-openbook-100 px-3 py-1 text-[11px] font-bold tracking-[0.15em] text-openbook-700">
            ADMIN
          </span>

          <div className="ml-auto flex items-center gap-4">
            <span className="text-sm text-openbook-600">{user.email}</span>
            <button
              type="button"
              onClick={() => {
                void signOut().then(() => navigate("/admin/login", { replace: true }));
              }}
              className="cursor-pointer rounded-lg border border-openbook-600 px-3.5 py-1.5 text-xs font-semibold text-openbook-600 transition-colors hover:bg-openbook-100"
            >
              Sign out
            </button>
          </div>
        </div>
      </header>

      {/* Main Container */}
      <main className="mx-auto max-w-[1200px] px-6 py-8">
        <div>
          <Link
            to="/admin"
            className="inline-flex items-center gap-1.5 text-sm font-semibold text-openbook-600 hover:text-openbook-800 hover:underline"
          >
            <span>←</span>
            <span>View Catalogue</span>
          </Link>
        </div>

        {/* Title */}
        <div className="mt-3">
          <h1 className="font-sans text-2xl sm:text-3xl font-bold tracking-tight text-openbook-900">
            Add Book to Catalogue
          </h1>
        </div>

        {/* Success Modal / Banner */}
        {successBookTitle && (
          <div className="mt-6 rounded-xl border border-openbook-400 bg-openbook-100 p-6 shadow-sm">
            <div className="flex flex-col gap-4 sm:flex-row sm:items-center sm:justify-between">
              <div>
                <div className="flex items-center gap-2">
                  <span className="flex h-6 w-6 items-center justify-center rounded-full bg-openbook-600 text-sm text-white">
                    ✓
                  </span>
                  <h3 className="font-sans text-lg font-bold text-openbook-900">
                    Book successfully added!
                  </h3>
                </div>
                <p className="mt-1 text-sm text-openbook-700">
                  <span className="font-semibold">{successBookTitle}</span> is now listed in the bookstore catalogue.
                </p>
              </div>
              <div className="flex items-center gap-3">
                <button
                  type="button"
                  onClick={() => {
                    setSuccessBookTitle(null);
                    handleResetForm();
                  }}
                  className="cursor-pointer rounded-lg border border-openbook-600 bg-white px-4 py-2 text-sm font-semibold text-openbook-700 transition hover:bg-openbook-50"
                >
                  Add Another Book
                </button>
                <Link
                  to="/admin"
                  className="cursor-pointer rounded-lg bg-openbook-600 px-4 py-2 text-sm font-semibold text-white transition hover:bg-openbook-700"
                >
                  View Catalogue
                </Link>
              </div>
            </div>
          </div>
        )}

        {/* Step 1: Search Books */}
        <section className="mt-8 rounded-2xl border border-openbook-line bg-white p-6 shadow-xs">
          <div className="flex flex-wrap items-center justify-between gap-2 border-b border-openbook-line pb-4">
            <div>
              <span className="rounded-full bg-openbook-200 px-2.5 py-0.5 text-xs font-bold text-openbook-800 uppercase tracking-wider">
                Step 1: Search and Retrieve
              </span>
            </div>
            <span className="text-xs font-medium text-openbook-500">
              Powered by <span className="font-semibold text-openbook-700">OpenLibrary</span>
            </span>
          </div>

          <form onSubmit={handleSearch} className="mt-5 flex flex-col gap-3 sm:flex-row">
            <div className="relative flex-1">
              <input
                type="text"
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                placeholder="Enter ISBN-10 or ISBN-13..."
                className="w-full rounded-xl border border-openbook-line bg-openbook-50 px-4 py-3 text-[15px] text-openbook-900 placeholder-openbook-400 focus:border-openbook-500 focus:bg-white focus:ring-2 focus:ring-openbook-400/40 focus:outline-none"
              />
              {searchQuery && (
                <button
                  type="button"
                  onClick={() => setSearchQuery("")}
                  className="absolute right-3.5 top-1/2 -translate-y-1/2 text-xs font-semibold text-openbook-400 hover:text-openbook-700"
                >
                  Clear
                </button>
              )}
            </div>
            <button
              type="submit"
              disabled={searching || !searchQuery.trim()}
              className="inline-flex cursor-pointer items-center justify-center gap-2 rounded-xl bg-openbook-600 px-6 py-3 text-sm font-semibold text-white shadow-sm transition hover:bg-openbook-700 disabled:cursor-not-allowed disabled:bg-openbook-300"
            >
              {searching ? (
                <>
                  <Spinner />
                  <span>Searching…</span>
                </>
              ) : (
                <>
                  <svg className="h-4 w-4" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                    <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M21 21l-6-6m2-5a7 7 0 11-14 0 7 7 0 0114 0z" />
                  </svg>
                  <span>Search ISBN</span>
                </>
              )}
            </button>
          </form>

          {searchError && (
            <p className="mt-3 text-sm text-openbook-badge">{searchError}</p>
          )}

          {/* Search Results Grid */}
          {candidates.length > 0 && (
            <div className="mt-6">
              <div className="mb-3 flex items-center justify-between text-xs text-openbook-600">
                <span className="font-semibold uppercase tracking-wider">
                  Found {candidates.length} candidate(s)
                </span>
                <span>Select a book below to proceed</span>
              </div>

              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
                {candidates.map((book, idx) => {
                  const isSelected = selectedCandidate === book;
                  const isFromLocal = book.provider === "Local Database";

                  return (
                    <div
                      key={idx}
                      className={`flex flex-col justify-between rounded-xl border p-4 transition ${
                        isSelected
                          ? "border-openbook-600 bg-openbook-50 shadow-sm ring-2 ring-openbook-600"
                          : "border-openbook-line bg-white hover:border-openbook-300 hover:shadow-xs"
                      }`}
                    >
                      <div className="flex gap-3.5">
                        <div className="h-28 w-20 shrink-0 overflow-hidden rounded-md border border-openbook-line/70 bg-openbook-100 shadow-xs">
                          {book.coverImage ? (
                            <img
                              src={book.coverImage}
                              alt={book.title}
                              className="h-full w-full object-cover"
                              loading="lazy"
                              onError={(e) => {
                                (e.target as HTMLElement).style.display = "none";
                              }}
                            />
                          ) : (
                            <div className="flex h-full w-full items-center justify-center p-2 text-center text-[10px] text-openbook-400">
                              No Cover
                            </div>
                          )}
                        </div>

                        <div className="flex min-w-0 flex-1 flex-col">
                          <span
                            className={`inline-block self-start rounded px-2 py-0.5 text-[10px] font-bold ${
                              isFromLocal
                                ? "bg-amber-100 text-amber-900 border border-amber-300"
                                : "bg-openbook-100 text-openbook-700"
                            }`}
                          >
                            {isFromLocal ? "✓ Local Database" : book.provider}
                          </span>
                          <h4 className="mt-1.5 line-clamp-2 font-sans text-sm font-bold text-openbook-900" title={book.title}>
                            {book.title}
                          </h4>
                          <p className="mt-0.5 line-clamp-1 text-xs text-openbook-600">
                            {book.authors?.length ? book.authors.join(", ") : "Unknown Author"}
                          </p>

                          <div className="mt-2 text-[11px] text-openbook-500">
                            {book.publishYear && <div>Year: {book.publishYear}</div>}
                            {book.isbn13 && <div className="font-mono text-[10px]">ISBN: {book.isbn13}</div>}
                            {book.pageNumber && <div>Pages: {book.pageNumber}</div>}
                          </div>
                        </div>
                      </div>

                      <button
                        type="button"
                        onClick={() => handleSelect(book)}
                        className={`mt-4 inline-flex w-full cursor-pointer items-center justify-center rounded-lg px-3 py-2 text-xs font-semibold transition ${
                          isSelected
                            ? "bg-openbook-700 text-white"
                            : isFromLocal
                            ? "bg-amber-50 text-amber-900 border border-amber-300 hover:bg-amber-100"
                            : "bg-openbook-100 text-openbook-800 hover:bg-openbook-200"
                        }`}
                      >
                        {isSelected
                          ? "✓ Selected Book"
                          : isFromLocal
                          ? "Inspect Local Book"
                          : "Select This Book"}
                      </button>
                    </div>
                  );
                })}
              </div>
            </div>
          )}
        </section>

        {/* Step 2: Book Details & Configuration (Requires selection) */}
        <section id="book-details-form" className="mt-8">
          <div className="grid grid-cols-1 gap-8 lg:grid-cols-3">
            {/* Form Column */}
            <div className="rounded-2xl border border-openbook-line bg-white p-6 shadow-xs lg:col-span-2">
              <div className="flex flex-wrap items-center justify-between gap-2 border-b border-openbook-line pb-4">
                <div>
                  <span className="rounded-full bg-openbook-200 px-2.5 py-0.5 text-xs font-bold text-openbook-800 uppercase tracking-wider">
                    Step 2: Detail Confirmation
                  </span>
                </div>
                {selectedCandidate && (
                  <button
                    type="button"
                    onClick={handleResetForm}
                    className="cursor-pointer text-xs font-medium text-openbook-500 hover:text-openbook-700 hover:underline"
                  >
                    Deselect Book
                  </button>
                )}
              </div>

              {!selectedCandidate ? (
                /* Empty state when no book has been selected yet */
                <div className="my-12 flex flex-col items-center justify-center text-center">
                  <div className="flex h-14 w-14 items-center justify-center rounded-full bg-openbook-100 text-openbook-600">
                    <svg className="h-7 w-7" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                      <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M12 6.253v13m0-13C10.832 5.477 9.246 5 7.5 5S4.168 5.477 3 6.253v13C4.168 18.477 5.754 18 7.5 18s3.332.477 4.5 1.253m0-13C13.168 5.477 14.754 5 16.5 5c1.747 0 3.332.477 4.5 1.253v13C19.832 18.477 18.247 18 16.5 18c-1.746 0-3.332.477-4.5 1.253" />
                    </svg>
                  </div>
                  <h3 className="mt-4 font-sans text-lg font-bold text-openbook-900">
                    Select a Book Candidate Above
                  </h3>
                  <p className="mt-1.5 max-w-md text-sm text-openbook-600">
                    To maintain metadata accuracy, books must be selected from the retrieved search results. The book's official title, authors, and ISBN will be locked from editing.
                  </p>
                </div>
              ) : (
                /* Book Details Form with Locked Metadata */
                <div>
                  {isLocalDb && (
                    <div className="mt-4 rounded-xl border border-amber-300 bg-amber-50 p-4 text-xs text-amber-900 shadow-xs">
                      <div className="flex items-center gap-2">
                        <span className="flex h-5 w-5 items-center justify-center rounded-full bg-amber-600 text-white font-bold text-[10px]">
                          !
                        </span>
                        <span className="font-bold text-sm">Already in Local Catalogue</span>
                      </div>
                      <p className="mt-1 text-amber-800">
                        This edition was retrieved from your local database (`book_edition`). It cannot be added again with the same ISBN.
                      </p>
                      <div className="mt-3">
                        <Link
                          to="/admin"
                          className="inline-flex items-center gap-1 font-semibold text-amber-900 underline hover:text-amber-950"
                        >
                          <span>Go to Catalogue View</span>
                          <span>→</span>
                        </Link>
                      </div>
                    </div>
                  )}

                  {formError && (
                    <div className="mt-4 rounded-lg bg-red-50 p-3 text-sm text-openbook-badge">
                      {formError}
                    </div>
                  )}

                  <form onSubmit={handleSubmit} className="mt-5 grid gap-4 sm:grid-cols-2">
                    {/* Locked Title */}
                    <Field label="Book Title" required locked className="sm:col-span-2">
                      <input
                        readOnly
                        type="text"
                        value={form.title}
                        className={lockedInputClass}
                      />
                    </Field>

                    {/* Locked Authors */}
                    <Field label="Authors" required locked className="sm:col-span-2">
                      <input
                        readOnly
                        type="text"
                        value={form.authorNames}
                        className={lockedInputClass}
                      />
                    </Field>

                    {/* Locked ISBN-13 */}
                    <Field label="ISBN-13" locked>
                      <input
                        readOnly
                        type="text"
                        value={form.isbn13 || "—"}
                        className={lockedInputClass}
                      />
                    </Field>

                    {/* Locked ISBN-10 */}
                    <Field label="ISBN-10" locked>
                      <input
                        readOnly
                        type="text"
                        value={form.isbn10 || "—"}
                        className={lockedInputClass}
                      />
                    </Field>

                    {/* Locked Price */}
                    <Field label="Catalogue Price ($ AUD)" locked>
                      <input
                        readOnly
                        type="text"
                        value={form.price != null ? form.price : ""}
                        className={lockedInputClass}
                      />
                    </Field>

                    {/* Locked Format */}
                    <Field label="Format / Book Type" locked>
                      <input
                        readOnly
                        type="text"
                        value={form.bookType || "—"}
                        className={lockedInputClass}
                      />
                    </Field>

                    {/* Locked Page Count */}
                    <Field label="Page Count" locked>
                      <input
                        readOnly
                        type="text"
                        value={form.pageNumber ?? "—"}
                        className={lockedInputClass}
                      />
                    </Field>

                    {/* Locked Publisher */}
                    <Field label="Publisher" locked>
                      <input
                        readOnly
                        type="text"
                        value={form.publisher || "—"}
                        className={lockedInputClass}
                      />
                    </Field>

                    {/* Locked Publish Date (Year) */}
                    <Field label="Publish Date" locked>
                      <input
                        readOnly
                        type="text"
                        value={form.publishYear || "—"}
                        className={lockedInputClass}
                      />
                    </Field>

                    {/* Locked Description */}
                    <Field label="Description / Synopsis" locked className="sm:col-span-2">
                      <textarea
                        readOnly
                        rows={4}
                        value={form.description || "No synopsis available from provider."}
                        className={lockedInputClass}
                      />
                    </Field>

                    <div className="mt-2 flex items-center justify-end gap-3 sm:col-span-2">
                      <Link
                        to="/admin"
                        className="cursor-pointer rounded-xl border border-openbook-line px-5 py-2.5 text-sm font-semibold text-openbook-700 transition hover:bg-openbook-50"
                      >
                        Cancel
                      </Link>
                      <button
                        type="submit"
                        disabled={submitting || isLocalDb}
                        className="inline-flex cursor-pointer items-center gap-2 rounded-xl bg-openbook-600 px-6 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-openbook-700 disabled:cursor-not-allowed disabled:bg-openbook-300"
                      >
                        {submitting ? (
                          <>
                            <Spinner />
                            <span>Adding to Catalogue…</span>
                          </>
                        ) : isLocalDb ? (
                          <span>Already In Catalogue</span>
                        ) : (
                          <span>Add to Catalogue</span>
                        )}
                      </button>
                    </div>
                  </form>
                </div>
              )}
            </div>

            {/* Live Preview Card */}
            <div className="flex flex-col gap-4">
              <div className="sticky top-6 rounded-2xl border border-openbook-line bg-white p-6 shadow-xs">
                <h3 className="border-b border-openbook-line pb-3 font-sans text-lg font-bold text-openbook-900">
                  Storefront Preview
                </h3>
                <p className="mt-1 text-xs text-openbook-500">
                  How this edition will appear to bookstore customers.
                </p>

                <div className="mt-5 overflow-hidden rounded-xl border border-openbook-line bg-openbook-50 p-4">
                  <div className="mx-auto flex h-48 w-32 items-center justify-center overflow-hidden rounded-md border border-openbook-line bg-white shadow-md">
                    {form.coverImage ? (
                      <img
                        src={form.coverImage}
                        alt="Preview"
                        className="h-full w-full object-cover"
                        onError={(e) => {
                          (e.target as HTMLElement).style.display = "none";
                        }}
                      />
                    ) : (
                      <div className="p-3 text-center text-xs text-openbook-400">
                        Cover Preview
                      </div>
                    )}
                  </div>

                  <div className="mt-4 text-center">
                    <span className="inline-block rounded-full bg-openbook-200 px-2.5 py-0.5 text-[11px] font-bold text-openbook-800">
                      {form.bookType || "BOOK"}
                    </span>
                    <h4 className="mt-2 font-sans text-base font-bold text-openbook-900 line-clamp-2">
                      {form.title || "Select a book to preview"}
                    </h4>
                    <p className="mt-1 text-xs text-openbook-600 line-clamp-1">
                      {form.authorNames || "Author(s)"}
                    </p>

                    <div className="mt-3 flex items-center justify-center gap-2">
                      <span className="font-sans text-lg font-bold text-openbook-900">
                        {form.price != null ? `$${Number(form.price).toFixed(2)}` : "—"}
                      </span>
                    </div>

                    {form.isbn13 && (
                      <div className="mt-2 font-mono text-[11px] text-openbook-500">
                        ISBN-13: {form.isbn13}
                      </div>
                    )}
                  </div>
                </div>
              </div>
            </div>
          </div>
        </section>
      </main>
    </div>
  );
}

const inputClass =
  "w-full rounded-xl border border-openbook-line bg-openbook-50 px-4 py-2.5 text-[14px] text-openbook-900 placeholder-openbook-400 focus:border-openbook-500 focus:bg-white focus:ring-2 focus:ring-openbook-400/40 focus:outline-none";

const lockedInputClass =
  "w-full rounded-xl border border-openbook-line bg-openbook-100/60 px-4 py-2.5 text-[14px] text-openbook-800 cursor-not-allowed select-none focus:outline-none";

function Field({
  label,
  hint,
  required,
  locked,
  className = "",
  children,
}: {
  label: string;
  hint?: string;
  required?: boolean;
  locked?: boolean;
  className?: string;
  children: React.ReactNode;
}) {
  return (
    <div className={className}>
      <div className="flex items-center justify-between">
        <label className="block text-xs font-semibold tracking-wider text-openbook-700">
          {label}
          {required && <span className="text-openbook-badge"> *</span>}
          {hint && <span className="ml-2 font-normal text-openbook-500">({hint})</span>}
        </label>
        {locked && (
          <span className="flex items-center gap-1 text-[10px] font-semibold text-openbook-500">
            <svg className="h-3 w-3" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M12 15v2m-6 4h12a2 2 0 002-2v-6a2 2 0 00-2-2H6a2 2 0 00-2 2v6a2 2 0 002 2zm10-10V7a4 4 0 00-8 0v4h8z" />
            </svg>
            <span>Locked</span>
          </span>
        )}
      </div>
      <div className="mt-1.5">{children}</div>
    </div>
  );
}

function Spinner() {
  return (
    <svg className="h-4 w-4 animate-spin text-current" viewBox="0 0 24 24" fill="none">
      <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4" />
      <path
        className="opacity-75"
        fill="currentColor"
        d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4zm2 5.291A7.962 7.962 0 014 12H0c0 3.042 1.135 5.824 3 7.938l3-2.647z"
      />
    </svg>
  );
}
