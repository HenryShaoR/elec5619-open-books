import { ApiError, send } from "./auth";
import type { BookCandidate, BookResponse } from "../types/book";

export interface EbookLookupResponse extends BookCandidate {
  format: "PAPER" | "EBOOK" | "UNKNOWN";
}

export async function lookupEbookIsbn(
  isbn: string,
): Promise<EbookLookupResponse> {
  const encoded = encodeURIComponent(isbn);
  const [candidate, classification] = await Promise.all([
    send<BookCandidate>("GET", `/api/admin/books/external/isbn/${encoded}`),
    send<{ format: EbookLookupResponse["format"] }>(
      "GET",
      `/api/admin/books/external/format/${encoded}`,
    ),
  ]);
  return { ...candidate, format: classification.format };
}

export interface EbookUploadPayload {
  title: string;
  authors: string[];
  isbn13: string;
  pageNumber: number | null;
  description: string;
  coverImage: string;
  publishYear: string | null;
  publisher: string | null;
  buyPrice: number | null;
}

export async function uploadEbook(
  book: EbookUploadPayload,
  epub: File,
): Promise<BookResponse> {
  const form = new FormData();
  form.append(
    "book",
    new Blob([JSON.stringify(book)], { type: "application/json" }),
  );
  form.append("epub", epub);
  let response: Response;
  try {
    response = await fetch("/api/admin/books/ebook", {
      method: "POST",
      credentials: "include",
      body: form,
    });
  } catch {
    throw new ApiError(0, "Can't reach the server. Is the backend running?");
  }
  const payload = await response.json().catch(() => null);
  if (!response.ok)
    throw new ApiError(
      response.status,
      payload?.message ?? "Could not upload eBook.",
    );
  return payload as BookResponse;
}

export async function checkEbookEntitlement(
  editionId: number,
): Promise<{ owned: boolean }> {
  try {
    return await send<{ owned: boolean }>(
      "GET",
      `/api/ebooks/${editionId}/entitlement`,
    );
  } catch {
    return { owned: false };
  }
}

export async function getUserEbookEntitlements(): Promise<number[]> {
  try {
    return await send<number[]>("GET", "/api/ebooks/entitlements");
  } catch {
    return [];
  }
}

