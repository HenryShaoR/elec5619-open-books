import { CATEGORIES } from "../data/books";
import { SORT_OPTIONS } from "../data/sortOptions";
import type { Category, SortKey } from "../types/book";

interface FilterBarProps {
  category: Category | "All";
  onCategoryChange: (category: Category | "All") => void;
  sort: SortKey;
  onSortChange: (sort: SortKey) => void;
}

export function FilterBar({ category, onCategoryChange, sort, onSortChange }: FilterBarProps) {
  const options: (Category | "All")[] = ["All", ...CATEGORIES];

  return (
    <div className="flex flex-wrap items-center justify-between gap-4">
      <div className="flex flex-wrap items-center gap-3">
        {options.map((option) => {
          const active = option === category;
          return (
            <button
              key={option}
              type="button"
              onClick={() => onCategoryChange(option)}
              className={`cursor-pointer rounded-full border px-5 py-2 text-[15px] font-medium transition-colors ${
                active
                  ? "border-openbook-600 bg-openbook-600 text-white"
                  : "border-openbook-line bg-white text-openbook-900 hover:border-openbook-400"
              }`}
            >
              {option}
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
        <svg
          className="pointer-events-none absolute top-1/2 right-4 -translate-y-1/2 stroke-openbook-900"
          width="16"
          height="16"
          viewBox="0 0 24 24"
          fill="none"
          strokeWidth="2"
          strokeLinecap="round"
          strokeLinejoin="round"
          aria-hidden="true"
        >
          <path d="M6 9l6 6 6-6" />
        </svg>
      </label>
    </div>
  );
}
