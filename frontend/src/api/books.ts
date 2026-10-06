import { send } from "./auth";
import type { BookResponse } from "../types/book";

export type { BookResponse };

/**
 * Fetch all available books in the public catalogue.
 */
export function fetchBooks(search?: string): Promise<BookResponse[]> {
  const query = search ? `?search=${encodeURIComponent(search)}` : "";
  return send<BookResponse[]>("GET", `/api/books${query}`);
}

/**
 * Fetch detailed information for a single book edition by its ID.
 */
export function fetchBookById(id: number | string): Promise<BookResponse> {
  return send<BookResponse>("GET", `/api/books/${id}`);
}

export function fetchComments(
  id: number | string,
): Promise<import("../types/book").CommentResponse[]> {
  return send<import("../types/book").CommentResponse[]>(
    "GET",
    `/api/books/${id}/comments`,
  );
}

export function postComment(
  id: number | string,
  data: { rating: number; text: string },
): Promise<import("../types/book").CommentResponse> {
  return send<import("../types/book").CommentResponse>(
    "POST",
    `/api/books/${id}/comments`,
    data,
  );
}

export function deleteComment(
  bookId: number | string,
  commentId: number | string,
): Promise<void> {
  return send<void>("DELETE", `/api/books/${bookId}/comments/${commentId}`);
}
