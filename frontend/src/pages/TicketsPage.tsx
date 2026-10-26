import { useEffect, useState } from "react";
import { Link, Navigate, useNavigate, useParams } from "react-router-dom";
import { Plus, RefreshCw, Ticket as TicketIcon } from "lucide-react";
import { useAuth } from "../hooks/useAuth";
import {
  cancelTicket,
  getTicket,
  listTickets,
  ticketLabels,
  type Ticket,
  type TicketState,
} from "../api/tickets";
import { TicketFormModal } from "../components/tickets/TicketFormModal";
import { TicketDetails } from "../components/tickets/TicketDetails";
import { ConfirmModal } from "../components/ConfirmModal";
import { BackButton } from "../components/BackButton";
import TabSelector from "../components/TabSelector";

export default function TicketsPage() {
  const { user } = useAuth();
  const { id } = useParams();
  const navigate = useNavigate();
  const [tickets, setTickets] = useState<Ticket[]>([]);
  const [selected, setSelected] = useState<Ticket | null>(null);
  const [filter, setFilter] = useState<TicketState | "ALL">("ALL");
  const [revision, setRevision] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [editing, setEditing] = useState(false);
  const [creating, setCreating] = useState(false);
  const [confirmCancel, setConfirmCancel] = useState(false);
  const [busy, setBusy] = useState(false);

  useEffect(() => {
    if (!user) return;
    let active = true;
    Promise.all([
      listTickets(),
      id ? getTicket(Number(id)) : Promise.resolve(null),
    ])
      .then(([items, ticket]) => {
        if (active) {
          setTickets(items);
          setSelected(ticket);
          setError("");
        }
      })
      .catch((failure: unknown) => {
        if (active)
          setError(
            failure instanceof Error
              ? failure.message
              : "Could not load tickets.",
          );
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [user, id, revision]);

  useEffect(() => {
    if (!selected) return;
    const refundPending =
      selected.refundStatus &&
      ["REQUESTED", "PROCESSING", "PENDING"].includes(selected.refundStatus);
    const sellerPending =
      selected.sellerPayment &&
      ["REQUESTED", "PROCESSING"].includes(selected.sellerPayment.status);
    if (!refundPending && !sellerPending) return;
    let active = true;
    const timer = window.setInterval(() => {
      getTicket(selected.id)
        .then((ticket) => {
          if (active) setSelected(ticket);
        })
        .catch(() => {});
    }, 5000);
    return () => {
      active = false;
      window.clearInterval(timer);
    };
  }, [selected, selected?.refundStatus, selected?.sellerPayment?.status]);

  function refreshed(ticket: Ticket) {
    setEditing(false);
    setCreating(false);
    setSelected(ticket);
    setRevision((value) => value + 1);
    navigate(`/tickets/${ticket.id}`);
  }
  async function cancel() {
    if (!selected) return;
    setBusy(true);
    setError("");
    try {
      refreshed(await cancelTicket(selected.id, selected.version));
      setConfirmCancel(false);
    } catch (failure) {
      setError(
        failure instanceof Error ? failure.message : "Could not cancel ticket.",
      );
      setConfirmCancel(false);
      setRevision((value) => value + 1);
    } finally {
      setBusy(false);
    }
  }
  if (!user) return <Navigate to="/signin" replace />;
  const shown = tickets.filter(
    (ticket) => filter === "ALL" || ticket.state === filter,
  );
  const detail = id && selected?.id === Number(id) ? selected : null;
  return (
    <main className="mx-auto max-w-7xl px-6 py-10 sm:px-10 lg:px-16">
      <BackButton />
      <div className="mt-4 flex flex-wrap items-end justify-between gap-4 border-b border-openbook-line pb-7">
        <div>
          <p className="eyebrow">Requests & decisions</p>
          <h1 className="mt-1 font-serif text-4xl font-bold text-openbook-900">
            My Tickets
          </h1>
          <p className="mt-2 text-sm text-openbook-600">
            Save a draft, follow a request, or read the admin’s decision.
          </p>
        </div>
        <div className="flex gap-2">
          <button
            className="btn btn-secondary"
            onClick={() => setRevision((value) => value + 1)}
          >
            <RefreshCw className="h-4 w-4" /> Refresh
          </button>
          <button className="btn btn-primary" onClick={() => setCreating(true)}>
            <Plus className="h-4 w-4" /> General request
          </button>
        </div>
      </div>
      {error && (
        <p
          role="alert"
          className="mt-5 rounded-lg bg-red-50 p-3 text-sm text-red-700"
        >
          {error}
        </p>
      )}
      {loading ? (
        <p className="py-12 text-openbook-600">Loading tickets…</p>
      ) : detail ? (
        <section className="surface-card mx-auto mt-8 max-w-3xl p-6 sm:p-8">
          <Link
            to="/tickets"
            className="mb-6 inline-block text-sm font-semibold text-openbook-600 hover:underline"
          >
            ← All tickets
          </Link>
          <TicketDetails ticket={detail} />
          {detail.state !== "CLOSED" && (
            <div className="mt-6 flex justify-end gap-3 border-t border-openbook-line pt-5">
              {detail.state === "OPEN" && (
                <button
                  className="btn btn-secondary"
                  onClick={() => setConfirmCancel(true)}
                >
                  Cancel ticket
                </button>
              )}
              <button
                className="btn btn-primary"
                onClick={() => setEditing(true)}
              >
                {detail.state === "DRAFT" ? "Continue draft" : "Edit ticket"}
              </button>
            </div>
          )}
        </section>
      ) : (
        <section className="mt-8">
          <TabSelector<TicketState | "ALL">
            value={filter}
            setValue={setFilter}
            options={[
              { value: "ALL", label: "All" },
              { value: "DRAFT", label: "Draft" },
              { value: "OPEN", label: "Open" },
              { value: "CLOSED", label: "Closed" },
            ]}
          />
          <div className="mt-6 space-y-3">
            {shown.map((ticket) => (
              <Link
                key={ticket.id}
                to={`/tickets/${ticket.id}`}
                className="surface-card flex items-center justify-between gap-4 p-5 transition hover:border-openbook-400"
              >
                <div className="min-w-0">
                  <p className="text-xs text-openbook-500">
                    #{ticket.id} · {ticketLabels[ticket.type]}
                  </p>
                  <p className="mt-1 truncate font-semibold text-openbook-900">
                    {ticket.subject || "Untitled draft"}
                  </p>
                  <p className="mt-1 text-xs text-openbook-500">
                    {new Date(ticket.updatedAt).toLocaleDateString("en-AU")}
                    {ticket.resolution ? ` · ${ticket.resolution}` : ""}
                  </p>
                </div>
                <span className="chip shrink-0 bg-paper-100 text-openbook-700">
                  {ticket.state}
                </span>
              </Link>
            ))}
            {shown.length === 0 && (
              <div className="surface-card p-12 text-center">
                <TicketIcon className="mx-auto h-9 w-9 text-openbook-400" />
                <p className="mt-3 font-serif text-xl font-bold">
                  No tickets here yet
                </p>
                <p className="mt-2 text-sm text-openbook-600">
                  Return and refund requests start in purchase history. Sell
                  requests start on Sell a book.
                </p>
              </div>
            )}
          </div>
        </section>
      )}
      {creating && (
        <TicketFormModal
          initial={{ type: "GENERAL", subject: "", description: "" }}
          onClose={() => setCreating(false)}
          onSaved={refreshed}
        />
      )}
      {editing && detail && (
        <TicketFormModal
          key={detail.id}
          initial={detail}
          ticket={detail}
          maxRefund={detail.refundableAmount ?? undefined}
          onClose={() => {
            setEditing(false);
            setRevision((value) => value + 1);
          }}
          onSaved={refreshed}
        />
      )}
      <ConfirmModal
        isOpen={confirmCancel}
        title="Cancel this ticket?"
        message="The request will be closed and cannot be reopened."
        confirmText="Cancel ticket"
        isLoading={busy}
        loadingText="Cancelling…"
        onClose={() => setConfirmCancel(false)}
        onConfirm={() => void cancel()}
      />
    </main>
  );
}
