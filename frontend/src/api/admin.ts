import { post, send, type UserResponse } from "./auth";

/** A catalogue entry, as the admin console sees it. */
export interface BookResponse {
  id: number;
  title: string;
  authors: string[];
  isbn13: string | null;
  isbn10: string | null;
  price: number | null;
  bookType: string | null;
  pageNumber: number | null;
  description: string | null;
  coverImage: string | null;
  rating: number | null;
  ratingNumber: number;
  createdAt: string;
  availableCopies?: { isNew: boolean; buyPrice: number | null; rentPrice: number | null; isPlatformUpload: boolean; amount: number }[];
}

export interface AdminCopyResponse {
  id: number;
  editionId: number;
  title: string;
  isbn13: string | null;
  isNew: boolean;
  buyPrice: number | null;
  rentPrice: number | null;
  available: boolean;
  uploadedByEmail: string;
}

export interface BookPayload {
  title: string;
  authors: string[];
  isbn13: string;
  isbn10: string;
  price: number | null;
  bookType: string;
  pageNumber: number | null;
  description: string;
  coverImage: string;
  publishYear: string | null;
  publisher: string | null;
  copies: { isNew: boolean; buyPrice: number | null; rentPrice: number | null; canBorrow?: boolean; amount: number }[];
}

export interface BookCandidate {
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
}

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

export function searchExternalBooks(query: string, limit: number = 10): Promise<BookCandidate[]> {
  const params = new URLSearchParams({ q: query, limit: String(limit) });
  return send<BookCandidate[]>("GET", `/api/admin/books/external/search?${params.toString()}`);
}

export function lookupExternalBookByIsbn(isbn: string): Promise<BookCandidate> {
  return send<BookCandidate>("GET", `/api/admin/books/external/isbn/${encodeURIComponent(isbn)}`);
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
