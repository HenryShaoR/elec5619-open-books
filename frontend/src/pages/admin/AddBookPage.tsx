import { useEffect, useState, type FormEvent } from "react";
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
  copies: [],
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
  const [showSuccessModal, setShowSuccessModal] = useState(false);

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
      bookType: form.bookType || "PAPERBACK",
      pageNumber: candidate.pageNumber || null,
      description: candidate.description || "",
      coverImage: candidate.coverImage || "",
      publishYear: candidate.publishYear || null,
      publisher: candidate.publisher || null,
      price: (candidate as any).price || null,
      copies: [],
    });
    setFormError("");

    // Smoothly scroll to the form section
    const formElement = document.getElementById("book-details-form");
    if (formElement) {
      formElement.scrollIntoView({ behavior: "smooth" });
    }
  }



  function handleContinueAdding() {
    setShowSuccessModal(false);
    setForm((prev) => ({
      ...prev,
      copies: [],
    }));
    setFormError("");
  }

  function handleBackToConsole() {
    setShowSuccessModal(false);
    navigate("/admin");
  }

  useEffect(() => {
    if (!showSuccessModal) return;
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        handleContinueAdding();
      }
    };
    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, [showSuccessModal]);

  function addCopyRow() {
    setForm((prev) => ({
      ...prev,
      copies: [...prev.copies, { isNew: true, amount: 1, buyPrice: prev.price || 0, rentPrice: null, canBorrow: false }],
    }));
  }

  function removeCopyRow(index: number) {
    setForm((prev) => ({
      ...prev,
      copies: prev.copies.filter((_, i) => i !== index),
    }));
  }

  function updateCopyRow(index: number, field: string, value: any) {
    setForm((prev) => {
      const newCopies = [...prev.copies];
      (newCopies[index] as any)[field] = value;
      // If turning off canBorrow, clear rentPrice
      if (field === "canBorrow" && value === false) {
        newCopies[index].rentPrice = null;
      }
      return { ...prev, copies: newCopies };
    });
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (!selectedCandidate) {
      setFormError("Please select a book from the search results above first.");
      return;
    }

    if (form.copies.length === 0) {
      setFormError("Please add at least one physical copy of the book in Step 3.");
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
        copies: form.copies.map((c: any) => ({
          isNew: c.isNew,
          amount: Math.max(1, parseInt(String(c.amount || 1), 10) || 1),
          buyPrice: c.buyPrice !== "" && c.buyPrice != null ? Number(c.buyPrice) : null,
          rentPrice: c.canBorrow && c.rentPrice !== "" && c.rentPrice != null ? Number(c.rentPrice) : null,
        })),
      };

      await addBook(payload);
      setSuccessBookTitle(payload.title);
      setShowSuccessModal(true);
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
        <div className="mx-auto flex max-w-[1800px] flex-wrap items-center gap-4 px-6 py-4 sm:px-10 lg:px-16">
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
      <main className="mx-auto max-w-[1800px] px-6 py-10 sm:px-10 lg:px-16">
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
                      <div className="flex gap-3.5 items-center">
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

                        <div className="flex min-w-0 flex-1 flex-col items-center text-center">
                          <span
                            className={`inline-block self-center rounded px-2 py-0.5 text-[10px] font-bold ${
                              isFromLocal
                                ? "bg-amber-100 text-amber-900 border border-amber-300"
                                : "bg-openbook-100 text-openbook-700"
                            }`}
                          >
                            {isFromLocal ? "✓ Local Database" : book.provider}
                          </span>
                          <h4 className="mt-1.5 line-clamp-2 font-sans text-sm font-bold text-openbook-900 text-center" title={book.title}>
                            {book.title}
                          </h4>
                          <p className="mt-0.5 line-clamp-1 text-xs text-openbook-600 text-center">
                            {book.authors?.length ? book.authors.join(", ") : "Unknown Author"}
                          </p>

                          <div className="mt-2 text-[11px] text-openbook-500 text-center">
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

                  {formError && (
                    <div className="mt-4 rounded-lg bg-red-50 p-3 text-sm text-openbook-badge">
                      {formError}
                    </div>
                  )}

                  <form
                    onSubmit={handleSubmit}
                    onKeyDown={(e) => {
                      if (e.key === "Enter" && (e.target as HTMLElement).tagName === "INPUT") {
                        e.preventDefault();
                        (e.target as HTMLElement).blur();
                      }
                    }}
                    className="mt-5 grid gap-4 sm:grid-cols-2"
                  >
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
                    <Field label="Reference Price ($ AUD)" locked>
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

                    <div className="sm:col-span-2 mt-6 border-t border-openbook-line pt-6">
                      <div className="flex items-center justify-between">
                        <span className="rounded-full bg-openbook-200 px-2.5 py-0.5 text-xs font-bold text-openbook-800 uppercase tracking-wider">
                          Step 3: Physical Copies
                        </span>
                        <button
                          type="button"
                          onClick={addCopyRow}
                          className="text-xs font-semibold text-openbook-600 hover:text-openbook-800"
                        >
                          + Add Row
                        </button>
                      </div>
                      <p className="mt-1 mb-4 text-xs text-openbook-500">
                        Add the actual physical copies of this book that are available for sale.
                      </p>
                      
                      <div className="space-y-3">
                        {form.copies.length === 0 && (
                          <div className="text-center text-sm text-openbook-400 py-4 border border-dashed border-openbook-300 rounded-lg">
                            No copies added yet. Click "+ Add Row" to add inventory.
                          </div>
                        )}
                        {form.copies.map((copy, idx) => (
                          <div key={idx} className="flex flex-wrap gap-3 items-end justify-center p-3.5 bg-openbook-50 border border-openbook-line rounded-xl">
                            <div className="flex-1 min-w-[120px] text-center">
                              <label className="block text-[10px] font-semibold text-openbook-600 mb-1 text-center">Book Type</label>
                              <select
                                value={copy.isNew ? "true" : "false"}
                                onChange={(e) => updateCopyRow(idx, "isNew", e.target.value === "true")}
                                className="w-full rounded-md border border-openbook-line bg-white px-3 py-1.5 text-sm text-center focus:border-openbook-500 focus:outline-none"
                              >
                                <option value="true">Brand New</option>
                                <option value="false">Used</option>
                              </select>
                            </div>
                            <div className="w-24 text-center">
                              <label className="block text-[10px] font-semibold text-openbook-600 mb-1 text-center">Amount</label>
                              <input
                                type="number"
                                min="1"
                                value={copy.amount ?? ""}
                                onChange={(e) => {
                                  const val = e.target.value;
                                  if (val === "") {
                                    updateCopyRow(idx, "amount", "");
                                  } else {
                                    const num = parseInt(val, 10);
                                    updateCopyRow(idx, "amount", isNaN(num) ? "" : num);
                                  }
                                }}
                                onBlur={() => {
                                  if (!copy.amount || Number(copy.amount) < 1) {
                                    updateCopyRow(idx, "amount", 1);
                                  }
                                }}
                                className="w-full rounded-md border border-openbook-line bg-white px-3 py-1.5 text-sm text-center focus:border-openbook-500 focus:outline-none"
                              />
                            </div>
                            <div className="w-28 text-center">
                              <label className="block text-[10px] font-semibold text-openbook-600 mb-1 text-center">Buy Price ($)</label>
                              <input
                                type="number"
                                min="0"
                                step="0.01"
                                value={copy.buyPrice ?? ""}
                                onChange={(e) => updateCopyRow(idx, "buyPrice", e.target.value)}
                                className="w-full rounded-md border border-openbook-line bg-white px-3 py-1.5 text-sm text-center focus:border-openbook-500 focus:outline-none"
                              />
                            </div>
                            <div className="flex flex-col items-center justify-end w-20 text-center">
                              <label className="block text-[10px] font-semibold text-openbook-600 mb-2 text-center">Can Borrow?</label>
                              <div className="flex justify-center">
                                <input
                                  type="checkbox"
                                  checked={!!copy.canBorrow}
                                  onChange={(e) => updateCopyRow(idx, "canBorrow", e.target.checked)}
                                  className="h-4 w-4 rounded border-openbook-line text-openbook-600 focus:ring-openbook-500 cursor-pointer"
                                />
                              </div>
                            </div>
                            {copy.canBorrow && (
                              <div className="w-28 text-center">
                                <label className="block text-[10px] font-semibold text-openbook-600 mb-1 text-center">Rent Price ($)</label>
                                <input
                                  type="number"
                                  min="0"
                                  step="0.01"
                                  value={copy.rentPrice ?? ""}
                                  onChange={(e) => updateCopyRow(idx, "rentPrice", e.target.value)}
                                  className="w-full rounded-md border border-openbook-line bg-white px-3 py-1.5 text-sm text-center focus:border-openbook-500 focus:outline-none"
                                />
                              </div>
                            )}
                            <div className="flex items-center justify-center p-1.5 mb-0.5">
                              <button
                                type="button"
                                onClick={() => removeCopyRow(idx)}
                                className="text-red-500 hover:text-red-700 cursor-pointer"
                                title="Remove Row"
                              >
                                <svg className="h-5 w-5" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                                  <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M19 7l-.867 12.142A2 2 0 0116.138 21H7.862a2 2 0 01-1.995-1.858L5 7m5 4v6m4-6v6m1-10V4a1 1 0 00-1-1h-4a1 1 0 00-1 1v3M4 7h16" />
                                </svg>
                              </button>
                            </div>
                          </div>
                        ))}
                      </div>
                    </div>

                    <div className="mt-4 flex items-center justify-end gap-3 sm:col-span-2">
                      <Link
                        to="/admin"
                        className="cursor-pointer rounded-xl border border-openbook-line px-5 py-2.5 text-sm font-semibold text-openbook-700 transition hover:bg-openbook-50"
                      >
                        Cancel
                      </Link>
                      <button
                        type="submit"
                        disabled={submitting}
                        className="inline-flex cursor-pointer items-center gap-2 rounded-xl bg-openbook-600 px-6 py-2.5 text-sm font-semibold text-white shadow-sm transition hover:bg-openbook-700 disabled:cursor-not-allowed disabled:bg-openbook-300"
                      >
                        {submitting ? (
                          <>
                            <Spinner />
                            <span>Adding to Catalogue…</span>
                          </>
                        ) : isLocalDb ? (
                          <span>Add Copies</span>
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

      {/* Confirmation Pop-up Window */}
      {showSuccessModal && (
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="success-modal-title"
          className="fixed inset-0 z-50 flex items-center justify-center p-4"
        >
          {/* Backdrop */}
          <div
            className="fixed inset-0 bg-black/40 backdrop-blur-xs transition-opacity"
            onClick={handleContinueAdding}
          />

          {/* Dialog Card */}
          <div className="relative z-10 w-full max-w-md transform overflow-hidden rounded-2xl bg-white p-6 shadow-2xl border border-openbook-line transition-all">
            {/* Top right close button */}
            <button
              type="button"
              onClick={handleContinueAdding}
              aria-label="Close"
              className="absolute top-4 right-4 inline-flex h-8 w-8 items-center justify-center rounded-lg text-openbook-400 hover:bg-openbook-100 hover:text-openbook-700 transition-colors cursor-pointer"
            >
              <svg className="h-4 w-4" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2}>
                <path strokeLinecap="round" strokeLinejoin="round" d="M6 18L18 6M6 6l12 12" />
              </svg>
            </button>

            <div className="flex items-start gap-4">
              <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-green-100 text-green-700">
                <svg className="h-6 w-6" fill="none" viewBox="0 0 24 24" stroke="currentColor" strokeWidth={2.5}>
                  <path strokeLinecap="round" strokeLinejoin="round" d="M5 13l4 4L19 7" />
                </svg>
              </div>

              <div className="flex-1 pr-4">
                <h3 id="success-modal-title" className="text-lg font-bold text-openbook-900">
                  Book Successfully Added!
                </h3>
                <p className="mt-2 text-sm text-openbook-700 leading-relaxed">
                  <span className="font-semibold text-openbook-900">{successBookTitle}</span> has been saved to the bookstore inventory.
                </p>
                <p className="mt-1 text-xs text-openbook-500">
                  Select <span className="font-medium text-openbook-700">Continue Adding</span> to add more copies for this book, or <span className="font-medium text-openbook-700">Back to Console</span> to return to the admin panel.
                </p>
              </div>
            </div>

            <div className="mt-6 flex flex-col-reverse gap-2 sm:flex-row sm:justify-end sm:gap-3 pt-3 border-t border-openbook-line/70">
              <button
                type="button"
                onClick={handleContinueAdding}
                className="cursor-pointer rounded-xl border border-openbook-line bg-white px-5 py-2.5 text-sm font-semibold text-openbook-700 transition hover:bg-openbook-50 text-center"
              >
                Continue Adding
              </button>
              <button
                type="button"
                onClick={handleBackToConsole}
                className="cursor-pointer rounded-xl bg-openbook-600 px-5 py-2.5 text-sm font-semibold text-white shadow-xs transition hover:bg-openbook-700 text-center"
              >
                Back to Console
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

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
