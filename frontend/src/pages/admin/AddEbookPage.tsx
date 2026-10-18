import { useState, type FormEvent } from "react";
import { Link } from "react-router-dom";
import { ApiError } from "../../api/auth";
import {
  lookupEbookIsbn,
  uploadEbook,
  type EbookLookupResponse,
  type EbookUploadPayload,
} from "../../api/ebooks";
import { BookUploadTabs } from "../../components/admin/BookUploadTabs";

export default function AddEbookPage() {
  const [isbn, setIsbn] = useState("");
  const [candidate, setCandidate] = useState<EbookLookupResponse | null>(null);
  const [form, setForm] = useState<EbookUploadPayload | null>(null);
  const [authorNames, setAuthorNames] = useState("");
  const [epub, setEpub] = useState<File | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");

  async function search(event: FormEvent) {
    event.preventDefault();
    setError("");
    setSuccess("");
    setCandidate(null);
    setForm(null);
    const cleaned = isbn.replace(/[^0-9Xx]/g, "");
    if (cleaned.length !== 13) {
      setError("Enter a 13-digit eBook ISBN.");
      return;
    }
    setBusy(true);
    try {
      const result = await lookupEbookIsbn(cleaned);
      if (result.format === "PAPER") {
        setError(
          "This ISBN is a paper book. Use the Paper Book tab to add it.",
        );
        return;
      }
      setCandidate(result);
      setAuthorNames(result.authors.join(", "));
      setForm({
        title: result.title,
        authors: result.authors,
        isbn13: result.isbn13 ?? cleaned,
        isbn10: result.isbn10 ?? "",
        pageNumber: result.pageNumber,
        description: result.description ?? "",
        coverImage: result.coverImage ?? "",
        publishYear: result.publishYear,
        publisher: result.publisher,
        buyPrice: null,
        rentPrice: null,
      });
    } catch (failure) {
      setError(
        failure instanceof ApiError && failure.status === 404
          ? "ISBN not found in Open Library or the catalogue."
          : failure instanceof ApiError
            ? failure.message
            : "Could not retrieve book metadata.",
      );
    } finally {
      setBusy(false);
    }
  }

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (!form || !candidate) return;
    if (
      !epub ||
      !epub.name.toLowerCase().endsWith(".epub") ||
      epub.size > 25 * 1024 * 1024
    ) {
      setError("Choose an EPUB file no larger than 25 MB.");
      return;
    }
    if (form.buyPrice == null && form.rentPrice == null) {
      setError("Enter a buy price, a borrow price, or both.");
      return;
    }
    setBusy(true);
    setError("");
    try {
      const saved = await uploadEbook(
        {
          ...form,
          authors: authorNames
            .split(",")
            .map((name) => name.trim())
            .filter(Boolean),
        },
        epub,
      );
      setSuccess(`eBook added: ${saved.title}`);
      setCandidate(null);
      setForm(null);
      setEpub(null);
    } catch (failure) {
      setError(
        failure instanceof ApiError
          ? failure.message
          : "Could not upload eBook.",
      );
    } finally {
      setBusy(false);
    }
  }

  const input =
    "mt-1.5 w-full rounded-xl border border-openbook-line bg-white px-4 py-2.5 text-sm text-openbook-900 focus:border-openbook-600 focus:outline-none";
  return (
    <>
      <Link
        to="/admin"
        className="text-sm font-semibold text-openbook-600 hover:underline"
      >
        ← View Catalogue
      </Link>
      <h1 className="mt-3 text-2xl font-bold tracking-tight text-openbook-900 sm:text-3xl">
        Add eBook to Catalogue
      </h1>
      <BookUploadTabs />

      <section className="mt-8 rounded-2xl border border-openbook-line bg-white p-6 shadow-sm">
        <h2 className="text-lg font-bold text-openbook-900">
          Step 1: Search and Retrieve
        </h2>
        <p className="mt-1 text-sm text-openbook-600">
          Look up the eBook edition by its ISBN-13.
        </p>
        <form onSubmit={search} className="mt-5 flex flex-wrap gap-3">
          <input
            aria-label="eBook ISBN-13"
            value={isbn}
            onChange={(event) => setIsbn(event.target.value)}
            placeholder="ISBN-13"
            className={`${input} mt-0 max-w-md flex-1`}
          />
          <button
            disabled={busy}
            className="rounded-xl bg-openbook-600 px-6 py-2.5 text-sm font-semibold text-white disabled:opacity-50"
          >
            Search
          </button>
        </form>
        {candidate && (
          <div className="mt-5 flex gap-4 rounded-xl border border-openbook-line bg-openbook-50 p-4">
            {candidate.coverImage && (
              <img
                src={candidate.coverImage}
                alt=""
                className="h-28 w-20 rounded object-cover"
              />
            )}
            <div>
              <p className="font-semibold text-openbook-900">
                {candidate.title}
              </p>
              <p className="text-sm text-openbook-600">
                {candidate.authors.join(", ")}
              </p>
              <p className="mt-2 text-xs text-openbook-500">
                {candidate.provider} · {candidate.format ?? "UNKNOWN"}
              </p>
            </div>
          </div>
        )}
        {candidate?.format === "UNKNOWN" && (
          <p className="mt-3 text-sm text-amber-800">
            Open Library did not identify the format. Confirm this ISBN belongs
            to the EPUB edition before uploading.
          </p>
        )}
      </section>

      {form && (
        <form onSubmit={submit} className="mt-6 space-y-6">
          <section className="rounded-2xl border border-openbook-line bg-white p-6 shadow-sm">
            <h2 className="text-lg font-bold text-openbook-900">
              Step 2: Detail Confirmation
            </h2>
            <div className="mt-4 grid gap-4 md:grid-cols-2">
              <label className="text-sm font-semibold text-openbook-700">
                Title *
                <input
                  required
                  maxLength={200}
                  value={form.title}
                  onChange={(event) =>
                    setForm({ ...form, title: event.target.value })
                  }
                  className={input}
                />
              </label>
              <label className="text-sm font-semibold text-openbook-700">
                Authors (comma separated)
                <input
                  value={authorNames}
                  onChange={(event) => setAuthorNames(event.target.value)}
                  className={input}
                />
              </label>
              <label className="text-sm font-semibold text-openbook-700">
                ISBN-13
                <input
                  readOnly
                  value={form.isbn13}
                  className={`${input} bg-openbook-100`}
                />
              </label>
              <label className="text-sm font-semibold text-openbook-700">
                Publisher
                <input
                  value={form.publisher ?? ""}
                  onChange={(event) =>
                    setForm({ ...form, publisher: event.target.value })
                  }
                  className={input}
                />
              </label>
              <label className="text-sm font-semibold text-openbook-700 md:col-span-2">
                Description
                <textarea
                  rows={3}
                  value={form.description}
                  onChange={(event) =>
                    setForm({ ...form, description: event.target.value })
                  }
                  className={input}
                />
              </label>
            </div>
          </section>

          <section className="rounded-2xl border border-openbook-line bg-white p-6 shadow-sm">
            <h2 className="text-lg font-bold text-openbook-900">
              Step 3: eBook File and Prices
            </h2>
            <p className="mt-1 text-sm text-openbook-600">
              No condition or stock count applies to an eBook.
            </p>
            <div className="mt-4 grid gap-4 md:grid-cols-2">
              <label className="text-sm font-semibold text-openbook-700">
                Buy price (AUD)
                <input
                  type="number"
                  min="0"
                  step="0.01"
                  value={form.buyPrice ?? ""}
                  onChange={(event) =>
                    setForm({
                      ...form,
                      buyPrice:
                        event.target.value === ""
                          ? null
                          : Number(event.target.value),
                    })
                  }
                  className={input}
                />
              </label>
              <label className="text-sm font-semibold text-openbook-700">
                Borrow price (AUD)
                <input
                  type="number"
                  min="0"
                  step="0.01"
                  value={form.rentPrice ?? ""}
                  onChange={(event) =>
                    setForm({
                      ...form,
                      rentPrice:
                        event.target.value === ""
                          ? null
                          : Number(event.target.value),
                    })
                  }
                  className={input}
                />
              </label>
              <label className="text-sm font-semibold text-openbook-700 md:col-span-2">
                EPUB file *
                <input
                  type="file"
                  accept=".epub,application/epub+zip"
                  required
                  onChange={(event) => setEpub(event.target.files?.[0] ?? null)}
                  className={input}
                />
              </label>
            </div>
            <button
              disabled={busy}
              className="mt-6 rounded-xl bg-openbook-600 px-6 py-3 text-sm font-semibold text-white disabled:opacity-50"
            >
              {busy ? "Uploading…" : "Add eBook"}
            </button>
          </section>
        </form>
      )}
      {error && (
        <p
          role="alert"
          className="mt-5 rounded-xl bg-red-50 p-4 text-sm text-red-700"
        >
          {error}
        </p>
      )}
      {success && (
        <p
          role="status"
          className="mt-5 rounded-xl bg-green-50 p-4 text-sm text-green-800"
        >
          {success}
        </p>
      )}
    </>
  );
}
