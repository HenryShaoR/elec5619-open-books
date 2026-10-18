import { Trash2 } from "lucide-react";

type QuantitySelectorProps = {
  quantity: number;
  setQuantity: (quantity: number) => void;
  maxQuantity?: number;
  addText?: string;
  className?: string;
}

export function QuantitySelector({ quantity, setQuantity, maxQuantity = Infinity, addText = "Add", className = "" }: QuantitySelectorProps) {
  return (
    <div className={`h-10 w-32 flex items-center rounded-lg border border-openbook-line ${className}`}>
      {quantity > 0 ?
        <>

          <button
            type="button"
            onClick={() => setQuantity(quantity - 1)}
            className="flex h-full min-w-10 rounded-l-lg cursor-pointer text-xl font-medium text-openbook-600 transition-colors hover:bg-openbook-100 items-center justify-center"
            aria-label={`Decrease quantity`}
          >
            {quantity === 1 ?
              <Trash2 className="h-4 w-4" /> :
              "-"
            }
          </button>
          <span className="flex h-full min-w-10 w-full items-center justify-center border-x border-openbook-line px-3 text-sm font-semibold text-openbook-900">
            {quantity}
          </span>
          <button
            type="button"
            onClick={() => setQuantity(quantity + 1)}
            disabled={quantity >= maxQuantity}
            className="h-full min-w-10 rounded-r-lg cursor-pointer text-xl font-medium text-openbook-600 transition-colors hover:bg-openbook-100 disabled:cursor-not-allowed disabled:text-openbook-400"
            aria-label={`Increase quantity`}
          >
            +
          </button>
        </> :
        <button
          type="button"
          disabled={maxQuantity === 0}
          onClick={() => setQuantity(1)}
          className="h-full w-full cursor-pointer rounded-lg bg-openbook-600 px-4 text-sm font-semibold text-white hover:bg-openbook-700 disabled:cursor-not-allowed disabled:bg-gray-200 disabled:text-gray-500"
        >
          {addText}
        </button>
      }
    </div>
  );
}