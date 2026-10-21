import { useEffect, useState } from "react";
import { History } from "lucide-react";
import { Loading } from "../components/Loading";
import { getPurchaseHistory, type PurchaseOrder } from "../api/purchaseHistory";
import { OrderCard } from "../components/orders/OrderCard";
import { BackButton } from "../components/BackButton";

const PAGE_SIZE = 10;

export default function PurchaseHistoryPage() {
  const [orders, setOrders] = useState<PurchaseOrder[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [page, setPage] = useState(1);

  useEffect(() => {
    getPurchaseHistory()
      .then(setOrders)
      .catch(() => setError("Failed to load purchase history"))
      .finally(() => setLoading(false));
  }, []);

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

      {loading ? (
        <Loading
          className="my-24 flex flex-col items-center justify-center gap-3 text-openbook-600"
          spinnerClassName="h-8 w-8 text-openbook-600"
          message="Loading purchase history…"
        />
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
    </main>
  );
}
