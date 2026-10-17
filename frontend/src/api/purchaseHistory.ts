export interface PurchaseHistory {
  bookTitle: string;
  isbn10: string | null;
  isbn13: string | null;
  purchaseDate: string;
  paymentAmount: number;
  orderStatus: string;
  transactionMode: "buy" | "borrow";
}

export interface PurchaseOrder {
  orderId: number;
  orderDate: string;
  totalAmount: number;
  orderStatus: string;
  stripeCheckout: boolean;
  books: PurchaseHistory[];
}

export async function getPurchaseHistory(): Promise<PurchaseOrder[]> {
  const response = await fetch("/api/purchases/history", {
    credentials: "include",
  });

  if (!response.ok) {
    throw new Error("Failed to load purchase history");
  }

  return response.json();
}
