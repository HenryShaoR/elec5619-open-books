import type { PurchaseHistory } from "./purchaseHistory";

export type CheckoutItem = {
  editionId: number;
  isNew: boolean;
  quantity: number;
  mode: "buy" | "borrow";
  unitPrice: number;
};
export type CheckoutRequest = { items: CheckoutItem[] };
export type CheckoutResponse = {
  orderId: number;
  totalAmount: number;
  orderStatus: string;
  paymentStatus: string;
  checkoutUrl: string | null;
  currency: string;
  subtotalCents: number;
  shippingCents: number;
  taxCents: number;
  totalCents: number;
  expiresAt: string | null;
  books: PurchaseHistory[];
};
export type CheckoutDraft = {
  key: string;
  request: string;
  items: { id: string; quantity: number }[];
  orderId?: number;
};
const DRAFT_KEY = "openbook.checkout";
export function readCheckoutDraft(): CheckoutDraft | null {
  try {
    return JSON.parse(sessionStorage.getItem(DRAFT_KEY) || "null");
  } catch {
    return null;
  }
}
export function saveCheckoutDraft(draft: CheckoutDraft) {
  sessionStorage.setItem(DRAFT_KEY, JSON.stringify(draft));
}
export function clearCheckoutDraft() {
  sessionStorage.removeItem(DRAFT_KEY);
}
async function paymentRequest(
  path: string,
  init?: RequestInit,
): Promise<CheckoutResponse> {
  const response = await fetch(path, { credentials: "include", ...init });
  if (!response.ok) {
    const body = await response.json().catch(() => ({}));
    throw new Error(
      response.status === 401
        ? "Please sign in before paying."
        : body.message ||
            body.detail ||
            "Payment request failed. Please try again.",
    );
  }
  return response.json();
}
export function submitCheckout(request: CheckoutRequest, key: string) {
  return paymentRequest("/api/checkout", {
    method: "POST",
    headers: { "Content-Type": "application/json", "Idempotency-Key": key },
    body: JSON.stringify(request),
  });
}
export function getPayment(orderId: number) {
  return paymentRequest(`/api/orders/${orderId}/payment`);
}
export function resumeCheckout(orderId: number) {
  return paymentRequest(`/api/orders/${orderId}/checkout`, {
    method: "POST",
  });
}
export function cancelOrder(orderId: number) {
  return paymentRequest(`/api/orders/${orderId}/cancel`, {
    method: "POST",
  });
}
