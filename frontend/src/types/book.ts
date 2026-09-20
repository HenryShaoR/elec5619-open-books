export type Category =
  | "Fiction"
  | "Non-fiction"
  | "Mystery"
  | "Sci-Fi"
  | "History"
  | "Biography"
  | "Self-Help";

export type Badge = "BESTSELLER" | "STAFF PICK" | "PULITZER" | "NEW" | "AWARD";

export type SortKey = "top-rated" | "price-low" | "price-high" | "title" | "newest";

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
