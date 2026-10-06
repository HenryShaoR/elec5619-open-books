export interface PurchaseHistory {
  bookTitle: string;
  isbn10: string;
  isbn13: string;
  purchaseDate: string;
  paymentAmount: number;
  orderStatus: string;
}

export async function getPurchaseHistory(): Promise<PurchaseHistory[]> {
  const response = await fetch("/api/purchases/history", {
    credentials: "include",
  });

  if (!response.ok) {
    throw new Error("Failed to load purchase history");
  }

  return response.json();
}