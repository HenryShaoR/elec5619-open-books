import { send } from "./auth";
import type { BookResponse } from "../types/book";

export type { BookResponse };

/**
 * Fetch all available books in the public catalogue.
 */
export function fetchBooks(): Promise<BookResponse[]> {
  return send<BookResponse[]>("GET", "/api/books");
}

/**
 * Fetch detailed information for a single book edition by its ID.
 */
export function fetchBookById(id: number | string): Promise<BookResponse> {
  return send<BookResponse>("GET", `/api/books/${id}`);
}
