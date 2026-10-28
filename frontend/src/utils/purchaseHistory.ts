import type { PurchaseHistory } from "../api/purchaseHistory";

export interface PurchaseHistoryGroup extends PurchaseHistory {
  key: string;
  quantity: number;
  copyIds: number[];
  borrowingRates: { price: number | null; quantity: number }[];
  unreturnedCopyIds: number[];
  returnedQuantity: number;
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
      if (book.bookCopyId && !existing.copyIds.includes(book.bookCopyId)) {
        existing.copyIds.push(book.bookCopyId);
      }
    } else {
      groups.set(key, {
        ...book,
        key,
        quantity: 1,
        copyIds: book.bookCopyId ? [book.bookCopyId] : [],
        borrowingRates: [],
        unreturnedCopyIds: [],
        returnedQuantity: 0,
      });
    }

    if (book.transactionMode === "borrow") {
      const group = groups.get(key)!;
      if (book.returnTime) group.returnedQuantity += 1;
      else group.unreturnedCopyIds.push(book.bookCopyId);
      const price = book.rentPrice ?? null;
      const rate = group.borrowingRates.find((rate) => rate.price === price);
      if (rate) rate.quantity += 1;
      else group.borrowingRates.push({ price, quantity: 1 });
    }
  });

  return [...groups.values()];
}
