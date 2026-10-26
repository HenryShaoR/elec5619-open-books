import { send } from "./auth";
import type { BookCopyStatus } from "../types/book";

export interface SellCandidate {
  title: string;
  authors: string[];
  isbn13: string | null;
  pageNumber: number | null;
  description: string | null;
  coverImage: string | null;
  publishYear: string | null;
  publisher: string | null;
  provider: string;
}

export interface SellListing {
  id: number;
  editionId: number;
  title: string;
  isbn13: string | null;
  coverImage: string | null;
  price: number;
  isNew: boolean;
  status: BookCopyStatus;
  createdAt: string;
}

export interface SellCreatePayload {
  isbn: string;
  price: number;
}

export function lookupSellBook(isbn: string): Promise<SellCandidate> {
  return send<SellCandidate>(
    "GET",
    `/api/sell/lookup/${encodeURIComponent(isbn)}`,
  );
}

export function fetchMyListings(): Promise<SellListing[]> {
  return send<SellListing[]>("GET", "/api/sell/listings");
}

export function withdrawListing(id: number): Promise<void> {
  return send<void>("DELETE", `/api/sell/listings/${id}`);
}

export interface SellerPayoutAccount {
  enabled: boolean;
  connected: boolean;
  ready: boolean;
}
export const getSellerPayoutAccount = () =>
  send<SellerPayoutAccount>("GET", "/api/sell/payout-account");
export const startSellerOnboarding = () =>
  send<{ url: string }>("POST", "/api/sell/payout-account/onboarding");
