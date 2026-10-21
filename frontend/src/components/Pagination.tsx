import { useState, type FormEvent } from "react";
import { ChevronLeft, ChevronRight } from "lucide-react";

export interface PaginationProps {
  currentPage: number;
  totalPages: number;
  totalItems: number;
  pageSize: number;
  onPageChange: (page: number) => void;
  className?: string;
  itemLabel?: string;
}

export function Pagination({
  currentPage,
  totalPages,
  totalItems,
  pageSize,
  onPageChange,
  className = "mt-12 flex flex-col items-center justify-between gap-4 border-t border-openbook-line/80 pt-6 sm:flex-row",
  itemLabel = "items",
}: PaginationProps) {
  const [jumpInput, setJumpInput] = useState("");
  const effectiveTotalPages = Math.max(1, totalPages);

  const handleJump = (e: FormEvent) => {
    e.preventDefault();
    const targetPage = parseInt(jumpInput.trim(), 10);
    if (
      !isNaN(targetPage) &&
      targetPage >= 1 &&
      targetPage <= effectiveTotalPages
    ) {
      onPageChange(targetPage);
      setJumpInput("");
    }
  };

  // Generate page numbers with ellipses
  const getPageNumbers = (): (number | "...")[] => {
    if (effectiveTotalPages <= 7) {
      return Array.from({ length: effectiveTotalPages }, (_, i) => i + 1);
    }

    if (currentPage <= 4) {
      return [1, 2, 3, 4, 5, "...", effectiveTotalPages];
    }

    if (currentPage >= effectiveTotalPages - 3) {
      return [
        1,
        "...",
        effectiveTotalPages - 4,
        effectiveTotalPages - 3,
        effectiveTotalPages - 2,
        effectiveTotalPages - 1,
        effectiveTotalPages,
      ];
    }

    return [
      1,
      "...",
      currentPage - 1,
      currentPage,
      currentPage + 1,
      "...",
      effectiveTotalPages,
    ];
  };

  const pages = getPageNumbers();
  const startItem = totalItems === 0 ? 0 : (currentPage - 1) * pageSize + 1;
  const endItem =
    totalItems === 0 ? 0 : Math.min(currentPage * pageSize, totalItems);

  return (
    <nav aria-label="Pagination" className={className}>
      {/* Total count & range info */}
      <div className="flex items-center gap-3 text-xs sm:text-sm text-openbook-600">
        <span>
          Showing{" "}
          <span className="font-semibold text-openbook-900 tabular-nums">
            {startItem}–{endItem}
          </span>{" "}
          of{" "}
          <span className="font-semibold text-openbook-900 tabular-nums">
            {totalItems}
          </span>{" "}
          {itemLabel}
        </span>
      </div>

      {/* Main navigation controls: Prev, Pages, Next */}
      <div className="flex items-center gap-1 sm:gap-1.5">
        {/* Previous page button */}
        <button
          type="button"
          onClick={() => onPageChange(currentPage - 1)}
          disabled={currentPage <= 1}
          aria-label="Previous page"
          className="inline-flex h-9 items-center gap-1 rounded-lg border border-openbook-line bg-white px-3 text-xs font-semibold text-openbook-700 shadow-2xs transition hover:bg-paper-100 hover:text-openbook-900 disabled:pointer-events-none disabled:opacity-40 cursor-pointer"
        >
          <ChevronLeft className="h-4 w-4" />
          <span className="hidden sm:inline">Prev</span>
        </button>

        {/* Page buttons */}
        <div className="flex items-center gap-1">
          {pages.map((p, idx) => {
            if (p === "...") {
              return (
                <span
                  key={`ellipsis-${idx}`}
                  className="flex h-9 w-8 items-center justify-center text-xs font-medium text-paper-300 select-none"
                >
                  •••
                </span>
              );
            }

            const isActive = p === currentPage;
            return (
              <button
                key={p}
                type="button"
                onClick={() => onPageChange(p)}
                aria-current={isActive ? "page" : undefined}
                className={`flex h-9 min-w-9 items-center justify-center rounded-lg px-2.5 text-xs font-semibold tabular-nums transition ${
                  isActive
                    ? "bg-openbook-600 text-white shadow-xs"
                    : "border border-openbook-line bg-white text-openbook-800 shadow-2xs hover:border-openbook-300 hover:bg-paper-50 cursor-pointer"
                }`}
              >
                {p}
              </button>
            );
          })}
        </div>

        {/* Next page button */}
        <button
          type="button"
          onClick={() => onPageChange(currentPage + 1)}
          disabled={currentPage >= effectiveTotalPages}
          aria-label="Next page"
          className="inline-flex h-9 items-center gap-1 rounded-lg border border-openbook-line bg-white px-3 text-xs font-semibold text-openbook-700 shadow-2xs transition hover:bg-paper-100 hover:text-openbook-900 disabled:pointer-events-none disabled:opacity-40 cursor-pointer"
        >
          <span className="hidden sm:inline">Next</span>
          <ChevronRight className="h-4 w-4" />
        </button>
      </div>

      {/* Jump to Page Input Box */}
      <form
        onSubmit={handleJump}
        className="flex items-center gap-2 text-xs sm:text-sm text-openbook-600"
      >
        <span>Go to</span>
        <input
          type="number"
          min={1}
          max={effectiveTotalPages}
          disabled={effectiveTotalPages <= 1}
          placeholder={String(currentPage)}
          value={jumpInput}
          onChange={(e) => setJumpInput(e.target.value)}
          aria-label="Target page number"
          className="h-9 w-14 rounded-lg border border-openbook-line bg-white px-2 text-center text-xs font-medium text-openbook-900 tabular-nums shadow-card focus:border-openbook-600 focus:outline-none disabled:opacity-40"
        />
        <span>page</span>
        <button
          type="submit"
          disabled={
            effectiveTotalPages <= 1 ||
            !jumpInput ||
            parseInt(jumpInput, 10) < 1 ||
            parseInt(jumpInput, 10) > effectiveTotalPages
          }
          className="h-9 cursor-pointer rounded-lg border border-openbook-line bg-white px-3 text-xs font-semibold text-openbook-700 shadow-2xs transition hover:bg-paper-100 hover:text-openbook-900 disabled:pointer-events-none disabled:opacity-40"
        >
          Go
        </button>
      </form>
    </nav>
  );
}
