import { ApiError, send } from "./auth";

export interface EbookLookupResponse {
  title: string;
  authors: string[];
  isbn13: string | null;
  isbn10: string | null;
  pageNumber: number | null;
  description: string | null;
  coverImage: string | null;
  publishYear: string | null;
  publisher: string | null;
  provider: string;
  format: "PAPER" | "EBOOK" | "UNKNOWN";
}

export interface EbookResponse {
  id: number;
  title: string;
  authors: string[];
  isbn13: string | null;
  coverImage: string | null;
  description: string | null;
  buyPrice: number | null;
  rentPrice: number | null;
}

export function lookupEbookIsbn(isbn: string): Promise<EbookLookupResponse> {
  return send<EbookLookupResponse>(
    "GET",
    `/api/admin/ebooks/lookup/${encodeURIComponent(isbn)}`,
  );
}

export function listEbooks(): Promise<EbookResponse[]> {
  return send<EbookResponse[]>("GET", "/api/ebooks");
}

export function getEbook(id: number | string): Promise<EbookResponse> {
  return send<EbookResponse>("GET", `/api/ebooks/${id}`);
}

export interface EbookUploadPayload {
  title: string;
  authors: string[];
  isbn13: string;
  isbn10: string;
  pageNumber: number | null;
  description: string;
  coverImage: string;
  publishYear: string | null;
  publisher: string | null;
  buyPrice: number | null;
  rentPrice: number | null;
}

export async function uploadEbook(
  book: EbookUploadPayload,
  epub: File,
): Promise<EbookResponse> {
  const form = new FormData();
  form.append(
    "book",
    new Blob([JSON.stringify(book)], { type: "application/json" }),
  );
  form.append("epub", epub);
  let response: Response;
  try {
    response = await fetch("/api/admin/ebooks", {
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
  return payload as EbookResponse;
}
