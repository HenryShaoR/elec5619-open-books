import { useEffect, useState } from "react";
import { Link } from "react-router-dom";
import { History } from "lucide-react";
import { Loading } from "../components/Loading";
import { getPurchaseHistory, type PurchaseOrder } from "../api/purchaseHistory";
import { OrderCard } from "../components/orders/OrderCard";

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
  const visibleOrders = orders.slice((page - 1) * PAGE_SIZE, page * PAGE_SIZE);

  return (
    <div className="min-h-screen bg-white">
      <main className="mx-auto max-w-[1400px] px-6 py-10 sm:px-10 lg:px-16">
        <div className="border-b border-openbook-line pb-8">
          <p className="text-sm font-semibold tracking-[0.18em] text-openbook-500 uppercase">
            Purchase History
          </p>
          <h1 className="mt-2 font-serif text-4xl font-bold text-openbook-900">
            Your purchase and borrowing history
          </h1>
        </div>

        {loading ? (
          <Loading
            className="my-24 flex flex-col items-center justify-center gap-3 text-openbook-600"
            spinnerClassName="h-8 w-8 text-openbook-600"
            message="Loading purchase history…"
          />
        ) : error ? (
          <div className="my-20 mx-auto max-w-md rounded-2xl border border-red-200 bg-red-50 p-6 text-center">
            <p className="text-sm font-semibold text-openbook-badge">{error}</p>
          </div>
        ) : orders.length === 0 ? (
          <section className="mx-auto flex max-w-xl flex-col items-center py-24 text-center">
            <History className="h-16 w-16 text-openbook-500" />
            <h2 className="mt-5 font-serif text-3xl font-bold text-openbook-900">
              No purchase history
            </h2>
            <p className="mt-3 text-openbook-500">
              Your purchased books will appear here.
            </p>
          </section>
        ) : (
          <>
            <section className="space-y-5 py-10">
              {visibleOrders.map((order) => (
                <OrderCard
                  key={order.orderId}
                  order={order}
                  returnStatusDisplay="badge"
                  headerAction={
                    order.stripeCheckout && (
                      <Link
                        to={`/checkout/return?order_id=${order.orderId}`}
                        className="mt-4 inline-block font-semibold text-openbook-600 underline"
                      >
                        View payment details
                      </Link>
                    )
                  }
                />
              ))}
            </section>

            {totalPages > 1 && (
              <div className="flex items-center justify-center gap-5 pb-10">
                <button
                  type="button"
                  disabled={page === 1}
                  onClick={() => setPage((current) => current - 1)}
                  className="rounded-lg border border-openbook-line px-4 py-2 text-sm font-medium text-openbook-900 disabled:cursor-not-allowed disabled:opacity-40"
                >
                  Previous
                </button>

                <span className="text-sm text-openbook-600">
                  Page {page} of {totalPages}
                </span>

                <button
                  type="button"
                  disabled={page === totalPages}
                  onClick={() => setPage((current) => current + 1)}
                  className="rounded-lg border border-openbook-line px-4 py-2 text-sm font-medium text-openbook-900 disabled:cursor-not-allowed disabled:opacity-40"
                >
                  Next
                </button>
              </div>
            )}
          </>
        )}
      </main>
    </div>
  );
}
