import { useMemo, useState } from "react";
import { Link } from "react-router-dom";
import type { AdminCopyResponse } from "../../api/admin";
import { ConfirmModal } from "../../components/ConfirmModal";

type GroupedCopy = AdminCopyResponse & {
  amount: number;
  copyIds: number[];
};

export function CopiesPanel({
  copies,
  onRemove,
}: {
  copies: AdminCopyResponse[];
  onRemove: (id: number) => Promise<void>;
}) {
  const [copyToDelete, setCopyToDelete] = useState<GroupedCopy | null>(null);
  const [deleting, setDeleting] = useState(false);

  const groupedCopies: GroupedCopy[] = useMemo(() => {
    const groups: Record<string, AdminCopyResponse[]> = {};
    for (const copy of copies) {
      const key = `${copy.uploadedByEmail}|${copy.title}|${copy.isbn13}|${copy.isNew}|${copy.buyPrice}|${copy.rentPrice}|${copy.available}`;
      if (!groups[key]) groups[key] = [];
      groups[key].push(copy);
    }
    return Object.values(groups).map((group) => ({
      ...group[0],
      amount: group.length,
      copyIds: group.map((c) => c.id),
    }));
  }, [copies]);

  const handleConfirmDelete = async () => {
    if (!copyToDelete || copyToDelete.copyIds.length === 0) return;
    setDeleting(true);
    try {
      await onRemove(copyToDelete.copyIds[0]);
      setCopyToDelete(null);
    } finally {
      setDeleting(false);
    }
  };

  return (
    <section className="mt-6">
      <div className="flex flex-wrap items-center justify-between gap-4 pb-2">
        <div>
          <h2 className="font-serif text-2xl font-bold text-openbook-900">Current Books in Stock</h2>
          <p className="mt-1 text-sm text-openbook-600">
            Physical book copies currently available or listed in the bookstore.
          </p>
        </div>
        <div className="flex items-center gap-3">
          <Link
            to="/admin/books/add"
            className="inline-flex cursor-pointer items-center gap-2 rounded-xl bg-openbook-600 px-4 py-2.5 text-sm font-semibold text-white shadow-xs transition hover:bg-openbook-700"
          >
            <svg className="h-4 w-4" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M12 4v16m8-8H4" />
            </svg>
            <span>Add Book Copy</span>
          </Link>
        </div>
      </div>

      {groupedCopies.length === 0 ? (
        <div className="mt-6 rounded-2xl border border-dashed border-openbook-line bg-white/70 p-12 text-center">
          <svg
            className="mx-auto h-12 w-12 text-openbook-300"
            fill="none"
            viewBox="0 0 24 24"
            stroke="currentColor"
          >
            <path
              strokeLinecap="round"
              strokeLinejoin="round"
              strokeWidth={1.5}
              d="M12 6.253v13m0-13C10.832 5.477 9.246 5 7.5 5S4.168 5.477 3 6.253v13C4.168 18.477 5.754 18 7.5 18s3.332.477 4.5 1.253m0-13C13.168 5.477 14.754 5 16.5 5c1.747 0 3.332.477 4.5 1.253v13C19.832 18.477 18.247 18 16.5 18c-1.746 0-3.332.477-4.5 1.253"
            />
          </svg>
          <p className="mt-3 text-base font-semibold text-openbook-800">No book copies in stock</p>
          <p className="mt-1 text-sm text-openbook-500">
            Use the "Add Book Copy" button above to add new inventory into the store.
          </p>
        </div>
      ) : (
        <div className="mt-6 overflow-hidden rounded-2xl border border-openbook-line bg-white shadow-xs">
          <div className="overflow-x-auto">
            <table className="w-full text-left border-collapse text-[14px]">
              <thead className="border-b border-openbook-line bg-openbook-50/60 text-[11px] font-bold uppercase tracking-wider text-openbook-600">
                <tr>
                  <th className="px-4 py-3.5 text-left font-semibold">Uploader</th>
                  <th className="px-4 py-3.5 text-left font-semibold">Title</th>
                  <th className="w-[140px] px-3 py-3.5 text-center font-semibold whitespace-nowrap">ISBN-13</th>
                  <th className="w-[96px] px-2.5 py-3.5 text-center font-semibold whitespace-nowrap">Condition</th>
                  <th className="w-[105px] px-3 py-3.5 text-center font-semibold whitespace-nowrap">Buy Price</th>
                  <th className="w-[105px] px-3 py-3.5 text-center font-semibold whitespace-nowrap">Rent Price</th>
                  <th className="w-[125px] px-2.5 py-3.5 text-center font-semibold whitespace-nowrap">Status</th>
                  <th className="w-[85px] px-2.5 py-3.5 text-center font-semibold whitespace-nowrap">In Stock</th>
                  <th className="w-[60px] px-2 py-3.5" />
                </tr>
              </thead>
              <tbody className="divide-y divide-openbook-line/50">
                {groupedCopies.map((group) => (
                  <tr
                    key={group.copyIds[0]}
                    className="transition-colors hover:bg-openbook-50/40"
                  >
                    {/* Uploader */}
                    <td className="px-4 py-3.5 text-left text-xs font-mono text-openbook-600">
                      <span className="inline-block max-w-[180px] truncate align-middle" title={group.uploadedByEmail}>
                        {group.uploadedByEmail}
                      </span>
                    </td>

                    {/* Title */}
                    <td className="px-4 py-3.5 text-left font-semibold text-openbook-900 leading-snug">
                      {group.title}
                    </td>

                    {/* ISBN-13 */}
                    <td className="px-3 py-3.5 text-center font-mono text-xs text-openbook-700 whitespace-nowrap">
                      {group.isbn13 ?? "—"}
                    </td>

                    {/* Condition */}
                    <td className="px-2.5 py-3.5 text-center whitespace-nowrap">
                      <span
                        className={`inline-flex items-center justify-center rounded-full px-2.5 py-0.5 text-xs font-bold ${
                          group.isNew
                            ? "bg-green-100 text-green-800"
                            : "bg-amber-100 text-amber-800"
                        }`}
                      >
                        {group.isNew ? "New" : "Used"}
                      </span>
                    </td>

                    {/* Buy Price */}
                    <td className="px-3 py-3.5 text-center font-medium text-openbook-800 whitespace-nowrap">
                      {group.buyPrice == null ? "—" : `$${Number(group.buyPrice).toFixed(2)}`}
                    </td>

                    {/* Rent Price */}
                    <td className="px-3 py-3.5 text-center font-medium text-openbook-800 whitespace-nowrap">
                      {group.rentPrice == null ? "—" : `$${Number(group.rentPrice).toFixed(2)}`}
                    </td>

                    {/* Status */}
                    <td className="px-2.5 py-3.5 text-center whitespace-nowrap">
                      {group.available ? (
                        <span className="inline-flex items-center justify-center gap-1.5 rounded-full bg-openbook-100/70 px-2.5 py-0.5 text-xs font-semibold text-openbook-700">
                          <span className="h-1.5 w-1.5 rounded-full bg-openbook-500" />
                          Available
                        </span>
                      ) : (
                        <span className="inline-flex items-center justify-center gap-1.5 rounded-full bg-gray-100 px-2.5 py-0.5 text-xs font-semibold text-gray-500">
                          <span className="h-1.5 w-1.5 rounded-full bg-gray-400" />
                          Sold / Rented
                        </span>
                      )}
                    </td>

                    {/* Amount / In Stock */}
                    <td className="px-2.5 py-3.5 text-center whitespace-nowrap">
                      <span className="inline-flex items-center justify-center min-w-[28px] rounded-lg bg-openbook-100 px-2 py-0.5 font-mono text-xs font-bold text-openbook-800">
                        {group.amount}
                      </span>
                    </td>

                    {/* Action */}
                    <td className="px-2 py-3.5 text-center whitespace-nowrap">
                      <button
                        type="button"
                        onClick={() => setCopyToDelete(group)}
                        title="Delete copy"
                        aria-label="Delete copy"
                        className="inline-flex h-8 w-8 items-center justify-center rounded-lg text-red-600 transition-colors hover:bg-red-50 hover:text-red-700 focus:outline-none focus:ring-2 focus:ring-red-400 cursor-pointer"
                      >
                        <svg
                          className="h-4 w-4"
                          fill="none"
                          viewBox="0 0 24 24"
                          stroke="currentColor"
                          strokeWidth={2.5}
                        >
                          <path strokeLinecap="round" strokeLinejoin="round" d="M6 18L18 6M6 6l12 12" />
                        </svg>
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* Confirmation Pop-up Modal */}
      <ConfirmModal
        isOpen={copyToDelete !== null}
        title="Confirm Deletion"
        isLoading={deleting}
        confirmText="Delete Copy"
        cancelText="Cancel"
        onConfirm={handleConfirmDelete}
        onClose={() => {
          if (!deleting) setCopyToDelete(null);
        }}
        message={
          copyToDelete && (
            <div className="space-y-3">
              <p>
                Are you sure you want to delete a copy of{" "}
                <span className="font-semibold text-openbook-900">{copyToDelete.title}</span>?
              </p>
              <div className="rounded-xl bg-openbook-50/70 p-3.5 text-xs text-openbook-700 border border-openbook-line space-y-1.5">
                <div className="flex justify-between">
                  <span className="text-openbook-500">Uploader:</span>
                  <span className="font-mono font-medium text-openbook-900 truncate max-w-[220px]">
                    {copyToDelete.uploadedByEmail}
                  </span>
                </div>
                <div className="flex justify-between">
                  <span className="text-openbook-500">ISBN-13:</span>
                  <span className="font-mono text-openbook-900">{copyToDelete.isbn13 ?? "—"}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-openbook-500">Condition:</span>
                  <span className="font-medium text-openbook-900">{copyToDelete.isNew ? "New" : "Used"}</span>
                </div>
                <div className="flex justify-between">
                  <span className="text-openbook-500">Stock effect:</span>
                  <span className="font-semibold text-openbook-900">
                    {copyToDelete.amount > 1
                      ? `${copyToDelete.amount} → ${copyToDelete.amount - 1} remaining`
                      : "Removes final copy from stock"}
                  </span>
                </div>
              </div>
              <p className="text-xs text-openbook-500">
                This action cannot be undone.
              </p>
            </div>
          )
        }
      />
    </section>
  );
}
