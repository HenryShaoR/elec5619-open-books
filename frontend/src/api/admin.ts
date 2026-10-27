import { post, send, type UserResponse } from "./auth";
import type {
  BookResponse,
  AdminCopyResponse,
  BookPayload,
  BookCandidate,
  CopyRequest,
  GroupedCopy,
  PageResponse,
  UpdateCopiesPayload,
  BatchDeleteCopiesPayload,
} from "../types/book";

export type {
  BookResponse,
  AdminCopyResponse,
  BookPayload,
  BookCandidate,
  CopyRequest,
  GroupedCopy,
  PageResponse,
  UpdateCopiesPayload,
  BatchDeleteCopiesPayload,
};

// ---------- catalogue ----------

export function listBooks(
  query: string = "",
  page: number = 0,
  size: number = 50,
): Promise<PageResponse<BookResponse>> {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size),
  });
  if (query.trim()) {
    params.set("q", query.trim());
  }
  return send<PageResponse<BookResponse>>(
    "GET",
    `/api/admin/books?${params.toString()}`,
  );
}

export function getBook(id: number): Promise<BookResponse> {
  return send<BookResponse>("GET", `/api/admin/books/${id}`);
}

export function addBook(book: BookPayload): Promise<BookResponse> {
  return post<BookResponse>("/api/admin/books", book);
}

export interface PresignedUploadResponse {
  uploadUrl: string;
  storageKey: string;
  publicUrl?: string;
  expiresInSeconds: number;
}

export function createPresignedUpload(
  assetType: "EBOOK" | "AUDIOBOOK" | "COVER",
  filename: string,
  contentType: string,
): Promise<PresignedUploadResponse> {
  return post<PresignedUploadResponse>("/api/admin/books/upload-url", {
    assetType,
    filename,
    contentType,
  });
}

export function updateBook(
  id: number,
  book: BookPayload,
): Promise<BookResponse> {
  return send<BookResponse>("PUT", `/api/admin/books/${id}`, book);
}

export function removeBook(id: number): Promise<void> {
  return send<void>("DELETE", `/api/admin/books/${id}`);
}

export function listEditionCopies(
  editionId: number,
  copyId?: number,
  page: number = 0,
  size: number = 50,
): Promise<PageResponse<AdminCopyResponse>> {
  const params = new URLSearchParams({
    page: String(page),
    size: String(size),
  });
  if (copyId != null && !isNaN(copyId)) {
    params.set("copyId", String(copyId));
  }
  return send<PageResponse<AdminCopyResponse>>(
    "GET",
    `/api/admin/books/${editionId}/copies?${params.toString()}`,
  );
}

export function addEditionCopies(
  editionId: number,
  copies: CopyRequest[],
): Promise<void> {
  return post<void>(`/api/admin/books/${editionId}/copies`, copies);
}

export function updateCopies(
  editionId: number,
  payload: UpdateCopiesPayload,
): Promise<{ message: string }> {
  return send<{ message: string }>(
    "PATCH",
    `/api/admin/books/${editionId}/copies`,
    payload,
  );
}

export function deleteCopies(
  editionId: number,
  copyIds: number[],
): Promise<void> {
  return send<void>("DELETE", `/api/admin/books/${editionId}/copies`, {
    copyIds,
  });
}

export function searchExternalBooks(
  query: string,
  limit: number = 10,
): Promise<BookCandidate[]> {
  const params = new URLSearchParams({ q: query, limit: String(limit) });
  return send<BookCandidate[]>(
    "GET",
    `/api/admin/books/external/search?${params.toString()}`,
  );
}

export function lookupExternalBookByIsbn(isbn: string): Promise<BookCandidate> {
  return send<BookCandidate>(
    "GET",
    `/api/admin/books/external/isbn/${encodeURIComponent(isbn)}`,
  );
}

// ---------- accounts ----------

export function listUsers(): Promise<UserResponse[]> {
  return send<UserResponse[]>("GET", "/api/admin/users");
}

export function suspendUser(id: number): Promise<UserResponse> {
  return post<UserResponse>(`/api/admin/users/${id}/suspend`);
}

export function activateUser(id: number): Promise<UserResponse> {
  return post<UserResponse>(`/api/admin/users/${id}/activate`);
}
