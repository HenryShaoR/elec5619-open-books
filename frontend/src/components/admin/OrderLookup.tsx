import {
  useEffect,
  useId,
  useRef,
  useState,
  type FormEvent,
  type ReactNode,
} from "react";
import { Search } from "lucide-react";
import { getAdminOrder } from "../../api/adminOrders";
import type { PurchaseOrder } from "../../api/purchaseHistory";
import { Loading } from "../Loading";
import { OrderCard } from "../orders/OrderCard";

interface OrderLookupProps {
  lookupOrder?: (orderId: number) => Promise<PurchaseOrder | null>;
  children?: (order: PurchaseOrder) => ReactNode;
}

/** Owns search state; consumers supply the actions shown for the found order. */
export function OrderLookup({
  lookupOrder = getAdminOrder,
  children,
}: OrderLookupProps) {
  const inputId = useId();
  const [query, setQuery] = useState("");
  const [order, setOrder] = useState<PurchaseOrder | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const requestVersion = useRef(0);

  useEffect(
    () => () => {
      requestVersion.current += 1;
    },
    [],
  );

  async function search(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const version = ++requestVersion.current;
    const value = query.trim();
    const orderId = Number(value);
    setOrder(null);
    setError("");

    if (
      !/^\d+$/.test(value) ||
      !Number.isSafeInteger(orderId) ||
      orderId <= 0
    ) {
      setLoading(false);
      setError("Enter a valid Order ID using a positive whole number.");
      return;
    }

    setLoading(true);
    try {
      const result = await lookupOrder(orderId);
      if (version !== requestVersion.current) return;
      setOrder(result);
      if (!result) setError(`No order found with ID #${orderId}.`);
    } catch (failure) {
      if (version !== requestVersion.current) return;
      setError(
        failure instanceof Error
          ? failure.message
          : "Couldn't load the order. Please try again.",
      );
    } finally {
      if (version === requestVersion.current) setLoading(false);
    }
  }

  return (
    <div className="mt-6 space-y-6">
      <form
        onSubmit={search}
        className="rounded-2xl border border-openbook-line bg-white p-5 sm:p-6"
      >
        <label
          htmlFor={inputId}
          className="block text-sm font-semibold text-openbook-900"
        >
          Order ID
        </label>
        <div className="mt-2 flex flex-col gap-3 sm:flex-row">
          <input
            id={inputId}
            type="text"
            inputMode="numeric"
            autoComplete="off"
            placeholder="Enter an Order ID"
            value={query}
            onChange={(event) => {
              requestVersion.current += 1;
              setQuery(event.target.value);
              setOrder(null);
              setError("");
              setLoading(false);
            }}
            aria-invalid={Boolean(error)}
            aria-describedby={`${inputId}-help${error ? ` ${inputId}-error` : ""}`}
            className="min-w-0 flex-1 rounded-lg border border-openbook-line px-4 py-3 text-sm text-openbook-900 focus:outline-none focus:ring-2 focus:ring-openbook-500"
          />
          <button
            type="submit"
            disabled={loading}
            className="inline-flex cursor-pointer items-center justify-center gap-2 rounded-lg bg-openbook-600 px-5 py-3 text-sm font-semibold text-white transition hover:bg-openbook-700 disabled:cursor-wait disabled:opacity-50"
          >
            <Search className="h-4 w-4" />
            {loading ? "Searching…" : "Search Order"}
          </button>
        </div>
        <p id={`${inputId}-help`} className="mt-3 text-sm text-openbook-600">
          Use the Order ID shown in the customer's purchase history.
        </p>
      </form>

      {error && (
        <p
          id={`${inputId}-error`}
          role="alert"
          className="rounded-lg border border-red-200 bg-red-50 p-4 text-sm text-red-700"
        >
          {error}
        </p>
      )}
      {loading && (
        <Loading
          className="flex items-center justify-center gap-3 py-10 text-openbook-600"
          message="Searching for order…"
        />
      )}
      {order && (children ? children(order) : <OrderCard order={order} />)}
      {!loading && !error && !order && (
        <p className="rounded-2xl border border-dashed border-openbook-line p-10 text-center text-sm text-openbook-600">
          Search by Order ID to view the order's books, quantities and total.
        </p>
      )}
    </div>
  );
}
