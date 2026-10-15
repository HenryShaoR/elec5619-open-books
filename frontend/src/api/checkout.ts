export type CheckoutItem = {
  editionId: number;
  isNew: boolean;
  quantity: number;
  mode: "buy" | "borrow";
  unitPrice: number;
};

export type CheckoutRequest = {
  items: CheckoutItem[];
};

export type CheckoutResponse = {
  orderId: number;
  totalAmount: number;
  orderStatus: string;
};

export async function submitCheckout(
  request: CheckoutRequest
): Promise<CheckoutResponse> {
  const response = await fetch("/api/checkout", {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
    },
    credentials: "include",
    body: JSON.stringify(request),
  });

  if (!response.ok) {
    throw new Error("Checkout failed");
  }

  return response.json();
}
