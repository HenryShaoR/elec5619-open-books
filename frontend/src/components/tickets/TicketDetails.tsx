import { Link } from "react-router-dom";
import { ticketLabels, type Ticket } from "../../api/tickets";
import { useAuth } from "../../hooks/useAuth";

const money = new Intl.NumberFormat("en-AU", {
  style: "currency",
  currency: "AUD",
});
export function TicketDetails({ ticket }: { ticket: Ticket }) {
  const { user } = useAuth();
  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-start justify-between gap-3">
        <div>
          <p className="eyebrow">
            {ticketLabels[ticket.type]} · #{ticket.id}
          </p>
          <h2 className="mt-1 break-words font-serif text-2xl font-bold text-openbook-900">
            {ticket.subject || "Untitled draft"}
          </h2>
        </div>
        <span
          className={`chip border ${ticket.state === "OPEN" ? "border-amber-200 bg-amber-50 text-amber-800" : ticket.state === "CLOSED" ? "border-openbook-line bg-paper-100 text-openbook-700" : "border-blue-200 bg-blue-50 text-blue-700"}`}
        >
          {ticket.state}
        </span>
      </div>
      <p className="whitespace-pre-wrap break-words text-sm leading-relaxed text-openbook-700">
        {ticket.description || "No description provided."}
      </p>
      <dl className="grid grid-cols-2 gap-4 rounded-xl bg-paper-100 p-4 text-sm">
        <div>
          <dt className="text-openbook-500">Requested by</dt>
          <dd className="mt-1 font-semibold">{ticket.requesterName}</dd>
        </div>
        <div>
          <dt className="text-openbook-500">Updated</dt>
          <dd className="mt-1">
            {new Date(ticket.updatedAt).toLocaleString("en-AU")}
          </dd>
        </div>
        {ticket.orderId != null && (
          <div>
            <dt className="text-openbook-500">Order / copy</dt>
            <dd className="mt-1">
              #{ticket.orderId} / #{ticket.bookCopyId}
            </dd>
          </div>
        )}
        {ticket.bookTitle && (
          <div>
            <dt className="text-openbook-500">Book</dt>
            <dd className="mt-1">{ticket.bookTitle}</dd>
          </div>
        )}
        {ticket.isbn && (
          <div>
            <dt className="text-openbook-500">ISBN</dt>
            <dd className="mt-1 font-mono">{ticket.isbn}</dd>
          </div>
        )}
        {ticket.price != null && (
          <div>
            <dt className="text-openbook-500">Requested seller payment</dt>
            <dd className="mt-1">{money.format(ticket.price)}</dd>
          </div>
        )}
        {ticket.paidAmount != null && (
          <div>
            <dt className="text-openbook-500">Price paid</dt>
            <dd className="mt-1">{money.format(ticket.paidAmount)}</dd>
          </div>
        )}
        {ticket.expectedAmount != null && (
          <div>
            <dt className="text-openbook-500">Expected refund</dt>
            <dd className="mt-1">{money.format(ticket.expectedAmount)}</dd>
          </div>
        )}
        {ticket.approvedAmount != null && (
          <div>
            <dt className="text-openbook-500">Approved refund</dt>
            <dd className="mt-1 font-semibold">
              {money.format(ticket.approvedAmount)}
            </dd>
          </div>
        )}
        {ticket.refundStatus && (
          <div>
            <dt className="text-openbook-500">Payment status</dt>
            <dd className="mt-1 font-semibold">
              {ticket.refundStatus.replaceAll("_", " ")}
            </dd>
          </div>
        )}
        {ticket.resolution && (
          <div>
            <dt className="text-openbook-500">Decision</dt>
            <dd className="mt-1 font-semibold">{ticket.resolution}</dd>
          </div>
        )}
        {ticket.listingId != null && (
          <div>
            <dt className="text-openbook-500">Approved copy</dt>
            <dd className="mt-1">#{ticket.listingId}</dd>
          </div>
        )}
      </dl>
      {ticket.sellerPayment && (
        <section
          className="rounded-xl border border-openbook-line bg-paper-50 p-4"
          aria-label="Seller payment"
        >
          <p className="text-sm font-semibold">
            Seller transfer · Stripe test mode
          </p>
          <p className="mt-2 text-sm">
            {money.format(ticket.sellerPayment.amount)} ·{" "}
            {ticket.sellerPayment.status}
          </p>
          {ticket.sellerPayment.status === "SUCCEEDED" ? (
            <p className="mt-2 text-sm text-emerald-700">
              Transferred to the seller’s connected Stripe account. Bank payout
              timing is separate.
            </p>
          ) : ticket.sellerPayment.status === "REVIEW" ? (
            <p className="mt-2 text-sm text-amber-800">
              The transfer needs admin attention. Payment has not been
              confirmed.
            </p>
          ) : (
            <p className="mt-2 text-sm text-openbook-600">
              The approved payment is being processed. The status updates
              automatically.
            </p>
          )}
          {ticket.sellerPayment.error && (
            <p role="status" className="mt-2 text-sm text-amber-800">
              {ticket.sellerPayment.error}
            </p>
          )}
          {ticket.sellerPayment.transferId && (
            <p className="mt-2 break-all font-mono text-xs text-openbook-500">
              Transfer: {ticket.sellerPayment.transferId}
            </p>
          )}
        </section>
      )}
      {ticket.resalePrice != null && (
        <p className="text-sm text-openbook-600">
          Store resale price: {money.format(ticket.resalePrice)}
          {ticket.rentPrice != null
            ? ` · Weekly rent: ${money.format(ticket.rentPrice)}`
            : ""}
        </p>
      )}
      {ticket.adminNote && (
        <div className="rounded-xl border border-openbook-line p-4">
          <p className="text-sm font-semibold">Admin note</p>
          <p className="mt-2 whitespace-pre-wrap break-words text-sm text-openbook-700">
            {ticket.adminNote}
          </p>
        </div>
      )}
      {ticket.refundStatus &&
        ["REQUESTED", "PROCESSING", "PENDING"].includes(
          ticket.refundStatus,
        ) && (
          <p role="status" className="text-sm text-openbook-600">
            Your refund is being processed. The payment status will update
            automatically.
          </p>
        )}
      {ticket.refundStatus &&
        ["FAILED", "REVIEW"].includes(ticket.refundStatus) && (
          <p
            role="status"
            className="rounded-lg bg-amber-50 p-3 text-sm text-amber-800"
          >
            The refund needs admin attention. The payment has not been
            confirmed.
          </p>
        )}
      {ticket.state === "CLOSED" && user?.role !== "ADMIN" && (
        <p className="text-sm text-openbook-500">
          This ticket is closed. You can submit another eligible request from{" "}
          <Link className="underline" to="/purchase-history">
            purchase history
          </Link>
          ,{" "}
          <Link className="underline" to="/sell">
            Sell a book
          </Link>
          , or My Tickets.
        </p>
      )}
    </div>
  );
}
