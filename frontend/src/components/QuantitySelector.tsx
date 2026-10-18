import { Trash2 } from "lucide-react";

export function QuantitySelector({ quantity, setQuantity, maxQuantity = Infinity }: { quantity: number, setQuantity: (quantity: number) => void, maxQuantity?: number }) {
  if (quantity === 0) {
    return (
      <button
        type="button"
        disabled={maxQuantity === 0}
        onClick={() => setQuantity(1)}
        className="h-10.5 w-28 cursor-pointer rounded-lg bg-openbook-600 px-4 text-sm font-semibold text-white hover:bg-openbook-700 disabled:cursor-not-allowed disabled:bg-gray-200 disabled:text-gray-500"
      >
        Buy
      </button>
    );
  }
  return (
    <div className="flex items-center rounded-lg border border-openbook-line">
      <button
        type="button"
        onClick={() => setQuantity(quantity - 1)}
        className="flex h-10 w-10 rounded-l-lg cursor-pointer text-xl font-medium text-openbook-600 transition-colors hover:bg-openbook-100 items-center justify-center"
        aria-label={`Decrease quantity`}
      >
        {quantity === 1 ?
          <Trash2 className="h-4 w-4" /> :
          "-"
        }
      </button>
      <span className="flex h-10 min-w-10 items-center justify-center border-x border-openbook-line px-3 text-sm font-semibold text-openbook-900">
        {quantity}
      </span>
      <button
        type="button"
        onClick={() => setQuantity(quantity + 1)}
        disabled={quantity >= maxQuantity}
        className="h-10 w-10 rounded-r-lg cursor-pointer text-xl font-medium text-openbook-600 transition-colors hover:bg-openbook-100 disabled:cursor-not-allowed disabled:text-openbook-400"
        aria-label={`Increase quantity`}
      >
        +
      </button>
    </div>
  );
}