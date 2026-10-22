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

export function getEbookContentUrl(editionId: number | string): string {
  return `/api/ebooks/${editionId}/content`;
}

export async function fetchEbookContent(
  editionId: number | string,
): Promise<ArrayBuffer> {
  let response: Response;
  try {
    response = await fetch(getEbookContentUrl(editionId), {
      credentials: "include",
    });
  } catch {
    throw new ApiError(0, "Can't reach the server. Is the backend running?");
  }

  if (!response.ok) {
    if (response.status === 401) {
      throw new ApiError(401, "Please sign in to read this eBook.");
    }
    if (response.status === 403) {
      throw new ApiError(
        403,
        "You do not own an active license for this eBook.",
      );
    }
    if (response.status === 404) {
      throw new ApiError(
        404,
        "This eBook file is currently unavailable in storage.",
      );
    }
    throw new ApiError(response.status, "Failed to load eBook content.");
  }

  return response.arrayBuffer();
}

export interface EbookProgressResponse {
  location: string | null;
  lastReadAt: string | null;
}

export async function getEbookProgress(
  editionId: number | string,
): Promise<EbookProgressResponse> {
  try {
    return await send<EbookProgressResponse>(
      "GET",
      `/api/ebooks/${editionId}/progress`,
    );
  } catch (err) {
    if (err instanceof ApiError && err.status === 404) {
      return { location: null, lastReadAt: null };
    }
    throw err;
  }
}

export async function saveEbookProgress(
  editionId: number | string,
  location: string,
): Promise<void> {
  await send<void>("PUT", `/api/ebooks/${editionId}/progress`, { location });
}
