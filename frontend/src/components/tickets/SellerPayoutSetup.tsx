import { useEffect, useState } from "react";
import {
  getSellerPayoutAccount,
  startSellerOnboarding,
  type SellerPayoutAccount,
} from "../../api/sell";

export function SellerPayoutSetup({ accountId }: { accountId: number }) {
  const [status, setStatus] = useState<SellerPayoutAccount | null>(null);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const [revision, setRevision] = useState(0);
  useEffect(() => {
    let active = true;
    getSellerPayoutAccount()
      .then((result) => {
        if (active) {
          setStatus(result);
          setError("");
        }
      })
      .catch((failure: unknown) => {
        if (active)
          setError(
            failure instanceof Error
              ? failure.message
              : "Could not check payout setup.",
          );
      });
    return () => {
      active = false;
    };
  }, [accountId, revision]);

  async function setup() {
    setBusy(true);
    setError("");
    try {
      const link = await startSellerOnboarding();
      // The backend generates the Stripe-hosted URL; never accept a client-supplied destination.
      const url = new URL(link.url);
      if (url.protocol !== "https:" || url.hostname !== "connect.stripe.com")
        throw new Error("Invalid Stripe onboarding link.");
      window.location.assign(link.url);
    } catch (failure) {
      setError(
        failure instanceof Error
          ? failure.message
          : "Could not start Stripe setup.",
      );
      setBusy(false);
    }
  }
  return (
    <section
      className="surface-card mt-6 p-5 sm:p-6"
      aria-labelledby="seller-payout-heading"
    >
      <div className="flex flex-wrap items-start justify-between gap-4">
        <div className="max-w-2xl">
          <p className="eyebrow">Seller payouts · test mode</p>
          <h2
            id="seller-payout-heading"
            className="mt-1 font-serif text-xl font-bold text-openbook-900"
          >
            {status?.ready
              ? "Your payout account is ready"
              : "Set up your personal payout account"}
          </h2>
          <p className="mt-2 text-sm text-openbook-600">
            When the bookstore approves your request, it buys your copy for the
            amount you requested and immediately starts a test Stripe transfer.
            Bank payout timing is separate.
          </p>
          <p className="mt-2 text-sm text-openbook-600">
            Setup is for an individual seller using a personal account.
          </p>
          {status && !status.enabled && (
            <p className="mt-2 text-sm text-amber-800">
              Stripe Connect requires a configured test account. Ask the admin
              to enable Connect in Stripe.
            </p>
          )}
          {status?.ready && (
            <p
              role="status"
              className="mt-2 text-sm font-semibold text-emerald-700"
            >
              Ready to receive test transfers.
            </p>
          )}
        </div>
        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={() => setRevision((value) => value + 1)}
            disabled={busy}
            className="btn btn-secondary text-xs"
          >
            Refresh status
          </button>
          {!status?.ready && (
            <button
              type="button"
              disabled={busy || !status?.enabled}
              onClick={() => void setup()}
              className="btn btn-primary text-xs"
            >
              {busy
                ? "Opening Stripe…"
                : status?.connected
                  ? "Continue Stripe setup"
                  : "Set up Stripe payouts"}
            </button>
          )}
        </div>
      </div>
      {error && (
        <p
          role="alert"
          className="mt-3 rounded-lg bg-red-50 p-3 text-sm text-red-700"
        >
          {error}
        </p>
      )}
    </section>
  );
}
