import { Trash2 } from "lucide-react";

type QuantitySelectorProps = {
  quantity: number;
  setQuantity: (quantity: number) => void;
  maxQuantity?: number;
  addText?: string;
  className?: string;
};

export function QuantitySelector({
  quantity,
  setQuantity,
  maxQuantity = Infinity,
  addText = "Add",
  className = "",
}: QuantitySelectorProps) {
  return (
    <div
      className={`h-10 w-32 flex items-center rounded-xl border border-openbook-line bg-white shadow-2xs ${className}`}
    >
      {quantity > 0 ? (
        <>
          <button
            type="button"
            onClick={() => setQuantity(quantity - 1)}
            className="flex h-full min-w-10 rounded-l-xl cursor-pointer text-base font-semibold text-openbook-700 transition-colors hover:bg-paper-100 items-center justify-center"
            aria-label="Decrease quantity"
          >
            {quantity === 1 ? <Trash2 className="h-4 w-4" /> : "−"}
          </button>
          <span className="flex h-full min-w-10 w-full items-center justify-center border-x border-openbook-line px-2 text-sm font-semibold tabular-nums text-openbook-900">
            {quantity}
          </span>
          <button
            type="button"
            onClick={() => setQuantity(quantity + 1)}
            disabled={quantity >= maxQuantity}
            className="flex h-full min-w-10 rounded-r-xl cursor-pointer text-base font-semibold text-openbook-700 transition-colors hover:bg-paper-100 items-center justify-center disabled:cursor-not-allowed disabled:text-paper-300"
            aria-label="Increase quantity"
          >
            +
          </button>
        </>
      ) : (
        <button
          type="button"
          disabled={maxQuantity === 0}
          onClick={() => setQuantity(1)}
          className="btn btn-primary h-full w-full rounded-xl px-4 text-xs font-semibold"
        >
          {addText}
        </button>
      )}
    </div>
  );
}
