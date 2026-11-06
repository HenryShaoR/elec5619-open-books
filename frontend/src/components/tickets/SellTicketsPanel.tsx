import { Link } from "react-router-dom";
import { RefreshCw, Tag } from "lucide-react";
import type { Ticket } from "../../api/tickets";

const money = new Intl.NumberFormat("en-AU", {
  style: "currency",
  currency: "AUD",
});

const resolutionLabels = {
  APPROVED: "Approved",
  REJECTED: "Rejected",
  CANCELLED: "Cancelled",
  RESOLVED: "Resolved",
};

interface Props {
  tickets: Ticket[];
  loading: boolean;
  error: string;
  onRefresh: () => void;
}

export function SellTicketsPanel({
  tickets,
  loading,
  error,
  onRefresh,
}: Props) {
  const sellTickets = tickets.filter((ticket) => ticket.type === "SELL");
  const pendingCount = sellTickets.filter(
    (ticket) => ticket.state === "OPEN",
  ).length;

  return (
    <section
      className="surface-card p-6 sm:p-7 shadow-card"
      aria-labelledby="sell-tickets-heading"
      aria-busy={loading}
    >
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-openbook-line pb-4">
        <div>
          <p className="eyebrow">Your requests</p>
          <h2
            id="sell-tickets-heading"
            className="mt-1 font-serif text-2xl font-bold text-openbook-900"
          >
            My sell tickets
          </h2>
          {!loading && !error && (
            <p className="mt-2 text-xs text-openbook-500">
              {sellTickets.length} total · {pendingCount} pending approval
            </p>
          )}
        </div>
        <button
          type="button"
          className="btn btn-secondary text-xs"
          onClick={onRefresh}
          disabled={loading}
        >
          <RefreshCw className="h-4 w-4" /> Refresh
        </button>
      </div>

      {loading ? (
        <p role="status" className="py-8 text-center text-sm text-openbook-600">
          Loading your sell tickets…
        </p>
      ) : error ? (
        <p
          role="alert"
          className="mt-5 rounded-lg bg-red-50 p-3 text-sm text-red-700"
        >
          {error} Use Refresh to try again.
        </p>
      ) : sellTickets.length === 0 ? (
        <div className="my-8 rounded-xl border border-dashed border-openbook-line bg-paper-50 p-8 text-center">
          <Tag className="mx-auto h-8 w-8 text-paper-300" />
          <p className="mt-3 text-sm font-semibold text-openbook-800">
            You have no sell tickets yet.
          </p>
          <p className="mt-1 text-xs text-openbook-500">
            Find your book and create a sell request. Your drafts, pending
            requests, and decisions will appear here.
          </p>
        </div>
      ) : (
        <div className="mt-5 space-y-3">
          {sellTickets.map((ticket) => (
            <Link
              key={ticket.id}
              to={`/tickets/${ticket.id}`}
              className="block rounded-xl border border-openbook-line bg-white p-4 shadow-2xs transition-colors hover:border-openbook-300"
            >
              <div className="flex flex-wrap items-start justify-between gap-2">
                <div className="min-w-0 flex-1">
                  <p className="text-xs text-openbook-500">
                    Ticket #{ticket.id}
                  </p>
                  <h3 className="mt-1 break-words font-serif text-sm font-bold text-openbook-900">
                    {ticket.subject ||
                      ticket.bookTitle ||
                      "Untitled sell draft"}
                  </h3>
                </div>
                <span
                  className={`chip shrink-0 border text-[10px] ${
                    ticket.state === "OPEN"
                      ? "border-amber-200 bg-amber-50 text-amber-800"
                      : ticket.state === "DRAFT"
                        ? "border-blue-200 bg-blue-50 text-blue-700"
                        : "border-openbook-line bg-paper-100 text-openbook-700"
                  }`}
                >
                  {ticket.state === "OPEN"
                    ? "Pending approval"
                    : ticket.state === "DRAFT"
                      ? "Draft"
                      : ticket.resolution
                        ? resolutionLabels[ticket.resolution]
                        : "Closed"}
                </span>
              </div>
              {ticket.isbn && (
                <p className="mt-2 break-all font-mono text-[11px] text-openbook-500">
                  ISBN: {ticket.isbn}
                </p>
              )}
              {ticket.price != null && (
                <p className="mt-2 text-xs font-semibold tabular-nums text-openbook-800">
                  Requested payment: {money.format(ticket.price)}
                </p>
              )}
              {ticket.sellerPayment && (
                <p className="mt-2 text-xs text-openbook-600">
                  Seller transfer: {money.format(ticket.sellerPayment.amount)} ·{" "}
                  {ticket.sellerPayment.status.replaceAll("_", " ")}
                </p>
              )}
              <div className="mt-3 flex flex-wrap items-center justify-between gap-2 text-xs">
                <span className="text-openbook-500">
                  Updated{" "}
                  {new Date(ticket.updatedAt).toLocaleDateString("en-AU")}
                </span>
                <span className="font-semibold text-openbook-700 underline">
                  {ticket.state === "DRAFT" ? "Continue draft" : "View ticket"}
                </span>
              </div>
            </Link>
          ))}
        </div>
      )}
    </section>
  );
}
