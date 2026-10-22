export type Category =
  | "Fiction"
  | "Non-fiction"
  | "Mystery"
  | "Sci-Fi"
  | "History"
  | "Biography"
  | "Self-Help";

export type Badge = "BESTSELLER" | "STAFF PICK" | "PULITZER" | "NEW" | "AWARD";

export type SortKey =
  "top-rated" | "price-low" | "price-high" | "title" | "newest";

export interface Book {
  id: string;
  title: string;
  author: string;
  description: string;
  price: number;
  rating: number;
  reviewCount: number;
  category: Category;
  badge?: Badge;
  /** Tailwind gradient classes used to paint the placeholder cover. */
  cover: string;
  releasedAt: string;
}

/** A book entry as returned by the book API endpoints. */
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
  publisher: string | null;
  publishDate: string | null;
  availableCopies?: {
    isNew: boolean;
    buyPrice: number | null;
    rentPrice: number | null;
    isPlatformUpload: boolean;
    amount: number;
  }[];
  recommendations?: BookResponse[];
  comments?: PageResponse<CommentResponse> | CommentResponse[];
}

export interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  hasMore?: boolean;
}

export type BookCopyStatus = "AVAILABLE" | "REMOVED" | "SOLD" | "RENTED";

export interface UpdateCopiesPayload {
  copyIds: number[];
  isNew?: boolean;
  buyPrice?: number | null;
  rentPrice?: number | null;
  canBorrow?: boolean;
  status?: "AVAILABLE" | "REMOVED";
}

export interface BatchDeleteCopiesPayload {
  copyIds: number[];
}

export interface AdminCopyResponse {
  id: number;
  editionId: number;
  title: string;
  isbn13: string | null;
  isNew: boolean;
  buyPrice: number | null;
  rentPrice: number | null;
  status: BookCopyStatus;
  uploadedByEmail: string;
}

export interface CopyRequest {
  isNew: boolean;
  buyPrice: number | null;
  rentPrice: number | null;
  canBorrow?: boolean;
  amount: number;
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
  copies: CopyRequest[];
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

export type GroupedCopy = AdminCopyResponse & {
  amount: number;
  copyIds: number[];
};

export interface CommentResponse {
  id: number;
  userId?: number;
  userName: string;
  rating: number;
  text: string;
  createdAt: string;
}
