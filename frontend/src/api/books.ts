import { send, ApiError } from "./auth";
import { graphqlRequest } from "./graphql";
import type { BookResponse, CommentResponse } from "../types/book";

export type { BookResponse };

const BOOK_CARD_FIELDS = `
  id
  title
  authors
  isbn13
  isbn10
  price
  bookType
  pageNumber
  description
  coverImage
  rating
  ratingNumber
  createdAt
  publisher
  publishDate
  availableCopies {
    isNew
    buyPrice
    rentPrice
    isPlatformUpload
    amount
  }
`;

/**
 * Fetch books in the public catalogue matching an optional search term via GraphQL.
 */
export async function fetchBooks(search?: string): Promise<BookResponse[]> {
  const query = `
    query GetBooks($search: String) {
      books(search: $search) {
        ${BOOK_CARD_FIELDS}
      }
    }
  `;
  const data = await graphqlRequest<{ books: BookResponse[] }>(query, {
    search: search || null,
  });
  return data.books;
}

/**
 * Fetch targeted books by their IDs via GraphQL (e.g. for cart and checkout pages).
 */
export async function fetchBooksByIds(
  ids: (number | string)[],
): Promise<BookResponse[]> {
  if (!ids || ids.length === 0) {
    return [];
  }
  const query = `
    query GetBooksByIds($ids: [ID!]!) {
      booksByIds(ids: $ids) {
        ${BOOK_CARD_FIELDS}
      }
    }
  `;
  const data = await graphqlRequest<{ booksByIds: BookResponse[] }>(query, {
    ids: ids.map(String),
  });
  return data.booksByIds;
}

/**
 * Fetch detailed information for a single book edition by its ID via GraphQL,
 * including nested available copies, recommendations, and reviews.
 */
export async function fetchBookById(
  id: number | string,
): Promise<BookResponse> {
  const query = `
    query GetBookById($id: ID!) {
      bookById(id: $id) {
        ${BOOK_CARD_FIELDS}
        recommendations {
          ${BOOK_CARD_FIELDS}
        }
        comments {
          id
          userId
          userName
          rating
          text
          createdAt
        }
      }
    }
  `;
  const data = await graphqlRequest<{ bookById: BookResponse | null }>(query, {
    id: String(id),
  });
  if (!data.bookById) {
    throw new ApiError(404, "Book not found");
  }
  return data.bookById;
}

export function fetchComments(id: number | string): Promise<CommentResponse[]> {
  return send<CommentResponse[]>("GET", `/api/books/${id}/comments`);
}

export function postComment(
  id: number | string,
  data: { rating: number; text: string },
): Promise<CommentResponse> {
  return send<CommentResponse>("POST", `/api/books/${id}/comments`, data);
}

export function deleteComment(
  bookId: number | string,
  commentId: number | string,
): Promise<void> {
  return send<void>("DELETE", `/api/books/${bookId}/comments/${commentId}`);
}
