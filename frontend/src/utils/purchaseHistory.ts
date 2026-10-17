import type { PurchaseHistory } from "../api/purchaseHistory";

interface PurchaseHistoryGroup extends PurchaseHistory {
  key: string;
  quantity: number;
}

/** Group copies for display within a single order, preserving the per-copy price. */
export function groupPurchasedBooks(
  books: PurchaseHistory[],
): PurchaseHistoryGroup[] {
  const groups = new Map<string, PurchaseHistoryGroup>();

  books.forEach((book, index) => {
    const isbn13 = book.isbn13 || null;
    const isbn10 = book.isbn10 || null;
    // Without either ISBN, the history response cannot identify matching editions.
    const key = JSON.stringify([
      isbn13,
      isbn10,
      book.paymentAmount,
      book.transactionMode,
      isbn13 || isbn10 ? null : index,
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
