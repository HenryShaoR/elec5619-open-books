import { send } from "./auth";
import type { CopyRequest } from "../types/book";

export type TicketType = "RETURN" | "REFUND" | "SELL" | "GENERAL";
export type TicketState = "DRAFT" | "OPEN" | "CLOSED";
export type TicketResolution =
  "APPROVED" | "REJECTED" | "CANCELLED" | "RESOLVED";
export interface Ticket {
  id: number;
  type: TicketType;
  state: TicketState;
  resolution: TicketResolution | null;
  requesterId: number;
  requesterName: string;
  subject: string;
  description: string;
  adminNote: string | null;
  createdAt: string;
  updatedAt: string;
  submittedAt: string | null;
  closedAt: string | null;
  version: number;
  orderId: number | null;
  bookCopyId: number | null;
  bookTitle: string | null;
  isbn: string | null;
  price: number | null;
  expectedAmount: number | null;
  approvedAmount: number | null;
  paidAmount: number | null;
  refundedAmount: number | null;
  refundableAmount: number | null;
  refundStatus: string | null;
  listingId: number | null;
  resalePrice: number | null;
  rentPrice: number | null;
  sellerPayoutReady: boolean | null;
  sellerPayment: {
    amount: number;
    status: string;
    transferId: string | null;
    error: string | null;
  } | null;
}
export interface TicketInput {
  type: TicketType;
  subject: string;
  description?: string;
  orderId?: number | null;
  bookCopyId?: number | null;
  expectedAmount?: number | null;
  isbn?: string | null;
  price?: number | null;
}
export interface TicketPreview {
  paidAmount: number;
  refundedAmount: number;
  maxRefundAmount: number;
  refundAmount: number | null;
  borrowedWeeks: number | null;
  borrowedAt: string | null;
  weeklyRent: number | null;
}
export const ticketLabels: Record<TicketType, string> = {
  RETURN: "Return Book",
  REFUND: "Refund Book",
  SELL: "Sell Book",
  GENERAL: "General Ticket",
};
export const listTickets = () => send<Ticket[]>("GET", "/api/tickets");
export const getTicket = (id: number) =>
  send<Ticket>("GET", `/api/tickets/${id}`);
export const createTicket = (input: TicketInput) =>
  send<Ticket>("POST", "/api/tickets", input);
export const editTicket = (id: number, version: number, input: TicketInput) =>
  send<Ticket>("PUT", `/api/tickets/${id}`, {
    version,
    subject: input.subject,
    description: input.description,
    expectedAmount: input.expectedAmount,
    isbn: input.isbn,
    price: input.price,
  });
export const submitTicket = (id: number, version: number) =>
  send<Ticket>("POST", `/api/tickets/${id}/submit`, { version });
export const cancelTicket = (id: number, version: number) =>
  send<Ticket>("POST", `/api/tickets/${id}/cancel`, { version });
export const listAdminTickets = (type: TicketType, state: TicketState) =>
  send<Ticket[]>("GET", `/api/admin/tickets?type=${type}&state=${state}`);
export const getAdminTicket = (id: number) =>
  send<Ticket>("GET", `/api/admin/tickets/${id}`);
export const previewTicket = (id: number) =>
  send<TicketPreview>("POST", `/api/admin/tickets/${id}/preview`);
export const resolveTicket = (
  ticket: Ticket,
  resolution: TicketResolution,
  adminNote: string,
  refundAmount?: number,
  received?: boolean,
  copy?: CopyRequest,
) =>
  send<Ticket>("POST", `/api/admin/tickets/${ticket.id}/resolve`, {
    version: ticket.version,
    resolution,
    adminNote,
    refundAmount,
    received,
    copy,
  });
