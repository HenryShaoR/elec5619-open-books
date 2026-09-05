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
