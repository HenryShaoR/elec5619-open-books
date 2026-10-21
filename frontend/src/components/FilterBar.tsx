import { SORT_OPTIONS } from "../data/sortOptions";
import type { SortKey } from "../types/book";
import { ChevronDownIcon } from "lucide-react";

export type BookTypeFilter = "all" | "paper" | "ebook";

interface FilterBarProps {
  bookType: BookTypeFilter;
  onBookTypeChange: (bookType: BookTypeFilter) => void;
  sort: SortKey;
  onSortChange: (sort: SortKey) => void;
}

export function FilterBar({
  bookType,
  onBookTypeChange,
  sort,
  onSortChange,
}: FilterBarProps) {
  const options: { value: BookTypeFilter; label: string }[] = [
    { value: "all", label: "All books" },
    { value: "paper", label: "Paper books" },
    { value: "ebook", label: "eBooks" },
  ];

  return (
    <div className="flex flex-wrap items-center justify-between gap-4">
      <div className="inline-flex flex-wrap items-center gap-2 rounded-full border border-openbook-line bg-paper-100/70 p-1 shadow-inset-line">
        {options.map((option) => {
          const active = option.value === bookType;
          return (
            <button
              key={option.value}
              type="button"
              aria-pressed={active}
              onClick={() => onBookTypeChange(option.value)}
              className={`cursor-pointer rounded-full px-4 py-1.5 text-xs font-semibold transition-colors duration-150 ${
                active
                  ? "bg-openbook-600 text-white shadow-xs"
                  : "text-openbook-700 hover:bg-white/80 hover:text-openbook-900"
              }`}
            >
              {option.label}
            </button>
          );
        })}
      </div>

      <label className="relative">
        <span className="sr-only">Sort books</span>
        <select
          value={sort}
          onChange={(event) => onSortChange(event.target.value as SortKey)}
          className="cursor-pointer rounded-full border border-openbook-line bg-white py-2 pr-10 pl-4 text-xs font-semibold text-openbook-800 shadow-card transition-colors hover:border-openbook-300 focus:border-openbook-600 focus:ring-2 focus:ring-openbook-500/20 focus:outline-none"
        >
          {SORT_OPTIONS.map((option) => (
            <option key={option.value} value={option.value}>
              {option.label}
            </option>
          ))}
        </select>
        <ChevronDownIcon className="pointer-events-none absolute top-1/2 right-3 -translate-y-1/2 h-4 w-4 stroke-openbook-600" />
      </label>
    </div>
  );
}
