import { ApiError, send } from "./auth";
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
