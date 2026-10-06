import { useEffect, useState } from "react";
import { History } from "lucide-react";
import { Loading } from "../components/Loading";
import {
  getPurchaseHistory,
  type PurchaseHistory,
} from "../api/purchaseHistory";

const currency = new Intl.NumberFormat("en-US", {
  style: "currency",
  currency: "USD",
});

export default function PurchaseHistoryPage() {
  const [history, setHistory] = useState<PurchaseHistory[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    getPurchaseHistory()
      .then(setHistory)
      .catch(() => setError("Failed to load purchase history"))
      .finally(() => setLoading(false));
  }, []);

  return (
    <div className="min-h-screen bg-white">
      <main className="mx-auto max-w-[1400px] px-6 py-10 sm:px-10 lg:px-16">
        <div className="border-b border-openbook-line pb-8">
          <p className="text-sm font-semibold tracking-[0.18em] text-openbook-500 uppercase">
            Purchase History
          </p>
          <h1 className="mt-2 font-serif text-4xl font-bold text-openbook-900">
            Your purchases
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
        ) : history.length === 0 ? (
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
          <section className="space-y-5 py-10">
            {history.map((purchase, index) => (
              <article
                key={index}
                className="rounded-lg border border-openbook-line bg-openbook-50 p-6"
              >
                <h2 className="font-serif text-2xl font-bold text-openbook-900">
                  {purchase.bookTitle}
                </h2>

                <div className="mt-4 space-y-2 text-sm text-openbook-600">
                  <p>ISBN-10: {purchase.isbn10}</p>
                  <p>ISBN-13: {purchase.isbn13}</p>
                  <p>
                    Purchase Date:{" "}
                    {new Date(purchase.purchaseDate).toLocaleDateString()}
                  </p>
                  <p>
                    Payment Amount:{" "}
                    {currency.format(purchase.paymentAmount)}
                  </p>
                  <p>Order Status: {purchase.orderStatus}</p>
                </div>
              </article>
            ))}
          </section>
        )}
      </main>
    </div>
  );
}