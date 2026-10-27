export type Category =
  | "Fiction"
  | "Non-fiction"
  | "Mystery"
  | "Sci-Fi"
  | "History"
  | "Biography"
  | "Self-Help";

export const BOOK_TAGS = [
  { key: "FICTION", label: "Fiction" },
  { key: "NON_FICTION", label: "Non-Fiction" },
  { key: "SCIENCE_FICTION", label: "Science Fiction" },
  { key: "FANTASY", label: "Fantasy" },
  { key: "MYSTERY", label: "Mystery" },
  { key: "THRILLER", label: "Thriller" },
  { key: "ROMANCE", label: "Romance" },
  { key: "HORROR", label: "Horror" },
  { key: "HISTORICAL", label: "Historical" },
  { key: "BIOGRAPHY", label: "Biography" },
  { key: "HISTORY", label: "History" },
  { key: "SCIENCE", label: "Science" },
  { key: "TECHNOLOGY", label: "Technology" },
  { key: "SELF_HELP", label: "Self-Help" },
  { key: "BUSINESS", label: "Business" },
  { key: "PHILOSOPHY", label: "Philosophy" },
  { key: "POETRY", label: "Poetry" },
  { key: "YOUNG_ADULT", label: "Young Adult" },
  { key: "CHILDREN", label: "Children" },
  { key: "COMICS", label: "Comics" },
] as const;

export type BookTagKey = (typeof BOOK_TAGS)[number]["key"];

export function formatBookTag(tag: string): string {
  const match = BOOK_TAGS.find(
    (t) => t.key.toUpperCase() === tag.toUpperCase(),
  );
  if (match) return match.label;
  return tag
    .replace(/_/g, " ")
    .toLowerCase()
    .replace(/\b\w/g, (c) => c.toUpperCase());
}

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
  hasOrdered?: boolean;
  tags?: string[];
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
  price: number | null;
  bookType: string;
  pageNumber: number | null;
  description: string;
  coverImage: string;
  publishYear: string | null;
  publisher: string | null;
  copies: CopyRequest[];
  tags?: string[];
}

export interface BookCandidate {
  title: string;
  authors: string[];
  isbn13: string | null;
  pageNumber: number | null;
  description: string | null;
  coverImage: string | null;
  publishYear: string | null;
  publisher: string | null;
  provider: string;
  tags?: string[];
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
