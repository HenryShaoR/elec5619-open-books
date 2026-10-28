import { useEffect, useState } from "react";
import { Navigate, useParams } from "react-router-dom";
import { ArrowDown, ArrowUp, ArrowUpDown, BookOpen } from "lucide-react";
import { fetchBookById, type BookResponse } from "../api/books";
import { Loading } from "../components/Loading";
import { AdminTableShell } from "../components/admin/AdminTableShell";
import { useAuth } from "../hooks/useAuth";
import { useCart } from "../hooks/useCart";
import { matchesSelection, remainingStock } from "../utils/cart";
import { groupAvailableCopies } from "../utils/copies";
import { QuantitySelector } from "../components/QuantitySelector";
import { BackButton } from "../components/BackButton";
import DropDownList from "../components/DropDownList.tsx";

type PriceSort = {
  column: "buyPrice" | "rentPrice";
  direction: "asc" | "desc";
};

export default function PriceViewPage() {
  const { user } = useAuth();
  const { id } = useParams<{ id: string }>();
  if (user?.role === "ADMIN") {
    return <Navigate to="/admin" replace />;
  }
  return (
    <main className="mx-auto max-w-6xl px-6 py-10 sm:px-10 lg:px-16">
      <BackButton />
      <EditionPrices key={id} id={id} />
    </main>
  );
}

function EditionPrices({ id }: { id: string | undefined }) {
  const [book, setBook] = useState<BookResponse | null>(null);
  const [loading, setLoading] = useState(Boolean(id));
  const [condition, setCondition] = useState("all");
  const [borrowing, setBorrowing] = useState("all");
  const [sort, setSort] = useState<PriceSort | null>(null);
  const { add, items, updateQuantity, remove } = useCart();
  const hasBorrowedBook = items.some(
    (item) => item.selection?.mode === "borrow",
  );

  useEffect(() => {
    if (!id) return;
    let active = true;
    fetchBookById(id)
      .then((data) => {
        if (active) setBook(data);
      })
      .catch(() => {
        if (active) setBook(null);
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [id]);

  if (loading) {
    return (
      <main className="mx-auto max-w-7xl px-6 py-10 sm:px-10 lg:px-16 min-h-[70vh] flex items-center justify-center">
        <Loading fullPage message="Loading book prices…" />
      </main>
    );
  }
  if (!book) {
    return (
      <section className="surface-card my-16 p-12 text-center">
        <h1 className="font-serif text-3xl font-bold text-openbook-900">
          Unable to load book prices
        </h1>
        <p className="mt-3 text-sm text-openbook-600">
          This book could not be loaded. Please try again later.
        </p>
      </section>
    );
  }

  const groups = groupAvailableCopies(book.availableCopies);
  const visibleGroups = groups.filter(
    (group) =>
      (condition === "all" || group.isNew === (condition === "new")) &&
      (borrowing === "all" ||
        (group.rentPrice != null) === (borrowing === "allowed")),
  );
  if (sort) {
    visibleGroups.sort((a, b) => {
      const left = a[sort.column];
      const right = b[sort.column];
      // Unavailable prices stay last in either direction.
      if (left == null) return right == null ? 0 : 1;
      if (right == null) return -1;
      return (left - right) * (sort.direction === "asc" ? 1 : -1);
    });
  }
  const toggleSort = (column: PriceSort["column"]) => {
    setSort((current) => ({
      column,
      direction:
        current?.column === column && current.direction === "asc"
          ? "desc"
          : "asc",
    }));
  };
  return (
    <div className="mt-6">
      <p className="eyebrow">Book Pricing</p>
      <h1 className="mt-1 font-serif text-3xl sm:text-4xl font-bold text-openbook-900">
        {book.title}
      </h1>
      <p className="mt-2 text-sm text-openbook-600">
        by {book.authors.join(", ") || "Unknown Author"}
      </p>
      {book.isbn13 && (
        <p className="mt-1.5 font-mono text-xs text-openbook-500">
          ISBN-13: {book.isbn13}
        </p>
      )}
      <AdminTableShell
        title="Available copies"
        subtitle="Compare purchase and borrowing prices for available copies of this book."
        isEmpty={groups.length === 0}
        emptyState={
          <div className="mt-6 rounded-2xl border border-dashed border-openbook-line bg-paper-100/60 p-12 text-center">
            <BookOpen className="mx-auto h-12 w-12 text-paper-300" />
            <p className="mt-3 font-semibold text-openbook-800">
              No copies currently available
            </p>
          </div>
        }
      >
        <div className="grid grid-cols-1 items-end gap-4 border-b border-openbook-line bg-paper-50 p-4 sm:grid-cols-2">
          <label className="flex min-w-0 flex-col gap-1.5">
            <span className="field-label text-xs">Condition</span>
            <DropDownList
              className="w-full rounded-lg"
              options={[
                { label: "All conditions", value: "all" },
                { label: "Brand New", value: "new" },
                { label: "Pre-Owned", value: "used" },
              ]}
              value={condition}
              setValue={setCondition}
            />
          </label>
          <label className="flex min-w-0 flex-col gap-1.5">
            <span className="field-label text-xs">Borrowing</span>
            <DropDownList
              className="w-full rounded-lg"
              options={[
                { label: "All copies", value: "all" },
                { label: "Can be borrowed", value: "allowed" },
                { label: "Purchase only", value: "unavailable" },
              ]}
              value={borrowing}
              setValue={setBorrowing}
            />
          </label>
        </div>
        <table className="w-full border-collapse text-left text-[14px]">
          <thead className="border-b border-openbook-line bg-paper-100/80 text-[11px] font-bold uppercase tracking-wider text-openbook-600">
            <tr>
              <th
                scope="col"
                className="whitespace-nowrap px-4 py-3.5 text-center font-semibold"
              >
                Condition
              </th>
              {(["buyPrice", "rentPrice"] as const).map((column) => {
                const active = sort?.column === column;
                const Icon = active
                  ? sort.direction === "asc"
                    ? ArrowUp
                    : ArrowDown
                  : ArrowUpDown;
                const label = column === "buyPrice" ? "Price" : "Borrow price";
                return (
                  <th
                    key={column}
                    scope="col"
                    aria-sort={
                      active
                        ? sort.direction === "asc"
                          ? "ascending"
                          : "descending"
                        : "none"
                    }
                    className="whitespace-nowrap px-4 py-3.5 text-center font-semibold"
                  >
                    <button
                      type="button"
                      onClick={() => toggleSort(column)}
                      aria-label={`Sort by ${label.toLowerCase()}, ${active && sort.direction === "asc" ? "highest first" : "lowest first"}`}
                      className="inline-flex cursor-pointer items-center gap-1.5 rounded uppercase tracking-wider hover:text-openbook-900 focus-visible:outline-2 focus-visible:outline-offset-4 focus-visible:outline-openbook-600"
                    >
                      {label}
                      <Icon aria-hidden="true" className="h-3.5 w-3.5" />
                    </button>
                  </th>
                );
              })}
              <th
                scope="col"
                className="whitespace-nowrap px-4 py-3.5 text-center font-semibold"
              >
                Stock
              </th>
              <th
                scope="col"
                className="whitespace-nowrap px-4 py-3.5 text-center font-semibold"
              >
                Add to cart
              </th>
            </tr>
          </thead>
          <tbody className="divide-y divide-openbook-line/60">
            {visibleGroups.length === 0 && (
              <tr>
                <td
                  colSpan={5}
                  className="px-4 py-10 text-center text-openbook-600 text-sm"
                >
                  No copies match these filters. Try changing your selections.
                </td>
              </tr>
            )}
            {visibleGroups.map((group) => {
              const selection = {
                ...group,
                stock: group.amount,
                mode: "buy" as const,
              };
              const buyItem = items.find(
                (item) =>
                  matchesSelection(item, String(book.id), selection) &&
                  item.selection?.mode === "buy",
              );
              const borrowItem = items.find(
                (item) =>
                  matchesSelection(item, String(book.id), selection) &&
                  item.selection?.mode === "borrow",
              );
              const stock = remainingStock(items, String(book.id), selection);
              const outOfStock = stock === 0;
              return (
                <tr
                  key={`${group.isNew}|${group.buyPrice}|${group.rentPrice}`}
                  className="transition-colors hover:bg-paper-50"
                >
                  <td className="px-4 py-3.5 text-center">
                    <span
                      className={`chip ${group.isNew ? "bg-emerald-50 text-emerald-800 border border-emerald-200" : "bg-gold-100 text-gold-600"}`}
                    >
                      {group.isNew ? "Brand New" : "Pre-Owned"}
                    </span>
                  </td>
                  <td className="px-4 py-3.5 text-center font-semibold tabular-nums text-openbook-900">
                    {group.buyPrice == null
                      ? "—"
                      : `$${group.buyPrice.toFixed(2)}`}
                  </td>
                  <td className="px-4 py-3.5 text-center font-medium tabular-nums text-openbook-800">
                    {group.rentPrice == null
                      ? "NA"
                      : `$${group.rentPrice.toFixed(2)}`}
                  </td>
                  <td className="px-4 py-3.5 text-center">
                    <span className="inline-flex min-w-7 justify-center rounded-lg bg-paper-100 px-2 py-0.5 font-mono text-xs font-semibold tabular-nums text-openbook-800 border border-openbook-line">
                      {selection.amount}
                    </span>
                  </td>
                  <td className="px-4 py-3.5 text-center">
                    <div className="mx-auto grid w-max grid-cols-[7rem_7rem_5rem] items-center gap-3">
                      <div>
                        {group.rentPrice != null && group.buyPrice != null && (
                          <button
                            type="button"
                            disabled={
                              !borrowItem && (outOfStock || hasBorrowedBook)
                            }
                            aria-pressed={Boolean(borrowItem)}
                            onClick={() => {
                              if (borrowItem) {
                                remove(borrowItem.id);
                              } else {
                                add(String(book.id), {
                                  ...selection,
                                  mode: "borrow",
                                });
                              }
                            }}
                            title={
                              borrowItem
                                ? "Click again to cancel borrowing this copy"
                                : hasBorrowedBook
                                  ? "Only one book can be borrowed at a time"
                                  : "Borrow this copy"
                            }
                            className={`cursor-pointer whitespace-nowrap text-xs font-semibold underline underline-offset-4 disabled:cursor-not-allowed disabled:text-paper-300 ${hasBorrowedBook ? "text-paper-300 hover:text-openbook-500" : "text-openbook-600 hover:text-openbook-800"}`}
                          >
                            {borrowItem ? "Cancel Borrow" : "Borrow"}
                          </button>
                        )}
                      </div>

                      <QuantitySelector
                        quantity={buyItem?.quantity || 0}
                        setQuantity={(newQuant) => {
                          if (!buyItem) {
                            for (let i = 0; i < newQuant; i++) {
                              add(String(book.id), {
                                ...selection,
                                mode: "buy",
                              });
                            }
                            return;
                          }
                          updateQuantity(buyItem.id, newQuant);
                        }}
                        maxQuantity={
                          selection.stock - (borrowItem?.quantity || 0)
                        }
                        addText="Buy"
                      />
                    </div>
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </AdminTableShell>
    </div>
  );
}
