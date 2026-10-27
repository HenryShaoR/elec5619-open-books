import { send, ApiError } from "./auth";
import { graphqlRequest } from "./graphql";
import type {
  BookResponse,
  CommentResponse,
  PageResponse,
} from "../types/book";

export type { BookResponse };

export interface FetchBooksParams {
  search?: string | null;
  format?: string | null;
  sort?: string | null;
  orderedOnly?: boolean | null;
  page?: number;
  size?: number;
}

const BOOK_CARD_FIELDS = `
  id
  title
  authors
  isbn13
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
  hasOrdered
  tags
  availableCopies {
    isNew
    buyPrice
    rentPrice
    isPlatformUpload
    amount
  }
`;

/**
 * Fetch a paginated page of books matching search, format, and sort criteria via GraphQL.
 */
export async function fetchBooksPage(
  params: FetchBooksParams = {},
): Promise<PageResponse<BookResponse>> {
  const {
    search,
    format = "all",
    sort = "top-rated",
    orderedOnly = false,
    page = 0,
    size = 25,
  } = params;
  const query = `
    query GetBooksPage(
      $search: String
      $format: String
      $sort: String
      $orderedOnly: Boolean
      $page: Int
      $size: Int
    ) {
      booksPage(
        search: $search
        format: $format
        sort: $sort
        orderedOnly: $orderedOnly
        page: $page
        size: $size
      ) {
        content {
          ${BOOK_CARD_FIELDS}
        }
        page
        size
        totalElements
        totalPages
        hasMore
      }
    }
  `;
  const data = await graphqlRequest<{ booksPage: PageResponse<BookResponse> }>(
    query,
    {
      search: search || null,
      format: format || "all",
      sort: sort || "top-rated",
      orderedOnly: Boolean(orderedOnly),
      page,
      size,
    },
  );
  return data.booksPage;
}

/**
 * Fetch books in the bookstore matching an optional search term via GraphQL.
 */
export async function fetchBooks(search?: string): Promise<BookResponse[]> {
  const page = await fetchBooksPage({ search, size: 25 });
  return page.content;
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
 * Fetch paginated comments for a specific book via GraphQL.
 */
export async function fetchBookComments(
  bookId: number | string,
  page = 0,
  size = 50,
  sort = "recent",
): Promise<PageResponse<CommentResponse>> {
  const query = `
    query GetBookComments(
      $bookId: ID!
      $page: Int
      $size: Int
      $sort: String
    ) {
      bookComments(
        bookId: $bookId
        page: $page
        size: $size
        sort: $sort
      ) {
        content {
          id
          userId
          userName
          rating
          text
          createdAt
        }
        page
        size
        totalElements
        totalPages
        hasMore
      }
    }
  `;
  const data = await graphqlRequest<{
    bookComments: PageResponse<CommentResponse>;
  }>(query, {
    bookId: String(bookId),
    page,
    size,
    sort,
  });
  return data.bookComments;
}

/**
 * Fetch detailed information for a single book by its ID via GraphQL,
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
        comments(page: 0, size: 50, sort: "recent") {
          content {
            id
            userId
            userName
            rating
            text
            createdAt
          }
          page
          size
          totalElements
          totalPages
          hasMore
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

export async function fetchComments(
  id: number | string,
  page = 0,
  size = 50,
  sort = "recent",
): Promise<CommentResponse[]> {
  const result = await fetchBookComments(id, page, size, sort);
  return result.content;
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
