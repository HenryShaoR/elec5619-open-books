import type { EbookResponse } from "../api/ebooks";

const money = new Intl.NumberFormat("en-AU", { style: "currency", currency: "AUD" });

export interface EbookChoice {
  editionId: number;
  mode: "buy" | "borrow";
  price: number;
}

/** Module-owned price UI. The purchase module supplies the checkout callback. */
export function EbookOfferPicker({
  ebook,
  onChoose,
}: {
  ebook: EbookResponse;
  onChoose: (choice: EbookChoice) => void;
}) {
  return (
    <section className="mt-6 overflow-hidden rounded-2xl border border-openbook-line bg-white shadow-xs">
      <div className="border-b border-openbook-line px-5 py-4">
        <h2 className="font-serif text-2xl font-bold text-openbook-900">
          eBook options
        </h2>
        <p className="mt-1 text-sm text-openbook-600">
          Buy or borrow this digital edition.
        </p>
      </div>
      <div className="overflow-x-auto">
        <table className="w-full border-collapse text-sm">
          <thead className="bg-openbook-50/60 text-xs font-bold uppercase tracking-wider text-openbook-600">
            <tr>
              <th className="px-4 py-3.5">Buy price</th>
              <th className="px-4 py-3.5">Borrow price</th>
              <th className="px-4 py-3.5">Actions</th>
            </tr>
          </thead>
          <tbody>
            <tr>
              <td className="px-4 py-3.5 text-center">
                {ebook.buyPrice == null
                  ? "—"
                  : money.format(ebook.buyPrice)}
              </td>
              <td className="px-4 py-3.5 text-center">
                {ebook.rentPrice == null
                  ? "NA"
                  : money.format(ebook.rentPrice)}
              </td>
              <td className="px-4 py-3.5 text-center">
                <div className="flex justify-center gap-4">
                  {ebook.rentPrice != null && (
                    <button
                      type="button"
                      onClick={() =>
                        onChoose({
                          editionId: ebook.id,
                          mode: "borrow",
                          price: ebook.rentPrice!,
                        })
                      }
                      className="font-semibold text-openbook-600 underline underline-offset-4"
                    >
                      Borrow
                    </button>
                  )}
                  {ebook.buyPrice != null && (
                    <button
                      type="button"
                      onClick={() =>
                        onChoose({
                          editionId: ebook.id,
                          mode: "buy",
                          price: ebook.buyPrice!,
                        })
                      }
                      className="rounded-lg bg-openbook-600 px-4 py-2 font-semibold text-white"
                    >
                      Buy
                    </button>
                  )}
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
    </section>
  );
}
