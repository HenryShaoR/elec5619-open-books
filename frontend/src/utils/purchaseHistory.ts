import type { PurchaseHistory } from "../api/purchaseHistory";

interface PurchaseHistoryGroup extends PurchaseHistory {
  key: string;
  quantity: number;
}

/** Group copies within one order by ISBN-13, per-copy price, and purchase method. */
export function groupPurchasedBooks(
  books: PurchaseHistory[],
): PurchaseHistoryGroup[] {
  const groups = new Map<string, PurchaseHistoryGroup>();

  books.forEach((book) => {
    const key = JSON.stringify([
      book.isbn13,
      book.paymentAmount,
      book.transactionMode,
    ]);
    const existing = groups.get(key);

    if (existing) {
      existing.quantity += 1;
    } else {
      groups.set(key, { ...book, key, quantity: 1 });
    }
  });

  return [...groups.values()];
}
