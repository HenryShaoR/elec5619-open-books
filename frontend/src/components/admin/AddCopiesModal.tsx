import { useEffect, useRef, useState, type ReactNode } from "react";
import { createPortal } from "react-dom";
import { X } from "lucide-react";
import type { CopyRequest } from "../../types/book";

interface AddCopiesModalProps {
  title?: string;
  confirmText?: string;
  buyPriceLabel?: string;
  initialValues?: Partial<CopyRequest>;
  fixedQuantity?: number;
  fixedCondition?: boolean;
  children?: ReactNode;
  onSubmit: (copy: CopyRequest) => Promise<void>;
  onClose: () => void;
}

/** Shared inventory form for adding physical copies from admin workflows. */
export function AddCopiesModal({
  title = "Add Copies",
  confirmText = "Add Copies",
  buyPriceLabel = "Buy Price ($)",
  initialValues,
  fixedQuantity,
  fixedCondition,
  children,
  onSubmit,
  onClose,
}: AddCopiesModalProps) {
  const dialog = useRef<HTMLDialogElement>(null);
  const backdropPointerDown = useRef(false);
  const [isNew, setIsNew] = useState(
    fixedCondition ?? initialValues?.isNew ?? true,
  );
  const [buyPrice, setBuyPrice] = useState(
    initialValues?.buyPrice?.toString() ?? "",
  );
  const [canBorrow, setCanBorrow] = useState(initialValues?.rentPrice != null);
  const [rentPrice, setRentPrice] = useState(
    initialValues?.rentPrice?.toString() ?? "",
  );
  const [amount, setAmount] = useState(
    (fixedQuantity ?? initialValues?.amount ?? 1).toString(),
  );
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    const element = dialog.current;
    element?.showModal();
    return () => element?.close();
  }, []);

  async function submit(event: React.FormEvent) {
    event.preventDefault();
    if (busy) return;
    const buy = Number(buyPrice);
    const rent = canBorrow ? Number(rentPrice) : null;
    const quantity = fixedQuantity ?? Number(amount);
    if (!buyPrice.trim() || !Number.isFinite(buy) || buy < 0) {
      setError("Please enter a valid buy price.");
      return;
    }
    if (
      canBorrow &&
      (!rentPrice.trim() || rent == null || !Number.isFinite(rent) || rent < 0)
    ) {
      setError("Please enter a valid rent price for borrowing.");
      return;
    }
    if (!Number.isInteger(quantity) || quantity < 1 || quantity > 100) {
      setError("Enter a whole number of copies between 1 and 100.");
      return;
    }
    setBusy(true);
    setError("");
    try {
      await onSubmit({
        isNew: fixedCondition ?? isNew,
        buyPrice: buy,
        rentPrice: rent,
        amount: quantity,
      });
    } catch (failure) {
      setError(
        failure instanceof Error ? failure.message : "Could not add copies.",
      );
    } finally {
      setBusy(false);
    }
  }

  return createPortal(
    <dialog
      ref={dialog}
      aria-labelledby="add-copies-title"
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
      className="m-auto max-h-[90vh] w-[calc(100%-2rem)] max-w-md overflow-y-auto rounded-2xl border border-openbook-line bg-white p-6 text-openbook-900 shadow-pop backdrop:bg-black/40 backdrop:backdrop-blur-xs"
    >
      <div className="flex items-center justify-between gap-3 border-b border-openbook-line pb-3">
        <h2 id="add-copies-title" className="text-base font-bold">
          {title}
        </h2>
        <button
          type="button"
          disabled={busy}
          onClick={onClose}
          aria-label="Close add copies"
          className="text-openbook-400 hover:text-openbook-700"
        >
          <X className="h-5 w-5" />
        </button>
      </div>
      {children && (
        <div className="mt-4 text-sm text-openbook-600">{children}</div>
      )}
      {error && (
        <p
          role="alert"
          className="mt-4 rounded-xl border border-red-200 bg-red-50 p-3 text-xs text-red-700"
        >
          {error}
        </p>
      )}
      <form onSubmit={(event) => void submit(event)} className="mt-4 space-y-4">
        {fixedCondition == null && (
          <fieldset disabled={busy}>
            <legend className="mb-1 text-xs font-semibold text-openbook-700">
              Condition
            </legend>
            <div className="grid grid-cols-2 gap-2">
              {[
                { label: "Brand New", value: true },
                { label: "Pre-Owned", value: false },
              ].map((condition) => (
                <button
                  key={condition.label}
                  type="button"
                  aria-pressed={isNew === condition.value}
                  onClick={() => setIsNew(condition.value)}
                  className={`rounded-xl border py-2 text-xs font-semibold transition disabled:cursor-default ${isNew === condition.value ? "border-openbook-600 bg-openbook-50 text-openbook-900" : "border-openbook-line bg-white text-openbook-600 hover:bg-openbook-50/50"}`}
                >
                  {condition.label}
                </button>
              ))}
            </div>
          </fieldset>
        )}
        <label className="block">
          <span className="mb-1 block text-xs font-semibold text-openbook-700">
            {buyPriceLabel}
          </span>
          <input
            type="number"
            min="0"
            max="99999999.99"
            step="0.01"
            required
            disabled={busy}
            value={buyPrice}
            onChange={(event) => setBuyPrice(event.target.value)}
            placeholder="e.g. 19.99"
            className="field-input text-xs"
          />
        </label>
        <div className="space-y-2 rounded-xl border border-openbook-line/80 bg-openbook-50/40 p-3">
          <label className="flex cursor-pointer items-center gap-2 text-xs font-semibold text-openbook-800">
            <input
              type="checkbox"
              disabled={busy}
              checked={canBorrow}
              onChange={(event) => setCanBorrow(event.target.checked)}
              className="h-4 w-4 accent-openbook-600"
            />
            Allow Borrowing / Renting
          </label>
          {canBorrow && (
            <label className="block pt-1">
              <span className="mb-1 block text-xs font-semibold text-openbook-700">
                Rent Price ($)
              </span>
              <input
                type="number"
                min="0"
                max="99999999.99"
                step="0.01"
                required
                disabled={busy}
                value={rentPrice}
                onChange={(event) => setRentPrice(event.target.value)}
                placeholder="e.g. 4.99"
                className="field-input bg-white text-xs"
              />
            </label>
          )}
        </div>
        <label className="block">
          <span className="mb-1 block text-xs font-semibold text-openbook-700">
            Number of Copies to Add
          </span>
          <input
            type="number"
            min="1"
            max="100"
            step="1"
            required
            readOnly={fixedQuantity != null}
            disabled={busy}
            value={amount}
            onChange={(event) => setAmount(event.target.value)}
            className="field-input text-xs"
          />
        </label>
        <div className="flex justify-end gap-2 pt-2">
          <button
            type="button"
            disabled={busy}
            onClick={onClose}
            className="btn btn-secondary text-xs"
          >
            Cancel
          </button>
          <button
            type="submit"
            disabled={busy}
            className="btn btn-primary text-xs"
          >
            {busy ? "Saving…" : confirmText}
          </button>
        </div>
      </form>
    </dialog>,
    document.body,
  );
}
