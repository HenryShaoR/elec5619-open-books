import { useEffect, useRef, useState } from "react";
import { createPortal } from "react-dom";
import { X } from "lucide-react";
import { ApiError } from "../../api/auth";
import {
  createTicket,
  editTicket,
  submitTicket,
  ticketLabels,
  type Ticket,
  type TicketInput,
} from "../../api/tickets";

interface Props {
  initial: TicketInput;
  ticket?: Ticket;
  maxRefund?: number;
  onClose: () => void;
  onSaved: (ticket: Ticket) => void;
}

export function TicketFormModal({
  initial,
  ticket,
  maxRefund,
  onClose,
  onSaved,
}: Props) {
  const dialog = useRef<HTMLDialogElement>(null);
  const backdropPointerDown = useRef(false);
  const [saved, setSaved] = useState(ticket);
  const [subject, setSubject] = useState(initial.subject);
  const [description, setDescription] = useState(initial.description ?? "");
  const [expected, setExpected] = useState(
    initial.expectedAmount?.toString() ?? "",
  );
  const [isbn, setIsbn] = useState(initial.isbn ?? "");
  const [price, setPrice] = useState(initial.price?.toString() ?? "");
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [stale, setStale] = useState(false);

  useEffect(() => {
    const element = dialog.current;
    element?.showModal();
    return () => element?.close();
  }, []);

  async function save(submit: boolean) {
    if (busy || stale) return;
    if ((submit || saved?.state === "OPEN") && !subject.trim()) {
      setError("Enter a subject.");
      return;
    }
    if (
      initial.type === "REFUND" &&
      (submit || saved?.state === "OPEN") &&
      !expected.trim()
    ) {
      setError("Enter an expected refund amount.");
      return;
    }
    const payload: TicketInput = {
      ...initial,
      subject: subject.trim(),
      description: description.trim(),
      expectedAmount: expected === "" ? null : Number(expected),
      isbn: isbn || null,
      price: price === "" ? null : Number(price),
    };
    setBusy(true);
    setError("");
    try {
      const draft = saved
        ? await editTicket(saved.id, saved.version, payload)
        : await createTicket(payload);
      // Keep the saved draft if submission fails, so retry never creates a duplicate.
      setSaved(draft);
      const result =
        submit && draft.state === "DRAFT"
          ? await submitTicket(draft.id, draft.version)
          : draft;
      onSaved(result);
    } catch (failure) {
      setError(
        failure instanceof Error
          ? failure.message
          : "Could not save your ticket.",
      );
      if (failure instanceof ApiError && failure.status === 409) setStale(true);
    } finally {
      setBusy(false);
    }
  }

  return createPortal(
    <dialog
      ref={dialog}
      aria-labelledby="ticket-form-title"
      onCancel={(event) => {
        event.preventDefault();
        if (!busy) onClose();
      }}
      onPointerDown={(event) => {
        const bounds = event.currentTarget.getBoundingClientRect();
        backdropPointerDown.current =
          event.target === event.currentTarget &&
          (event.clientX < bounds.left ||
            event.clientX > bounds.right ||
            event.clientY < bounds.top ||
            event.clientY > bounds.bottom);
      }}
      onPointerCancel={() => {
        backdropPointerDown.current = false;
      }}
      onClick={(event) => {
        // A selection drag can start in an input and produce a click on the dialog.
        const startedOnBackdrop = backdropPointerDown.current;
        backdropPointerDown.current = false;
        if (!startedOnBackdrop || event.target !== event.currentTarget || busy)
          return;
        const bounds = event.currentTarget.getBoundingClientRect();
        if (
          event.clientX < bounds.left ||
          event.clientX > bounds.right ||
          event.clientY < bounds.top ||
          event.clientY > bounds.bottom
        )
          onClose();
      }}
      className="m-auto max-h-[90vh] w-[calc(100%-2rem)] max-w-lg overflow-y-auto rounded-2xl border border-openbook-line bg-paper-50 p-0 text-openbook-900 shadow-pop backdrop:bg-black/50"
    >
      <form
        className="space-y-5 p-6 sm:p-8"
        onSubmit={(event) => {
          event.preventDefault();
          void save(true);
        }}
      >
        <div className="flex items-start justify-between gap-4">
          <div>
            <p className="eyebrow">
              {saved
                ? `Ticket #${saved.id} · ${saved.state.toLowerCase()}`
                : "New request"}
            </p>
            <h2
              id="ticket-form-title"
              className="mt-1 font-serif text-2xl font-bold"
            >
              {ticketLabels[initial.type]}
            </h2>
          </div>
          <button
            type="button"
            disabled={busy}
            onClick={onClose}
            aria-label="Close ticket form"
            className="btn btn-secondary p-2"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
        {initial.orderId != null && (
          <p className="text-sm text-openbook-600">
            Order #{initial.orderId} · Copy #{initial.bookCopyId}
          </p>
        )}
        <label className="block">
          <span className="field-label">Subject</span>
          <input
            className="field-input"
            value={subject}
            onChange={(e) => setSubject(e.target.value)}
            maxLength={200}
          />
        </label>
        <label className="block">
          <span className="field-label">Description (optional)</span>
          <textarea
            className="field-input min-h-28"
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            maxLength={5000}
            placeholder="Tell the admin about your request."
          />
        </label>
        {initial.type === "REFUND" && (
          <label className="block">
            <span className="field-label">Expected refund (AUD, required)</span>
            <input
              className="field-input"
              type="number"
              required
              min={0}
              max={maxRefund}
              step="0.01"
              value={expected}
              onChange={(e) => setExpected(e.target.value)}
            />
            <span className="mt-2 block text-xs text-openbook-600">
              {maxRefund != null ? `Up to $${maxRefund.toFixed(2)}. ` : ""}The
              admin decides the final amount.
            </span>
          </label>
        )}
        {initial.type === "RETURN" && (
          <p className="rounded-xl bg-paper-100 p-3 text-sm text-openbook-600">
            After the admin receives your book, your refund is calculated from
            the price paid minus the rental charge. Part of a week counts as a
            full week.
          </p>
        )}
        {initial.type === "SELL" && (
          <>
            <label className="block">
              <span className="field-label">ISBN</span>
              <input
                className="field-input"
                value={isbn}
                readOnly={saved?.state === "OPEN"}
                maxLength={32}
                onChange={(e) => setIsbn(e.target.value)}
              />
            </label>
            <label className="block">
              <span className="field-label">Asking price (AUD)</span>
              <input
                className="field-input"
                type="number"
                min="0.01"
                max="99999999.99"
                step="0.01"
                value={price}
                onChange={(e) => setPrice(e.target.value)}
              />
            </label>
            <p className="text-sm text-openbook-600">
              The bookstore buys your pre-owned copy for the requested amount
              after approval. Complete Stripe payout setup on the Sell page to
              receive a test transfer.
            </p>
          </>
        )}
        {error && (
          <p
            role="alert"
            className="rounded-lg bg-red-50 p-3 text-sm text-red-700"
          >
            {error}
            {stale &&
              " Close this form and refresh the ticket before continuing."}
          </p>
        )}
        <div className="flex flex-wrap justify-end gap-3 border-t border-openbook-line pt-5">
          <button
            type="button"
            onClick={onClose}
            disabled={busy}
            className="btn btn-secondary"
          >
            Close
          </button>
          {saved?.state !== "OPEN" && (
            <button
              type="button"
              disabled={busy || stale}
              onClick={() => void save(false)}
              className="btn btn-secondary"
            >
              Save draft
            </button>
          )}
          <button
            type="submit"
            disabled={busy || stale}
            className="btn btn-primary"
          >
            {busy
              ? "Saving…"
              : saved?.state === "OPEN"
                ? "Save changes"
                : "Submit ticket"}
          </button>
        </div>
      </form>
    </dialog>,
    document.body,
  );
}
