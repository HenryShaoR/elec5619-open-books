import { useEffect, useState } from "react";
import { useNavigate } from "react-router-dom";
import { listTickets, type Ticket, type TicketInput } from "../api/tickets";
import { TicketFormModal } from "../components/tickets/TicketFormModal";
import { purchaseTicketAction } from "../utils/ticketActions";
import type { PurchaseHistoryGroup } from "../utils/purchaseHistory";
import { History } from "lucide-react";
import { Loading } from "../components/Loading";
import { getPurchaseHistory, type PurchaseOrder } from "../api/purchaseHistory";
import { OrderCard } from "../components/orders/OrderCard";
import { BackButton } from "../components/BackButton";

const PAGE_SIZE = 10;

export default function PurchaseHistoryPage() {
  const navigate = useNavigate();
  const [tickets, setTickets] = useState<Ticket[]>([]);
  const [form, setForm] = useState<{
    initial: TicketInput;
    ticket?: Ticket;
    maxRefund: number;
  } | null>(null);
  const [notice, setNotice] = useState("");
  const [revision, setRevision] = useState(0);
  const [orders, setOrders] = useState<PurchaseOrder[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [page, setPage] = useState(1);

  useEffect(() => {
    let active = true;
    Promise.all([getPurchaseHistory(), listTickets()])
      .then(([history, requests]) => {
        if (active) {
          setOrders(history);
          setTickets(requests);
          setError("");
        }
      })
      .catch((failure: unknown) => {
        if (active)
          setError(
            failure instanceof Error
              ? failure.message
              : "Failed to load purchase history",
          );
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [revision]);

  function bookAction(order: PurchaseOrder, book: PurchaseHistoryGroup) {
    const action = purchaseTicketAction(
      order.orderId,
      order.orderStatus,
      book,
      tickets,
    );
    if (!action) return null;
    if (action.kind === "RETURNED")
      return (
        <span className="rounded-lg bg-white/90 px-2.5 py-1 text-xs font-semibold text-openbook-800">
          Returned
        </span>
      );
    return (
      <button
        type="button"
        className="btn rounded-lg border border-white/60 bg-white/95 px-2.5 py-1 text-xs font-semibold text-openbook-800 shadow-xs hover:bg-white"
        aria-label={`${action.label}: ${book.bookTitle}, copy ${book.bookCopyId}`}
        onClick={(event) => {
          event.preventDefault();
          event.stopPropagation();
          if (action.kind === "VIEW") {
            navigate(
              action.ticket ? `/tickets/${action.ticket.id}` : "/tickets",
            );
            return;
          }
          setForm({
            initial: action.ticket ?? {
              type: book.transactionMode === "borrow" ? "RETURN" : "REFUND",
              subject:
                `${book.transactionMode === "borrow" ? "Return" : "Refund"}: ${book.bookTitle}`.slice(
                  0,
                  200,
                ),
              description: "",
              orderId: order.orderId,
              bookCopyId: book.bookCopyId,
              expectedAmount:
                book.transactionMode === "buy" ? action.maxRefund : undefined,
            },
            ticket: action.ticket,
            maxRefund: action.maxRefund,
          });
        }}
      >
        {action.label}
      </button>
    );
  }

  const totalPages = Math.ceil(orders.length / PAGE_SIZE);
  const displayedOrders = orders.slice(
    (page - 1) * PAGE_SIZE,
    page * PAGE_SIZE,
  );

  return (
    <main className="mx-auto max-w-7xl px-6 py-10 sm:px-10 lg:px-16">
      <div className="border-b border-openbook-line pb-8">
        <BackButton />
        <p className="eyebrow mt-4">Purchase History</p>
        <h1 className="mt-1 font-serif text-3xl sm:text-4xl font-bold text-openbook-900">
          Your Purchase and Borrowing History
        </h1>
      </div>

      {notice && (
        <p
          role="status"
          className="mt-5 rounded-lg bg-openbook-50 p-3 text-sm text-openbook-700"
        >
          {notice}
        </p>
      )}
      {loading ? (
        <Loading fullPage message="Loading purchase history…" />
      ) : error ? (
        <div className="surface-card my-20 mx-auto max-w-md border-red-200 bg-red-50 p-6 text-center">
          <p className="text-sm font-semibold text-openbook-badge">{error}</p>
        </div>
      ) : orders.length === 0 ? (
        <section className="surface-card my-16 mx-auto flex max-w-xl flex-col items-center p-12 text-center">
          <div className="flex h-16 w-16 items-center justify-center rounded-2xl bg-paper-100 text-openbook-600">
            <History className="h-8 w-8" />
          </div>
          <h2 className="mt-5 font-serif text-2xl sm:text-3xl font-bold text-openbook-900">
            No purchase history
          </h2>
          <p className="mt-2 text-sm text-openbook-600">
            Your purchased and borrowed books will appear here after checkout.
          </p>
        </section>
      ) : (
        <>
          <section className="space-y-6 py-10">
            {displayedOrders.map((order) => (
              <OrderCard
                key={order.orderId}
                order={order}
                returnStatusDisplay="badge"
                individualItems
                renderBookAction={(book) => bookAction(order, book)}
              />
            ))}
          </section>

          {totalPages > 1 && (
            <div className="flex items-center justify-center gap-4 pb-10">
              <button
                type="button"
                disabled={page === 1}
                onClick={() => setPage((current) => current - 1)}
                className="btn btn-secondary px-4 py-2 text-xs font-semibold"
              >
                Previous
              </button>

              <span className="text-xs font-medium text-openbook-600 tabular-nums">
                Page {page} of {totalPages}
              </span>

              <button
                type="button"
                disabled={page === totalPages}
                onClick={() => setPage((current) => current + 1)}
                className="btn btn-secondary px-4 py-2 text-xs font-semibold"
              >
                Next
              </button>
            </div>
          )}
        </>
      )}
      {form && (
        <TicketFormModal
          initial={form.initial}
          ticket={form.ticket}
          maxRefund={form.maxRefund}
          onClose={() => {
            setForm(null);
            setRevision((value) => value + 1);
          }}
          onSaved={(ticket) => {
            setForm(null);
            setNotice(
              `Ticket #${ticket.id} ${ticket.state === "DRAFT" ? "saved as a draft" : "submitted"}. You can find it in My Tickets.`,
            );
            setRevision((value) => value + 1);
          }}
        />
      )}
    </main>
  );
}
