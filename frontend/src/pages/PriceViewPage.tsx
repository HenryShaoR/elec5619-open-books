import { useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import { ArrowDown, ArrowUp, ArrowUpDown, BookOpen } from "lucide-react";
import { fetchBookById, type BookResponse } from "../api/books";
import { Loading } from "../components/Loading";
import { AdminTableShell } from "../components/admin/AdminTableShell";
import { useCart } from "../hooks/useCart";
import { matchesSelection, remainingStock } from "../utils/cart";
import { groupAvailableCopies } from "../utils/copies";

type PriceSort = {
  column: "buyPrice" | "rentPrice";
  direction: "asc" | "desc";
};

export default function PriceViewPage() {
  const { id } = useParams<{ id: string }>();
  return (
    <div className="min-h-screen bg-white">
      <main className="mx-auto max-w-[1200px] px-6 py-10 sm:px-10 lg:px-16">
        <Link
          to={`/gallery/view/${id}`}
          className="text-sm font-semibold text-openbook-600 underline underline-offset-4"
        >
          &larr; Back to book
        </Link>
        <EditionPrices key={id} id={id} />
      </main>
    </div>
  );
}

function EditionPrices({ id }: { id: string | undefined }) {
  const [book, setBook] = useState<BookResponse | null>(null);
  const [loading, setLoading] = useState(Boolean(id));
  const [message, setMessage] = useState("");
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
      <Loading
        className="my-24 flex flex-col items-center justify-center gap-3 text-openbook-600"
        spinnerClassName="h-8 w-8 text-openbook-600"
        message="Loading bookstore catalogue…"
      />
    );
  }
  if (!book) {
    return (
      <section className="py-20 text-center">
        <h1 className="text-3xl font-bold text-openbook-900">
          Unable to load book prices
        </h1>
        <p className="mt-4 text-openbook-600">
          This edition could not be loaded. Please try again later.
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
    <>
      <h1 className="mt-8 text-3xl font-bold text-openbook-900">
        {book.title}
      </h1>
      <p className="mt-3 text-openbook-600">
        {book.authors.join(", ") || "Unknown Author"}
      </p>
      {book.isbn13 && (
        <p className="mt-2 font-mono text-xs text-openbook-500">
          ISBN-13: {book.isbn13}
        </p>
      )}
      <AdminTableShell
        title="Available copies"
        subtitle="Compare purchase and borrowing prices for available copies of this edition."
        action={
          <Link
            to="/shopping-cart"
            className="text-sm font-semibold text-openbook-600 underline underline-offset-4"
          >
            View cart
          </Link>
        }
        isEmpty={groups.length === 0}
        emptyState={
          <div className="mt-6 rounded-2xl border border-dashed border-openbook-line bg-white/70 p-12 text-center">
            <BookOpen className="mx-auto h-12 w-12 text-openbook-300" />
            <p className="mt-3 font-semibold text-openbook-800">
              No copies currently available
            </p>
          </div>
        }
      >
        <div className="grid grid-cols-1 items-end gap-4 border-b border-openbook-line bg-openbook-50/40 p-4 sm:grid-cols-2">
          <label className="flex min-w-0 flex-col gap-1.5 text-xs font-semibold text-openbook-600">
            Condition
            <select
              value={condition}
              onChange={(event) => setCondition(event.target.value)}
              className="rounded-lg border border-openbook-line bg-white px-3 py-2 text-sm text-openbook-800 focus-visible:outline-2 focus-visible:outline-openbook-600"
            >
              <option value="all">All conditions</option>
              <option value="new">New</option>
              <option value="used">Used</option>
            </select>
          </label>
          <label className="flex min-w-0 flex-col gap-1.5 text-xs font-semibold text-openbook-600">
            Borrowing
            <select
              value={borrowing}
              onChange={(event) => setBorrowing(event.target.value)}
              className="rounded-lg border border-openbook-line bg-white px-3 py-2 text-sm text-openbook-800 focus-visible:outline-2 focus-visible:outline-openbook-600"
            >
              <option value="all">All copies</option>
              <option value="allowed">Can be borrowed</option>
              <option value="unavailable">Cannot be borrowed</option>
            </select>
          </label>
        </div>
        <table className="w-full border-collapse text-left text-[14px]">
          <thead className="border-b border-openbook-line bg-openbook-50/60 text-[11px] font-bold uppercase tracking-wider text-openbook-600">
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
          <tbody className="divide-y divide-openbook-line/50">
            {visibleGroups.length === 0 && (
              <tr>
                <td
                  colSpan={5}
                  className="px-4 py-10 text-center text-openbook-600"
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
              const addCopy = (mode: "buy" | "borrow") => {
                add(String(book.id), { ...selection, mode });
                setMessage(
                  `${group.isNew ? "New" : "Used"} copy added to cart to ${mode}.`,
                );
              };
              return (
                <tr
                  key={`${group.isNew}|${group.buyPrice}|${group.rentPrice}`}
                  className="transition-colors hover:bg-openbook-50/40"
                >
                  <td className="px-4 py-3.5 text-center">
                    <span
                      className={`inline-flex rounded-full px-2.5 py-0.5 text-xs font-bold ${group.isNew ? "bg-green-100 text-green-800" : "bg-amber-100 text-amber-800"}`}
                    >
                      {group.isNew ? "New" : "Used"}
                    </span>
                  </td>
                  <td className="px-4 py-3.5 text-center font-medium text-openbook-800">
                    {group.buyPrice == null
                      ? "—"
                      : `$${group.buyPrice.toFixed(2)}`}
                  </td>
                  <td className="px-4 py-3.5 text-center font-medium text-openbook-800">
                    {group.rentPrice == null
                      ? "NA"
                      : `$${group.rentPrice.toFixed(2)}`}
                  </td>
                  <td className="px-4 py-3.5 text-center">
                    <span className="inline-flex min-w-7 justify-center rounded-lg bg-openbook-100 px-2 py-0.5 font-mono text-xs font-bold text-openbook-800">
                      {stock}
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
                                setMessage(
                                  "Borrow cancelled. Copy removed from your cart.",
                                );
                              } else {
                                addCopy("borrow");
                              }
                            }}
                            title={
                              borrowItem
                                ? "Click again to cancel borrowing this copy"
                                : hasBorrowedBook
                                  ? "Only one book can be borrowed at a time"
                                  : "Borrow this copy"
                            }
                            className={`cursor-pointer whitespace-nowrap text-sm font-semibold underline underline-offset-4 disabled:cursor-not-allowed disabled:text-gray-400 ${hasBorrowedBook ? "text-gray-400 hover:text-gray-600" : "text-openbook-600 hover:text-openbook-800"}`}
                          >
                            {borrowItem ? "Cancel Borrow" : "Borrow"}
                          </button>
                        )}
                      </div>
                      {buyItem ? (
                        <div
                          role="group"
                          aria-label="Purchase quantity"
                          className="grid grid-cols-3 overflow-hidden rounded-lg border border-openbook-line"
                        >
                          <button
                            type="button"
                            aria-label="Decrease purchase quantity"
                            onClick={() => {
                              updateQuantity(buyItem.id, buyItem.quantity - 1);
                              setMessage(
                                "One purchase copy removed from your cart.",
                              );
                            }}
                            className="h-9 cursor-pointer text-lg text-openbook-600 hover:bg-openbook-100"
                          >
                            −
                          </button>
                          <span
                            aria-live="polite"
                            className="flex items-center justify-center border-x border-openbook-line text-sm font-semibold text-openbook-900"
                          >
                            {buyItem.quantity}
                          </span>
                          <button
                            type="button"
                            aria-label="Increase purchase quantity"
                            disabled={outOfStock}
                            onClick={() => addCopy("buy")}
                            className="h-9 cursor-pointer text-lg text-openbook-600 hover:bg-openbook-100 disabled:cursor-not-allowed disabled:bg-gray-100 disabled:text-gray-400"
                          >
                            +
                          </button>
                        </div>
                      ) : (
                        <button
                          type="button"
                          disabled={outOfStock || group.buyPrice == null}
                          onClick={() => addCopy("buy")}
                          className="h-9 cursor-pointer rounded-lg bg-openbook-600 px-4 text-sm font-semibold text-white hover:bg-openbook-700 disabled:cursor-not-allowed disabled:bg-gray-200 disabled:text-gray-500"
                        >
                          Buy
                        </button>
                      )}
                    </div>
                    {outOfStock && (
                      <p className="mt-2 text-xs text-openbook-500">
                        All stock in your cart
                      </p>
                    )}
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </AdminTableShell>
      <p role="status" className="mt-4 min-h-6 text-sm text-openbook-600">
        {message}
      </p>
    </>
  );
}
