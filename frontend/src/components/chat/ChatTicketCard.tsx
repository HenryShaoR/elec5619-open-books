import { useState } from "react";
import { Link } from "react-router-dom";
import {
  Check,
  ExternalLink,
  ArrowRight,
  Loader2,
  Ticket as TicketIcon,
} from "lucide-react";
import {
  createTicket,
  editTicket,
  submitTicket,
  cancelTicket,
  ticketLabels,
  type Ticket,
  type TicketInput,
  type TicketType,
} from "../../api/tickets";
import type { TicketProposal } from "../../api/chat";

export interface ChatTicketCardProps {
  initialTicket?: Ticket;
  proposal?: TicketProposal;
  onNavigate?: () => void;
}

const currencyFormatter = new Intl.NumberFormat("en-AU", {
  style: "currency",
  currency: "AUD",
});

/**
 * Unified ticket card component supporting unsaved proposals (NEW), DRAFT, OPEN, and CLOSED tickets.
 * Tracks continuous dirty state so users can save drafts, submit, edit, or cancel tickets right in chat.
 */
export function ChatTicketCard({
  initialTicket,
  proposal,
  onNavigate,
}: ChatTicketCardProps) {
  const [savedTicket, setSavedTicket] = useState<Ticket | null>(
    initialTicket ?? null,
  );

  const [subject, setSubject] = useState(
    initialTicket?.subject ?? proposal?.subject ?? "",
  );
  const [description, setDescription] = useState(
    initialTicket?.description ?? proposal?.description ?? "",
  );
  const [expected, setExpected] = useState<string>(
    initialTicket?.expectedAmount?.toString() ??
      proposal?.expectedAmount?.toString() ??
      "",
  );
  const [isbn, setIsbn] = useState<string>(
    initialTicket?.isbn ?? proposal?.isbn ?? "",
  );
  const [price, setPrice] = useState<string>(
    initialTicket?.price?.toString() ?? "",
  );

  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [justSaved, setJustSaved] = useState(false);

  const ticketType: TicketType = (savedTicket?.type ??
    proposal?.type ??
    "GENERAL") as TicketType;
  const state = savedTicket?.state; // undefined when proposal is unsaved, or "DRAFT" | "OPEN" | "CLOSED"
  const orderId = savedTicket?.orderId ?? proposal?.orderId;
  const bookCopyId = savedTicket?.bookCopyId ?? proposal?.bookCopyId;
  const bookTitle = savedTicket?.bookTitle ?? proposal?.bookTitle;
  const paidAmount = savedTicket?.paidAmount ?? proposal?.paidAmount;
  const refundableAmount =
    savedTicket?.refundableAmount ?? proposal?.refundableAmount;
  const maxRefund = refundableAmount ?? undefined;

  // Track whether any editable field differs from the last saved state
  const isDirty = (() => {
    if (!savedTicket) return true; // Unsaved proposal is always dirty until first save
    const subjectDirty = subject.trim() !== (savedTicket.subject ?? "");
    const descDirty = description.trim() !== (savedTicket.description ?? "");
    const expectedNum = expected === "" ? null : Number(expected);
    const expectedDirty =
      expectedNum !== (savedTicket.expectedAmount ?? null);
    const isbnDirty = (isbn.trim() || null) !== (savedTicket.isbn ?? null);
    const priceNum = price === "" ? null : Number(price);
    const priceDirty = priceNum !== (savedTicket.price ?? null);

    return (
      subjectDirty ||
      descDirty ||
      (ticketType === "REFUND" && expectedDirty) ||
      (ticketType === "SELL" && (isbnDirty || priceDirty))
    );
  })();

  function buildPayload(): TicketInput {
    return {
      type: ticketType,
      subject: subject.trim(),
      description: description.trim(),
      orderId: orderId ?? null,
      bookCopyId: bookCopyId ?? null,
      expectedAmount: expected === "" ? null : Number(expected),
      isbn: isbn.trim() || null,
      price: price === "" ? null : Number(price),
    };
  }

  async function handleSaveDraft() {
    if (busy) return;
    if (!subject.trim()) {
      setError("Enter a subject.");
      return;
    }
    setBusy(true);
    setError("");
    try {
      const payload = buildPayload();
      const result = savedTicket
        ? await editTicket(savedTicket.id, savedTicket.version, payload)
        : await createTicket(payload);
      setSavedTicket(result);
      setJustSaved(true);
    } catch (failure) {
      setError(
        failure instanceof Error
          ? failure.message
          : "Could not save ticket draft.",
      );
    } finally {
      setBusy(false);
    }
  }

  async function handleSubmit() {
    if (busy) return;
    if (!subject.trim()) {
      setError("Enter a subject.");
      return;
    }
    if (ticketType === "REFUND" && !expected.trim()) {
      setError("Enter an expected refund amount.");
      return;
    }
    setBusy(true);
    setError("");
    try {
      const payload = buildPayload();
      let draft = savedTicket;
      if (!draft) {
        draft = await createTicket(payload);
        setSavedTicket(draft);
      } else if (isDirty) {
        draft = await editTicket(draft.id, draft.version, payload);
        setSavedTicket(draft);
      }

      const submitted = await submitTicket(draft.id, draft.version);
      setSavedTicket(submitted);
      setJustSaved(true);
    } catch (failure) {
      setError(
        failure instanceof Error
          ? failure.message
          : "Could not submit ticket.",
      );
    } finally {
      setBusy(false);
    }
  }

  async function handleSaveChanges() {
    if (busy || !savedTicket) return;
    if (!subject.trim()) {
      setError("Enter a subject.");
      return;
    }
    if (ticketType === "REFUND" && !expected.trim()) {
      setError("Enter an expected refund amount.");
      return;
    }
    setBusy(true);
    setError("");
    try {
      const payload = buildPayload();
      const result = await editTicket(
        savedTicket.id,
        savedTicket.version,
        payload,
      );
      setSavedTicket(result);
      setJustSaved(true);
    } catch (failure) {
      setError(
        failure instanceof Error
          ? failure.message
          : "Could not save ticket changes.",
      );
    } finally {
      setBusy(false);
    }
  }

  async function handleCancelTicket() {
    if (busy || !savedTicket) return;
    setBusy(true);
    setError("");
    try {
      const cancelled = await cancelTicket(
        savedTicket.id,
        savedTicket.version,
      );
      setSavedTicket(cancelled);
    } catch (failure) {
      setError(
        failure instanceof Error
          ? failure.message
          : "Could not cancel ticket.",
      );
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="w-full max-w-full min-w-0 overflow-hidden rounded-xl border border-openbook-line bg-white p-3.5 shadow-xs transition hover:border-openbook-400 break-words">
      {/* Header */}
      <div className="flex items-start justify-between gap-2 border-b border-openbook-line/60 pb-2.5">
        <div className="min-w-0 flex-1">
          <p className="eyebrow flex items-center gap-1.5 text-[10px]">
            <TicketIcon className="h-3 w-3 text-openbook-600" />
            {ticketLabels[ticketType] || ticketType}
            {savedTicket && (
              <Link
                to={`/tickets/${savedTicket.id}`}
                onClick={onNavigate}
                className="inline-flex items-center gap-0.5 text-openbook-700 hover:underline"
              >
                #{savedTicket.id}
                <ExternalLink className="h-2.5 w-2.5" />
              </Link>
            )}
          </p>
          <h4 className="mt-0.5 truncate text-xs font-bold text-openbook-950">
            {subject || "Untitled Request"}
          </h4>
        </div>
        <span
          className={`chip shrink-0 text-[10px] uppercase tracking-wider font-semibold border ${
            state === "OPEN"
              ? "border-amber-200 bg-amber-50 text-amber-800"
              : state === "CLOSED"
                ? "border-openbook-line bg-paper-100 text-openbook-700"
                : state === "DRAFT"
                  ? "border-blue-200 bg-blue-50 text-blue-700"
                  : "border-emerald-200 bg-emerald-50 text-emerald-800"
          }`}
        >
          {state || "New"}
        </span>
      </div>

      {/* Item Context (Read-Only) */}
      {(orderId != null || bookTitle != null) && (
        <div className="mt-2.5 space-y-1 rounded-lg bg-paper-100/70 p-2 text-[11px] text-openbook-700">
          {orderId != null && (
            <p className="font-mono text-openbook-600">
              Order #{orderId} · Copy #{bookCopyId}
            </p>
          )}
          {bookTitle && (
            <p className="font-medium text-openbook-900 truncate">
              Book: {bookTitle}
            </p>
          )}
          {paidAmount != null && (
            <div className="flex flex-wrap gap-x-3 text-openbook-600">
              <span>Paid: {currencyFormatter.format(paidAmount)}</span>
              {refundableAmount != null && (
                <span className="font-semibold text-openbook-800">
                  Max refundable: {currencyFormatter.format(refundableAmount)}
                </span>
              )}
            </div>
          )}
        </div>
      )}

      {/* Form Fields: Editable for NEW, DRAFT, and OPEN states */}
      {state !== "CLOSED" ? (
        <div className="mt-2.5 min-w-0 max-w-full space-y-2 text-xs">
          <label className="block min-w-0">
            <span className="font-semibold text-openbook-800">Subject</span>
            <input
              type="text"
              value={subject}
              onChange={(e) => {
                setSubject(e.target.value);
                setJustSaved(false);
              }}
              maxLength={200}
              disabled={busy}
              className="mt-1 box-border w-full max-w-full rounded-lg border border-openbook-line bg-paper-100/70 px-2.5 py-1.5 text-xs text-openbook-950 focus:border-openbook-600 focus:outline-none disabled:opacity-50"
            />
          </label>

          <label className="block min-w-0">
            <span className="font-semibold text-openbook-800">
              Description (optional)
            </span>
            <textarea
              value={description}
              onChange={(e) => {
                setDescription(e.target.value);
                setJustSaved(false);
              }}
              maxLength={5000}
              disabled={busy}
              placeholder="Provide details about your request..."
              className="mt-1 box-border min-h-[56px] w-full max-w-full resize-y rounded-lg border border-openbook-line bg-paper-100/70 px-2.5 py-1.5 text-xs text-openbook-950 focus:border-openbook-600 focus:outline-none disabled:opacity-50 break-words [overflow-wrap:anywhere]"
            />
          </label>

          {ticketType === "REFUND" && (
            <label className="block">
              <span className="font-semibold text-openbook-800">
                Expected refund (AUD)
              </span>
              <input
                type="number"
                min="0"
                max={maxRefund}
                step="0.01"
                value={expected}
                onChange={(e) => {
                  setExpected(e.target.value);
                  setJustSaved(false);
                }}
                disabled={busy}
                placeholder={
                  maxRefund != null ? `Up to ${maxRefund.toFixed(2)}` : "0.00"
                }
                className="mt-1 w-full rounded-lg border border-openbook-line bg-paper-100/70 px-2.5 py-1.5 text-xs text-openbook-950 focus:border-openbook-600 focus:outline-none disabled:opacity-50"
              />
              <span className="mt-1 block text-[10px] text-openbook-500">
                {maxRefund != null
                  ? `Max eligible: ${currencyFormatter.format(maxRefund)}. `
                  : ""}
                Store admin confirms the final approved amount.
              </span>
            </label>
          )}

          {ticketType === "SELL" && (
            <>
              <label className="block">
                <span className="font-semibold text-openbook-800">ISBN</span>
                <input
                  type="text"
                  value={isbn}
                  readOnly={state === "OPEN"}
                  onChange={(e) => {
                    setIsbn(e.target.value);
                    setJustSaved(false);
                  }}
                  disabled={busy}
                  className="mt-1 w-full rounded-lg border border-openbook-line bg-paper-100/70 px-2.5 py-1.5 text-xs text-openbook-950 focus:border-openbook-600 focus:outline-none disabled:opacity-50 read-only:bg-paper-100"
                />
              </label>
              <label className="block">
                <span className="font-semibold text-openbook-800">
                  Asking price (AUD)
                </span>
                <input
                  type="number"
                  min="0.01"
                  step="0.01"
                  value={price}
                  onChange={(e) => {
                    setPrice(e.target.value);
                    setJustSaved(false);
                  }}
                  disabled={busy}
                  className="mt-1 w-full rounded-lg border border-openbook-line bg-paper-100/70 px-2.5 py-1.5 text-xs text-openbook-950 focus:border-openbook-600 focus:outline-none disabled:opacity-50"
                />
              </label>
            </>
          )}

          {error && (
            <p
              role="alert"
              className="rounded-lg bg-red-50 p-2 text-[11px] font-medium text-red-700"
            >
              {error}
            </p>
          )}

          {/* Action Buttons */}
          <div className="mt-3 flex flex-wrap items-center justify-between gap-2 border-t border-openbook-line/60 pt-2.5">
            {!state || state === "DRAFT" ? (
              <>
                {/* Save Draft / Saved Indicator */}
                {isDirty ? (
                  <button
                    type="button"
                    onClick={handleSaveDraft}
                    disabled={busy}
                    className="btn btn-secondary px-3 py-1.5 text-xs font-semibold"
                  >
                    {busy ? (
                      <Loader2 className="h-3 w-3 animate-spin" />
                    ) : null}
                    Save draft
                  </button>
                ) : justSaved && savedTicket ? (
                  <span className="inline-flex items-center gap-1 text-[11px] font-semibold text-emerald-700">
                    <Check className="h-3.5 w-3.5" /> Draft saved (#
                    {savedTicket.id})
                  </span>
                ) : (
                  <div />
                )}

                {/* Submit Button */}
                <button
                  type="button"
                  onClick={handleSubmit}
                  disabled={busy}
                  className="btn btn-primary px-3 py-1.5 text-xs font-semibold"
                >
                  {busy ? <Loader2 className="h-3 w-3 animate-spin" /> : null}
                  Submit
                </button>
              </>
            ) : (
              /* State === "OPEN" */
              <>
                {/* Cancel Button */}
                <button
                  type="button"
                  onClick={handleCancelTicket}
                  disabled={busy}
                  className="btn btn-secondary px-3 py-1.5 text-xs font-semibold text-red-600 hover:text-red-700"
                >
                  Cancel ticket
                </button>

                {/* Save Changes button enabled whenever dirty */}
                {isDirty ? (
                  <button
                    type="button"
                    onClick={handleSaveChanges}
                    disabled={busy}
                    className="btn btn-primary px-3 py-1.5 text-xs font-semibold"
                  >
                    {busy ? (
                      <Loader2 className="h-3 w-3 animate-spin" />
                    ) : null}
                    Save changes
                  </button>
                ) : justSaved ? (
                  <span className="inline-flex items-center gap-1 text-[11px] font-semibold text-emerald-700">
                    <Check className="h-3.5 w-3.5" /> Changes saved
                  </span>
                ) : (
                  <span className="text-[11px] text-openbook-500">
                    Awaiting admin review
                  </span>
                )}
              </>
            )}
          </div>
        </div>
      ) : (
        /* Read-Only Mode for CLOSED State */
        <div className="mt-2.5 min-w-0 max-w-full space-y-2 text-xs">
          {description && (
            <p className="whitespace-pre-wrap break-words [overflow-wrap:anywhere] text-openbook-700 leading-relaxed">
              {description}
            </p>
          )}

          <div className="rounded-lg bg-paper-100 p-2.5 text-[11px] space-y-1 min-w-0 max-w-full">
            {savedTicket?.resolution && (
              <p className="font-semibold text-openbook-900 break-words [overflow-wrap:anywhere]">
                Decision: {savedTicket.resolution}
              </p>
            )}
            {savedTicket?.approvedAmount != null && (
              <p className="text-openbook-700">
                Approved refund:{" "}
                {currencyFormatter.format(savedTicket.approvedAmount)}
              </p>
            )}
            {savedTicket?.refundStatus && (
              <p className="text-openbook-700">
                Payment status: {savedTicket.refundStatus.replaceAll("_", " ")}
              </p>
            )}
            {savedTicket?.sellerPayment && (
              <p className="text-openbook-700">
                Seller transfer:{" "}
                {currencyFormatter.format(savedTicket.sellerPayment.amount)} ·{" "}
                {savedTicket.sellerPayment.status}
              </p>
            )}
            {savedTicket?.adminNote && (
              <div className="mt-1 border-t border-openbook-line/60 pt-1 text-openbook-700 break-words [overflow-wrap:anywhere]">
                <span className="font-semibold text-openbook-900">
                  Admin note:{" "}
                </span>
                {savedTicket.adminNote}
              </div>
            )}
          </div>

          <div className="pt-1 text-right">
            <Link
              to={`/tickets/${savedTicket?.id}`}
              onClick={onNavigate}
              className="inline-flex items-center gap-1 text-[11px] font-semibold text-openbook-700 hover:underline"
            >
              View full ticket details <ArrowRight className="h-3 w-3" />
            </Link>
          </div>
        </div>
      )}
    </div>
  );
}

