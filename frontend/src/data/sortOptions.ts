import type { SortKey } from "../types/book";

export const SORT_OPTIONS: { value: SortKey; label: string }[] = [
  { value: "top-rated", label: "Top Rated" },
  { value: "newest", label: "Newest" },
  { value: "price-low", label: "Price: Low to High" },
  { value: "price-high", label: "Price: High to Low" },
  { value: "title", label: "Title A–Z" },
];
