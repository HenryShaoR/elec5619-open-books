import { useEffect, useState, type FormEvent } from "react";
import { Link, Navigate } from "react-router-dom";
import { BookOpen, Search, Tag, ScanBarcode } from "lucide-react";
import { BarcodeScannerModal } from "../components/common/BarcodeScannerModal";
import { ApiError } from "../api/auth";
import {
  fetchMyListings,
  lookupSellBook,
  withdrawListing,
  type SellCandidate,
  type SellListing,
} from "../api/sell";
import { ConfirmModal } from "../components/ConfirmModal";
import { useAuth } from "../hooks/useAuth";
import { BackButton } from "../components/BackButton";
import { normalizeToIsbn13 } from "../utils/isbn";
import { SellerPayoutSetup } from "../components/tickets/SellerPayoutSetup";
import { TicketFormModal } from "../components/tickets/TicketFormModal";
import type { TicketInput } from "../api/tickets";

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
  const [listings, setListings] = useState<SellListing[]>([]);
  const [loadingListings, setLoadingListings] = useState(true);
  const [lookingUp, setLookingUp] = useState(false);
  const [ticketForm, setTicketForm] = useState<TicketInput | null>(null);
  const [isScannerOpen, setIsScannerOpen] = useState(false);
  const [withdrawingId, setWithdrawingId] = useState<number | null>(null);
  const [confirmId, setConfirmId] = useState<number | null>(null);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");

  useEffect(() => {
    if (!accountId || user?.role === "ADMIN") return;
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
  }, [accountId, user?.role]);

  async function handleLookup(event?: FormEvent, targetIsbn?: string) {
    if (event) event.preventDefault();
    const query = (targetIsbn ?? isbn).trim();
    if (!query) return;

    setError("");
    setNotice("");
    setCandidate(null);
    setLookingUp(true);
    try {
      setCandidate(await lookupSellBook(query));
    } catch (err) {
      setError(errorMessage(err, "Could not find this book."));
    } finally {
      setLookingUp(false);
    }
  }

  function handleBarcodeScan(scannedIsbn: string) {
    setIsbn(scannedIsbn);
    void handleLookup(undefined, scannedIsbn);
  }

  function handleRequest(event: FormEvent) {
    event.preventDefault();
    if (!candidate) return;
    setTicketForm({
      type: "SELL",
      subject: `Sell: ${candidate.title}`.slice(0, 200),
      description: "",
      isbn: candidate.isbn13 || normalizeToIsbn13(isbn),
      price: price === "" ? null : Number(price),
    });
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
          listing.id === id ? { ...listing, status: "REMOVED" } : listing,
        ),
      );
      setNotice("The listing is no longer visible in the store.");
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
        <div className="surface-card p-12 shadow-pop">
          <BookOpen className="mx-auto h-12 w-12 text-openbook-600" />
          <h1 className="mt-5 font-serif text-3xl font-bold text-openbook-900">
            Sell a pre-owned book
          </h1>
          <p className="mt-3 text-sm text-openbook-600">
            Sign in to list your books and manage active listings.
          </p>
          <Link to="/signin" className="btn btn-primary mt-6 px-6 py-2.5">
            Sign in
          </Link>
        </div>
      </main>
    );
  }

  if (user.role === "ADMIN") {
    return <Navigate to="/admin" replace />;
  }

  return (
    <main className="mx-auto max-w-7xl px-6 py-10 sm:px-10">
      <div className="border-b border-openbook-line pb-8">
        <BackButton />
        <p className="eyebrow mt-4">Sell on OpenBooks</p>
        <h1 className="mt-1 font-serif text-3xl sm:text-4xl font-bold text-openbook-900">
          List a Pre-Owned Book
        </h1>
        <p className="mt-2 max-w-2xl text-sm text-openbook-600">
          Offer your copy to the bookstore. If approved, the bookstore pays your
          requested amount through Stripe test mode and sets its own resale
          price.
        </p>
      </div>

      <SellerPayoutSetup accountId={user.id} />
      {error && (
        <p
          role="alert"
          className="mt-6 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm text-red-700"
        >
          {error}
        </p>
      )}
      {notice && (
        <p
          role="status"
          className="mt-6 rounded-xl border border-openbook-300 bg-openbook-50 px-4 py-3 text-sm text-openbook-800"
        >
          {notice}
        </p>
      )}

      <Link
        to="/tickets"
        className="mt-5 inline-block text-sm font-semibold text-openbook-600 underline"
      >
        View my requests and drafts
      </Link>
      <div className="mt-8 grid gap-8 lg:grid-cols-[minmax(0,1fr)_minmax(0,1fr)]">
        {/* Step 1: Find book */}
        <section className="surface-card h-fit p-6 sm:p-7 shadow-card">
          <p className="eyebrow">Step 1</p>
          <h2 className="mt-1 font-serif text-2xl font-bold text-openbook-900">
            Find your book
          </h2>
          <form onSubmit={handleLookup} className="mt-5 flex gap-3 items-end">
            <div className="flex-1">
              <label htmlFor="sell-isbn" className="field-label">
                ISBN-10 or ISBN-13
              </label>
              <div className="relative">
                <input
                  id="sell-isbn"
                  value={isbn}
                  onChange={(event) => {
                    setIsbn(event.target.value);
                    setCandidate(null);
                  }}
                  placeholder="e.g. 9780441172719"
                  required
                  className="field-input pr-10"
                />
                <button
                  type="button"
                  onClick={() => setIsScannerOpen(true)}
                  title="Scan book barcode"
                  aria-label="Scan book barcode"
                  className="absolute right-2 top-1/2 -translate-y-1/2 flex h-7 w-7 items-center justify-center rounded-lg text-openbook-400 hover:bg-paper-100 hover:text-openbook-700 transition-colors cursor-pointer"
                >
                  <ScanBarcode className="h-4 w-4" />
                </button>
              </div>
            </div>
            <button
              type="submit"
              disabled={lookingUp}
              className="btn btn-primary px-5 py-2.5 shrink-0"
            >
              <Search className="h-4 w-4" />
              <span>{lookingUp ? "Searching…" : "Look up"}</span>
            </button>
          </form>
          <p className="mt-2.5 text-xs text-openbook-500">
            We check OpenBooks first, then OpenLibrary.
          </p>

          <BarcodeScannerModal
            isOpen={isScannerOpen}
            onClose={() => setIsScannerOpen(false)}
            onScan={handleBarcodeScan}
            title="Scan Book Barcode"
            description="Scan an ISBN barcode to lookup the book details."
          />

          {candidate && (
            <div className="mt-7 border-t border-openbook-line pt-6">
              <div className="flex gap-4">
                <div className="flex h-36 w-24 shrink-0 items-center justify-center overflow-hidden rounded-xl bg-paper-100 border border-openbook-line">
                  {candidate.coverImage ? (
                    <img
                      src={candidate.coverImage}
                      alt={candidate.title}
                      className="h-full w-full object-cover"
                    />
                  ) : (
                    <BookOpen className="h-8 w-8 text-openbook-400" />
                  )}
                </div>
                <div>
                  <h3 className="font-serif text-lg font-bold text-openbook-900">
                    {candidate.title}
                  </h3>
                  <p className="mt-1 text-xs text-openbook-600">
                    {candidate.authors?.join(", ") || "Unknown author"}
                  </p>
                  <p className="mt-2 font-mono text-[11px] text-openbook-500">
                    ISBN: {candidate.isbn13 || normalizeToIsbn13(isbn)}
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

              <form onSubmit={handleRequest} className="mt-6 space-y-4">
                <div>
                  <label htmlFor="sell-price" className="field-label">
                    Amount you want to receive (AUD)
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
                    className="field-input tabular-nums"
                  />
                </div>
                <button
                  type="submit"
                  className="btn btn-primary w-full py-2.5 text-xs font-semibold"
                >
                  Continue to sell request
                </button>
              </form>
            </div>
          )}
        </section>

        {/* Step 2: My listings */}
        <section className="surface-card p-6 sm:p-7 shadow-card">
          <div className="flex items-center justify-between gap-3 border-b border-openbook-line pb-4">
            <div>
              <p className="eyebrow">Inventory</p>
              <h2 className="mt-1 font-serif text-2xl font-bold text-openbook-900">
                Existing seller listings
              </h2>
            </div>
            <span className="chip bg-paper-100 text-openbook-700 ring-1 ring-openbook-line">
              {listings.filter((item) => item.status === "AVAILABLE").length}{" "}
              active
            </span>
          </div>

          {loadingListings ? (
            <p className="py-8 text-center text-sm text-openbook-600">
              Loading your listings…
            </p>
          ) : listings.length === 0 ? (
            <div className="my-8 rounded-xl border border-dashed border-openbook-line bg-paper-50 p-8 text-center">
              <Tag className="mx-auto h-8 w-8 text-paper-300" />
              <p className="mt-3 text-sm font-semibold text-openbook-800">
                You have no existing seller listings.
              </p>
              <p className="mt-1 text-xs text-openbook-500">
                New bookstore purchase requests and payments appear in My
                Tickets.
              </p>
            </div>
          ) : (
            <div className="mt-5 space-y-3">
              {listings.map((listing) => (
                <article
                  key={listing.id}
                  className="flex gap-4 rounded-xl border border-openbook-line bg-white p-3.5 shadow-2xs transition-colors hover:border-openbook-300"
                >
                  <div className="flex h-24 w-16 shrink-0 items-center justify-center overflow-hidden rounded-lg bg-paper-100 border border-openbook-line">
                    {listing.coverImage ? (
                      <img
                        src={listing.coverImage}
                        alt=""
                        className="h-full w-full object-cover"
                      />
                    ) : (
                      <BookOpen className="h-6 w-6 text-paper-300" />
                    )}
                  </div>
                  <div className="min-w-0 flex-1">
                    <Link
                      to={`/gallery/view/${listing.editionId}`}
                      className="font-serif text-sm font-bold text-openbook-900 hover:text-openbook-700 hover:underline truncate block"
                    >
                      {listing.title}
                    </Link>
                    <p className="mt-1 text-xs font-semibold tabular-nums text-openbook-800">
                      {listing.isNew ? "Brand New" : "Pre-Owned"} ·{" "}
                      {money.format(listing.price)}
                    </p>
                    <div className="mt-2 flex items-center justify-between">
                      <span
                        className={`chip text-[10px] ${
                          listing.status === "AVAILABLE"
                            ? "bg-emerald-50 text-emerald-800 border border-emerald-200"
                            : listing.status === "REMOVED"
                              ? "bg-red-50 text-red-700 border border-red-200"
                              : listing.status === "RENTED"
                                ? "bg-sky-50 text-sky-800 border border-sky-200"
                                : "bg-paper-100 text-openbook-600 border border-openbook-line"
                        }`}
                      >
                        {listing.status === "AVAILABLE"
                          ? "Available"
                          : listing.status === "REMOVED"
                            ? "Removed"
                            : listing.status === "RENTED"
                              ? "Rented"
                              : "Sold"}
                      </span>
                      {listing.status === "AVAILABLE" && (
                        <button
                          type="button"
                          onClick={() => setConfirmId(listing.id)}
                          className="cursor-pointer text-xs font-medium text-red-600 hover:underline"
                        >
                          Unlist
                        </button>
                      )}
                    </div>
                  </div>
                </article>
              ))}
            </div>
          )}
        </section>
      </div>

      {ticketForm && (
        <TicketFormModal
          initial={ticketForm}
          onClose={() => setTicketForm(null)}
          onSaved={(ticket) => {
            setTicketForm(null);
            setNotice(
              `Sell ticket #${ticket.id} ${ticket.state === "DRAFT" ? "saved as a draft" : "submitted for admin approval"}.`,
            );
            setCandidate(null);
            setIsbn("");
            setPrice("");
          }}
        />
      )}
      <ConfirmModal
        isOpen={confirmId !== null}
        title="Unlist this book?"
        message="This copy will stop appearing in the store."
        confirmText="Unlist"
        isLoading={withdrawingId !== null}
        onConfirm={() => void handleWithdraw()}
        onClose={() => setConfirmId(null)}
      />
    </main>
  );
}
