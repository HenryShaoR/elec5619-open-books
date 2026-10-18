import { useEffect, useState, type FormEvent } from "react";
import { Link } from "react-router-dom";
import { BookOpen, Search, Tag } from "lucide-react";
import { ApiError } from "../api/auth";
import {
  fetchMyListings,
  lookupSellBook,
  publishListing,
  withdrawListing,
  type SellCandidate,
  type SellListing,
} from "../api/sell";
import { ConfirmModal } from "../components/ConfirmModal";
import { useAuth } from "../hooks/useAuth";

const money = new Intl.NumberFormat("en-AU", {
  style: "currency",
  currency: "AUD",
});

function errorMessage(error: unknown, fallback: string): string {
  return error instanceof ApiError ? error.message : fallback;
}

export default function SellPage() {
  const { user } = useAuth();
  const accountId = user?.id;
  const [isbn, setIsbn] = useState("");
  const [candidate, setCandidate] = useState<SellCandidate | null>(null);
  const [price, setPrice] = useState("");
  const [isNew, setIsNew] = useState(false);
  const [listings, setListings] = useState<SellListing[]>([]);
  const [loadingListings, setLoadingListings] = useState(true);
  const [lookingUp, setLookingUp] = useState(false);
  const [publishing, setPublishing] = useState(false);
  const [withdrawingId, setWithdrawingId] = useState<number | null>(null);
  const [confirmId, setConfirmId] = useState<number | null>(null);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");

  useEffect(() => {
    if (!accountId) return;
    let active = true;
    fetchMyListings()
      .then((data) => {
        if (active) setListings(data);
      })
      .catch((err) => {
        if (active)
          setError(errorMessage(err, "Could not load your listings."));
      })
      .finally(() => {
        if (active) setLoadingListings(false);
      });
    return () => {
      active = false;
    };
  }, [accountId]);

  async function handleLookup(event: FormEvent) {
    event.preventDefault();
    setError("");
    setNotice("");
    setCandidate(null);
    setLookingUp(true);
    try {
      setCandidate(await lookupSellBook(isbn.trim()));
    } catch (err) {
      setError(errorMessage(err, "Could not find this book."));
    } finally {
      setLookingUp(false);
    }
  }

  async function handlePublish(event: FormEvent) {
    event.preventDefault();
    if (!candidate) return;
    const amount = Number(price);
    if (
      !Number.isFinite(amount) ||
      amount <= 0 ||
      !/^\d{1,8}(\.\d{1,2})?$/.test(price)
    ) {
      setError(
        "Enter a price greater than zero, with at most eight digits and two decimal places.",
      );
      return;
    }
    setError("");
    setNotice("");
    setPublishing(true);
    try {
      const listing = await publishListing({
        isbn: candidate.isbn13 || candidate.isbn10 || isbn.trim(),
        price: amount,
        isNew,
      });
      setListings((current) => [listing, ...current]);
      setNotice(`Your copy of ${listing.title} is now listed for sale.`);
      setCandidate(null);
      setIsbn("");
      setPrice("");
      setIsNew(false);
    } catch (err) {
      setError(errorMessage(err, "Could not publish your listing."));
    } finally {
      setPublishing(false);
    }
  }

  async function handleWithdraw() {
    if (confirmId === null) return;
    const id = confirmId;
    setWithdrawingId(id);
    setError("");
    try {
      await withdrawListing(id);
      setListings((current) =>
        current.map((listing) =>
          listing.id === id ? { ...listing, available: false } : listing,
        ),
      );
      setNotice("The listing is no longer visible in the catalogue.");
      setConfirmId(null);
    } catch (err) {
      setError(errorMessage(err, "Could not unlist this book."));
    } finally {
      setWithdrawingId(null);
    }
  }

  if (!user) {
    return (
      <main className="mx-auto max-w-2xl px-6 py-20 text-center">
        <BookOpen className="mx-auto h-12 w-12 text-openbook-600" />
        <h1 className="mt-5 font-serif text-4xl font-bold">Sell a book</h1>
        <p className="mt-4 text-openbook-600">
          Sign in to list and manage your books.
        </p>
        <Link
          to="/signin"
          className="mt-7 inline-block rounded-lg bg-openbook-600 px-6 py-3 font-semibold text-white"
        >
          Sign in
        </Link>
      </main>
    );
  }

  return (
    <main className="mx-auto max-w-6xl px-6 py-10 sm:px-10">
      <div className="border-b border-openbook-line pb-7">
        <p className="text-sm font-semibold uppercase tracking-[0.18em] text-openbook-500">
          Sell on OpenBooks
        </p>
        <h1 className="mt-2 font-serif text-4xl font-bold text-openbook-900">
          List a physical book
        </h1>
        <p className="mt-3 max-w-2xl text-openbook-600">
          Look up your book by ISBN, set a price, and publish one copy to the
          catalogue.
        </p>
      </div>

      {error && (
        <p
          role="alert"
          className="mt-6 rounded-lg border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700"
        >
          {error}
        </p>
      )}
      {notice && (
        <p
          role="status"
          className="mt-6 rounded-lg border border-openbook-300 bg-openbook-50 px-4 py-3 text-sm text-openbook-700"
        >
          {notice}
        </p>
      )}

      <div className="mt-8 grid gap-8 lg:grid-cols-[minmax(0,1fr)_minmax(0,1fr)]">
        <section className="h-fit rounded-2xl border border-openbook-line bg-white p-6 shadow-xs">
          <h2 className="font-serif text-2xl font-bold">1. Find your book</h2>
          <form onSubmit={handleLookup} className="mt-5 flex gap-3">
            <label className="flex-1">
              <span className="mb-2 block text-sm font-semibold">
                ISBN-10 or ISBN-13
              </span>
              <input
                value={isbn}
                onChange={(event) => {
                  setIsbn(event.target.value);
                  setCandidate(null);
                }}
                placeholder="e.g. 9780441172719"
                required
                className="w-full rounded-lg border border-openbook-line px-4 py-3 outline-none focus:border-openbook-500"
              />
            </label>
            <button
              type="submit"
              disabled={lookingUp}
              className="mt-7 flex items-center gap-2 rounded-lg bg-openbook-600 px-5 py-3 font-semibold text-white disabled:opacity-60"
            >
              <Search className="h-4 w-4" />{" "}
              {lookingUp ? "Searching…" : "Look up"}
            </button>
          </form>
          <p className="mt-3 text-xs text-openbook-500">
            We check the catalogue first, then OpenLibrary.
          </p>

          {candidate && (
            <div className="mt-7 border-t border-openbook-line pt-6">
              <div className="flex gap-4">
                <div className="flex h-36 w-24 shrink-0 items-center justify-center overflow-hidden rounded-lg bg-openbook-100">
                  {candidate.coverImage ? (
                    <img
                      src={candidate.coverImage}
                      alt={candidate.title}
                      className="h-full w-full object-cover"
                    />
                  ) : (
                    <BookOpen className="h-10 w-10 text-openbook-500" />
                  )}
                </div>
                <div>
                  <h3 className="font-serif text-xl font-bold">
                    {candidate.title}
                  </h3>
                  <p className="mt-1 text-sm text-openbook-600">
                    {candidate.authors?.join(", ") || "Unknown author"}
                  </p>
                  <p className="mt-2 text-xs text-openbook-500">
                    ISBN: {candidate.isbn13 || candidate.isbn10 || isbn}
                  </p>
                  {candidate.publisher && (
                    <p className="mt-1 text-xs text-openbook-500">
                      {candidate.publisher}
                      {candidate.publishYear
                        ? ` · ${candidate.publishYear}`
                        : ""}
                    </p>
                  )}
                </div>
              </div>
              <form onSubmit={handlePublish} className="mt-6 space-y-5">
                <div>
                  <label
                    htmlFor="sell-price"
                    className="mb-2 block text-sm font-semibold"
                  >
                    Your asking price (AUD)
                  </label>
                  <input
                    id="sell-price"
                    type="number"
                    min="0.01"
                    max="99999999.99"
                    step="0.01"
                    value={price}
                    onChange={(event) => setPrice(event.target.value)}
                    required
                    placeholder="25.00"
                    className="w-full rounded-lg border border-openbook-line px-4 py-3 outline-none focus:border-openbook-500"
                  />
                </div>
                <fieldset>
                  <legend className="mb-2 text-sm font-semibold">
                    Condition
                  </legend>
                  <div className="flex gap-5 text-sm">
                    <label className="flex items-center gap-2">
                      <input
                        type="radio"
                        checked={!isNew}
                        onChange={() => setIsNew(false)}
                      />{" "}
                      Used
                    </label>
                    <label className="flex items-center gap-2">
                      <input
                        type="radio"
                        checked={isNew}
                        onChange={() => setIsNew(true)}
                      />{" "}
                      New
                    </label>
                  </div>
                </fieldset>
                <button
                  type="submit"
                  disabled={publishing}
                  className="w-full rounded-lg bg-openbook-600 px-5 py-3 font-semibold text-white disabled:opacity-60"
                >
                  {publishing ? "Publishing…" : "Publish listing"}
                </button>
              </form>
            </div>
          )}
        </section>

        <section className="rounded-2xl border border-openbook-line bg-openbook-50 p-6">
          <div className="flex items-center justify-between gap-3">
            <h2 className="font-serif text-2xl font-bold">My listings</h2>
            <span className="rounded-full bg-white px-3 py-1 text-sm font-semibold text-openbook-700">
              {listings.filter((item) => item.available).length} active
            </span>
          </div>
          {loadingListings ? (
            <p className="mt-6 text-sm text-openbook-600">
              Loading your listings…
            </p>
          ) : listings.length === 0 ? (
            <div className="mt-6 rounded-xl border border-dashed border-openbook-300 bg-white p-8 text-center">
              <Tag className="mx-auto h-8 w-8 text-openbook-500" />
              <p className="mt-3 font-semibold">You have no listings yet.</p>
              <p className="mt-1 text-sm text-openbook-500">
                Search for an ISBN to list your first book.
              </p>
            </div>
          ) : (
            <div className="mt-5 space-y-3">
              {listings.map((listing) => (
                <article
                  key={listing.id}
                  className="flex gap-4 rounded-xl border border-openbook-line bg-white p-4"
                >
                  <div className="flex h-24 w-16 shrink-0 items-center justify-center overflow-hidden rounded bg-openbook-100">
                    {listing.coverImage ? (
                      <img
                        src={listing.coverImage}
                        alt=""
                        className="h-full w-full object-cover"
                      />
                    ) : (
                      <BookOpen className="h-7 w-7 text-openbook-500" />
                    )}
                  </div>
                  <div className="min-w-0 flex-1">
                    <Link
                      to={`/gallery/view/${listing.editionId}`}
                      className="font-semibold text-openbook-900 hover:underline"
                    >
                      {listing.title}
                    </Link>
                    <p className="mt-1 text-sm text-openbook-600">
                      {listing.isNew ? "New" : "Used"} ·{" "}
                      {money.format(listing.price)}
                    </p>
                    <p
                      className={`mt-1 text-xs font-semibold ${listing.available ? "text-openbook-600" : "text-openbook-500"}`}
                    >
                      {listing.available ? "Active" : "Inactive"}
                    </p>
                    {listing.available && (
                      <button
                        type="button"
                        onClick={() => setConfirmId(listing.id)}
                        className="mt-2 text-sm font-medium text-red-700 hover:underline"
                      >
                        Unlist
                      </button>
                    )}
                  </div>
                </article>
              ))}
            </div>
          )}
        </section>
      </div>

      <ConfirmModal
        isOpen={confirmId !== null}
        title="Unlist this book?"
        message="This copy will stop appearing in the catalogue."
        confirmText="Unlist"
        isLoading={withdrawingId !== null}
        onConfirm={() => void handleWithdraw()}
        onClose={() => setConfirmId(null)}
      />
    </main>
  );
}
