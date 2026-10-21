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
      <div className="flex flex-wrap items-center gap-3">
        {options.map((option) => {
          const active = option.value === bookType;
          return (
            <button
              key={option.value}
              type="button"
              aria-pressed={active}
              onClick={() => onBookTypeChange(option.value)}
              className={`cursor-pointer rounded-full border px-5 py-2 text-[15px] font-medium transition-colors ${
                active
                  ? "border-openbook-600 bg-openbook-600 text-white"
                  : "border-openbook-line bg-white text-openbook-900 hover:border-openbook-400"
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
          className="cursor-pointer rounded-full border border-openbook-line bg-white py-2.5 pr-11 pl-5 text-[15px] text-openbook-900 focus:border-openbook-500 focus:outline-none"
        >
          {SORT_OPTIONS.map((option) => (
            <option key={option.value} value={option.value}>
              {option.label}
            </option>
          ))}
        </select>
        <ChevronDownIcon className="pointer-events-none absolute top-1/2 right-4 -translate-y-1/2 stroke-openbook-900" />
      </label>
    </div>
  );
}
