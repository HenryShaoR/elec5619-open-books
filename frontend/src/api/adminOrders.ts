import { ApiError, post, send } from "./auth";
import type { PurchaseOrder } from "./purchaseHistory";

/** Read-only lookup shared by admin return and refund workflows. */
export async function getAdminOrder(
  orderId: number,
): Promise<PurchaseOrder | null> {
  try {
    return await send<PurchaseOrder>("GET", `/api/admin/orders/${orderId}`);
  } catch (error) {
    if (error instanceof ApiError && error.status === 404) return null;
    throw error;
  }
}

export interface BookReturnItem {
  bookCopyId: number;
  bookTitle: string;
  isbn13: string;
  borrowedAt: string;
  returnedAt: string | null;
  bookPrice: number;
  rentPrice: number;
  borrowedWeeks: number;
  refundAmount: number;
  refundStatus: string;
  returnId: string | null;
}

export interface BookReturnResult {
  orderId: number;
  calculatedAt: string;
  totalRefundAmount: number;
  books: BookReturnItem[];
}

export function previewBookReturn(orderId: number, bookCopyIds: number[]) {
  return post<BookReturnResult>(
    `/api/admin/orders/${orderId}/returns/preview`,
    { bookCopyIds },
  );
}

export function confirmBookReturn(
  orderId: number,
  bookCopyIds: number[],
  expectedRefundAmount: number,
) {
  return post<BookReturnResult>(`/api/admin/orders/${orderId}/returns`, {
    bookCopyIds,
    expectedRefundAmount,
  });
}

export function getBookReturns(orderId: number) {
  return send<BookReturnResult>("GET", `/api/admin/orders/${orderId}/returns`);
}
