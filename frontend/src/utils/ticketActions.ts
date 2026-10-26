import type { PurchaseHistory } from "../api/purchaseHistory";
import type { Ticket } from "../api/tickets";
import { BookFormats } from "../models/BookFormat.ts";

export interface PurchaseTicketAction {
  label: string;
  kind: "RETURN" | "REFUND" | "RETURNED" | "DRAFT" | "VIEW";
  ticket?: Ticket;
  maxRefund: number;
}

/** Determine the action for one exact order item, never a group of ISBN copies. */
export function purchaseTicketAction(
  orderId: number,
  orderStatus: string,
  book: PurchaseHistory,
  tickets: Ticket[],
): PurchaseTicketAction | null {
  if (
    !book.bookCopyId ||
    BookFormats.isDigital(book.bookType) ||
    !["PAID", "COMPLETED"].includes(orderStatus)
  )
    return null;
  if (book.transactionMode === "borrow" && book.returnTime)
    return { label: "Returned", kind: "RETURNED", maxRefund: 0 };
  const related = tickets.filter(
    (ticket) =>
      ticket.orderId === orderId && ticket.bookCopyId === book.bookCopyId,
  );
  const active = related.find((ticket) => ticket.state !== "CLOSED");
  const committedCents = related.reduce(
    (sum, ticket) => sum + Math.round((ticket.approvedAmount ?? 0) * 100),
    0,
  );
  const maxRefund =
    Math.max(0, Math.round(book.paymentAmount * 100) - committedCents) / 100;
  if (active)
    return {
      label: active.state === "OPEN" ? "View ticket" : "Continue draft",
      kind: active.state === "OPEN" ? "VIEW" : "DRAFT",
      ticket: active,
      maxRefund,
    };
  if (book.transactionMode === "buy" && maxRefund === 0)
    return {
      label: "View refund",
      kind: "VIEW",
      ticket: related[0],
      maxRefund,
    };
  return {
    label: book.transactionMode === "borrow" ? "Return" : "Refund",
    kind: book.transactionMode === "borrow" ? "RETURN" : "REFUND",
    maxRefund,
  };
}
