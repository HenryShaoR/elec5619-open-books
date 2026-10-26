import { useCallback, useEffect, useState } from "react";
import { RefreshCw } from "lucide-react";
import {
  getAdminTicket,
  listAdminTickets,
  previewTicket,
  resolveTicket,
  ticketLabels,
  type Ticket,
  type TicketPreview,
  type TicketResolution,
  type TicketType,
} from "../../api/tickets";
import { AddCopiesModal } from "../../components/admin/AddCopiesModal";
import type { CopyRequest } from "../../types/book";
import { TicketDetails } from "../../components/tickets/TicketDetails";
import TabSelector from "../../components/TabSelector";

const money = new Intl.NumberFormat("en-AU", {
  style: "currency",
  currency: "AUD",
});
export function TicketsPanel({ type }: { type: TicketType }) {
  const [state, setState] = useState<"OPEN" | "CLOSED">("OPEN");
  const [tickets, setTickets] = useState<Ticket[]>([]);
  const [selected, setSelected] = useState<Ticket | null>(null);
  const [revision, setRevision] = useState(0);
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  useEffect(() => {
    let active = true;
    listAdminTickets(type, state)
      .then((items) => {
        if (active) {
          setTickets(items);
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
  }, [type, state, revision]);
  function update(ticket: Ticket) {
    setSelected(ticket);
    setRevision((value) => value + 1);
  }
  return (
    <section className="py-7">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <p className="eyebrow">Requests</p>
          <h1 className="mt-1 font-serif text-3xl font-bold text-openbook-900">
            {type === "GENERAL" ? "General tickets" : ticketLabels[type]}
          </h1>
        </div>
        <div className="flex flex-wrap items-center gap-3">
          <TabSelector<"OPEN" | "CLOSED">
            value={state}
            setValue={(value) => {
              setState(value);
              setSelected(null);
              setLoading(true);
            }}
            options={[
              { value: "OPEN", label: "Open" },
              { value: "CLOSED", label: "Closed" },
            ]}
          />
          <button
            className="btn btn-secondary"
            onClick={() => setRevision((value) => value + 1)}
          >
            <RefreshCw className="h-4 w-4" /> Refresh
          </button>
        </div>
      </div>
      {error && (
        <p
          role="alert"
          className="mt-4 rounded-lg bg-red-50 p-3 text-sm text-red-700"
        >
          {error}
        </p>
      )}
      <div className="mt-6 grid items-start gap-6 lg:grid-cols-[minmax(240px,0.8fr)_minmax(0,1.5fr)]">
        <div className="space-y-3">
          {loading ? (
            <p className="p-5 text-sm text-openbook-600">Loading tickets…</p>
          ) : tickets.length === 0 ? (
            <div className="surface-card p-8 text-center text-sm text-openbook-500">
              No {state.toLowerCase()} requests.
            </div>
          ) : (
            tickets.map((ticket) => (
              <button
                key={ticket.id}
                onClick={() => setSelected(ticket)}
                className={`surface-card block w-full p-5 text-left transition hover:border-openbook-400 ${selected?.id === ticket.id ? "ring-2 ring-openbook-500" : ""}`}
              >
                <div className="flex justify-between gap-3 text-xs text-openbook-500">
                  <span>
                    #{ticket.id} · {ticket.requesterName}
                  </span>
                  <span>
                    {new Date(ticket.updatedAt).toLocaleDateString("en-AU")}
                  </span>
                </div>
                <p className="mt-2 break-words font-semibold text-openbook-900">
                  {ticket.subject}
                </p>
                <p className="mt-1 line-clamp-2 text-sm text-openbook-600">
                  {ticket.description}
                </p>
                {ticket.resolution && (
                  <p className="mt-2 text-xs font-semibold text-openbook-600">
                    {ticket.resolution}
                  </p>
                )}
              </button>
            ))
          )}
        </div>
        {selected ? (
          <TicketReview
            key={`${selected.id}-${revision}`}
            initial={selected}
            onUpdated={update}
          />
        ) : (
          <div className="rounded-2xl border border-dashed border-openbook-line p-12 text-center text-sm text-openbook-500">
            Select a ticket to review its details.
          </div>
        )}
      </div>
    </section>
  );
}

function TicketReview({
  initial,
  onUpdated,
}: {
  initial: Ticket;
  onUpdated: (ticket: Ticket) => void;
}) {
  const [ticket, setTicket] = useState(initial);
  const [preview, setPreview] = useState<TicketPreview | null>(null);
  const [amountCents, setAmountCents] = useState(0);
  const [received, setReceived] = useState(false);
  const [note, setNote] = useState("");
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [sellModal, setSellModal] = useState(false);
  const load = useCallback(
    () =>
      getAdminTicket(initial.id)
        .then(async (current) => {
          setTicket(current);
          setPreview(null);
          setReceived(false);
          if (
            current.state === "OPEN" &&
            ["RETURN", "REFUND"].includes(current.type)
          ) {
            const result = await previewTicket(current.id);
            setPreview(result);
            setAmountCents(
              Math.round(
                Math.min(
                  current.expectedAmount ?? result.refundAmount ?? 0,
                  result.maxRefundAmount,
                ) * 100,
              ),
            );
          }
        })
        .catch((failure: unknown) => {
          setError(
            failure instanceof Error
              ? failure.message
              : "Could not load the ticket.",
          );
        })
        .finally(() => setLoading(false)),
    [initial.id],
  );
  useEffect(() => {
    void load();
  }, [load]);
  const sellerPaymentStatus = ticket.sellerPayment?.status;
  useEffect(() => {
    const refundPending =
      ticket.refundStatus &&
      ["REQUESTED", "PROCESSING", "PENDING"].includes(ticket.refundStatus);
    const sellerPending =
      sellerPaymentStatus &&
      ["REQUESTED", "PROCESSING"].includes(sellerPaymentStatus);
    if (!refundPending && !sellerPending) return;
    let active = true;
    const timer = window.setInterval(() => {
      getAdminTicket(ticket.id)
        .then((updated) => {
          if (active) setTicket(updated);
        })
        .catch(() => {});
    }, 5000);
    return () => {
      active = false;
      window.clearInterval(timer);
    };
  }, [ticket.id, ticket.refundStatus, sellerPaymentStatus]);

  async function resolve(resolution: TicketResolution, copy?: CopyRequest) {
    setBusy(true);
    setError("");
    try {
      const amount =
        ticket.type === "RETURN"
          ? (preview?.refundAmount ?? undefined)
          : ticket.type === "REFUND"
            ? amountCents / 100
            : undefined;
      onUpdated(
        await resolveTicket(ticket, resolution, note, amount, received, copy),
      );
    } catch (failure) {
      setError(
        failure instanceof Error
          ? failure.message
          : "Could not resolve this ticket.",
      );
      await load();
      if (copy) throw failure;
    } finally {
      setBusy(false);
    }
  }
  const approvalBlocked =
    loading ||
    busy ||
    ((ticket.type === "RETURN" || ticket.type === "REFUND") && !preview) ||
    (ticket.type === "RETURN" && !received) ||
    (ticket.type === "SELL" && !ticket.sellerPayoutReady);
  return (
    <div className="surface-card p-6 sm:p-7">
      <TicketDetails ticket={ticket} />
      {loading && (
        <p className="mt-4 text-sm text-openbook-500">
          Refreshing ticket details…
        </p>
      )}
      {error && (
        <p
          role="alert"
          className="mt-4 rounded-lg bg-red-50 p-3 text-sm text-red-700"
        >
          {error}
        </p>
      )}
      {ticket.state === "OPEN" && (
        <div className="mt-6 space-y-5 border-t border-openbook-line pt-6">
          {ticket.type === "RETURN" && preview && (
            <div className="rounded-xl border border-openbook-line bg-paper-50 p-4">
              <p className="text-sm text-openbook-600">
                {preview.borrowedWeeks} week(s) ×{" "}
                {money.format(preview.weeklyRent ?? 0)} rent
              </p>
              <p className="mt-2 font-serif text-2xl font-bold">
                Refund: {money.format(preview.refundAmount ?? 0)}
              </p>
              <label className="mt-4 flex items-start gap-3 text-sm">
                <input
                  type="checkbox"
                  checked={received}
                  onChange={(event) => setReceived(event.target.checked)}
                  className="mt-0.5 accent-openbook-600"
                />
                I have received this physical book.
              </label>
            </div>
          )}
          {ticket.type === "REFUND" && preview && (
            <div className="rounded-xl border border-openbook-line bg-paper-50 p-4">
              <div className="flex justify-between gap-3 text-sm text-openbook-600">
                <span>Previously refunded or committed</span>
                <span>{money.format(preview.refundedAmount)}</span>
              </div>
              <label
                htmlFor={`refund-${ticket.id}`}
                className="mt-4 block font-semibold"
              >
                Refund amount: {money.format(amountCents / 100)}
              </label>
              <input
                id={`refund-${ticket.id}`}
                type="range"
                min={0}
                max={Math.round(preview.maxRefundAmount * 100)}
                step={1}
                value={amountCents}
                onChange={(event) => setAmountCents(Number(event.target.value))}
                className="mt-3 w-full accent-openbook-600"
              />
              <div className="mt-1 flex justify-between text-xs text-openbook-500">
                <span>{money.format(0)}</span>
                <span>{money.format(preview.maxRefundAmount)}</span>
              </div>
              <p className="mt-3 text-xs text-openbook-600">
                Approval automatically starts the refund to the original payment
                method.
              </p>
            </div>
          )}
          {ticket.type === "SELL" && (
            <p className="rounded-xl bg-paper-100 p-4 text-sm text-openbook-600">
              The bookstore pays the seller {money.format(ticket.price ?? 0)}.
              Use Add Copies to set the resale and rental prices for one
              pre-owned copy.
              {!ticket.sellerPayoutReady && (
                <span className="mt-2 block font-semibold text-amber-800">
                  The seller must finish Stripe payout setup on the Sell page
                  before approval. Refresh after setup.
                </span>
              )}
            </p>
          )}
          <label className="block">
            <span className="field-label">Final note (optional)</span>
            <textarea
              className="field-input min-h-24"
              value={note}
              maxLength={2000}
              onChange={(event) => setNote(event.target.value)}
            />
          </label>
          <div className="flex flex-wrap justify-end gap-3">
            <button
              className="btn btn-secondary"
              disabled={busy || loading}
              onClick={() => void resolve("REJECTED")}
            >
              Reject
            </button>
            <button
              className="btn btn-primary"
              disabled={approvalBlocked}
              onClick={() =>
                ticket.type === "SELL"
                  ? setSellModal(true)
                  : void resolve(
                      ticket.type === "GENERAL" ? "RESOLVED" : "APPROVED",
                    )
              }
            >
              {busy
                ? "Saving…"
                : ticket.type === "GENERAL"
                  ? "Resolve ticket"
                  : ticket.type === "RETURN"
                    ? "Confirm return"
                    : ticket.type === "REFUND"
                      ? "Approve refund"
                      : "Approve & add copy"}
            </button>
          </div>
        </div>
      )}
      {sellModal && (
        <AddCopiesModal
          title="Approve purchase & add copy"
          confirmText="Approve, pay & add copy"
          buyPriceLabel="Resale Price (AUD)"
          initialValues={{
            isNew: false,
            buyPrice: ticket.price,
            rentPrice: null,
            amount: 1,
          }}
          fixedQuantity={1}
          fixedCondition={false}
          onClose={() => setSellModal(false)}
          onSubmit={(copy) => resolve("APPROVED", copy)}
        >
          <p>
            Pay the seller <strong>{money.format(ticket.price ?? 0)}</strong>{" "}
            through Stripe test mode and add this copy to bookstore inventory.
          </p>
          <p className="mt-2">
            ISBN: {ticket.isbn}. Set the price customers will pay below.
          </p>
        </AddCopiesModal>
      )}
    </div>
  );
}
