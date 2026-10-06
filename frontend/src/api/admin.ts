import { post, send, type UserResponse } from "./auth";
import type {
  BookResponse,
  AdminCopyResponse,
  BookPayload,
  BookCandidate,
  CopyRequest,
  GroupedCopy,
} from "../types/book";

export type {
  BookResponse,
  AdminCopyResponse,
  BookPayload,
  BookCandidate,
  CopyRequest,
  GroupedCopy,
};

// ---------- catalogue ----------

export function listBooks(): Promise<BookResponse[]> {
  return send<BookResponse[]>("GET", "/api/admin/books");
}

export function addBook(book: BookPayload): Promise<BookResponse> {
  return post<BookResponse>("/api/admin/books", book);
}

export function removeBook(id: number): Promise<void> {
  return send<void>("DELETE", `/api/admin/books/${id}`);
}

export function listCopies(): Promise<AdminCopyResponse[]> {
  return send<AdminCopyResponse[]>("GET", "/api/admin/books/copies");
}

export function removeCopy(id: number): Promise<void> {
  return send<void>("DELETE", `/api/admin/books/copies/${id}`);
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
