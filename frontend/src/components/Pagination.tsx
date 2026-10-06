import { useState, type FormEvent } from "react";
import { ChevronLeft, ChevronRight } from "lucide-react";

export interface PaginationProps {
  currentPage: number;
  totalPages: number;
  totalItems: number;
  pageSize: number;
  onPageChange: (page: number) => void;
}

export function Pagination({
  currentPage,
  totalPages,
  totalItems,
  pageSize,
  onPageChange,
}: PaginationProps) {
  const [jumpInput, setJumpInput] = useState("");

  if (totalItems === 0 || totalPages <= 1) return null;

  const handleJump = (e: FormEvent) => {
    e.preventDefault();
    const targetPage = parseInt(jumpInput.trim(), 10);
    if (!isNaN(targetPage) && targetPage >= 1 && targetPage <= totalPages) {
      onPageChange(targetPage);
      setJumpInput("");
    }
  };

  // Generate page numbers with ellipses
  const getPageNumbers = (): (number | "...")[] => {
    if (totalPages <= 7) {
      return Array.from({ length: totalPages }, (_, i) => i + 1);
    }

    if (currentPage <= 4) {
      return [1, 2, 3, 4, 5, "...", totalPages];
    }

    if (currentPage >= totalPages - 3) {
      return [
        1,
        "...",
        totalPages - 4,
        totalPages - 3,
        totalPages - 2,
        totalPages - 1,
        totalPages,
      ];
    }

    return [
      1,
      "...",
      currentPage - 1,
      currentPage,
      currentPage + 1,
      "...",
      totalPages,
    ];
  };

  const pages = getPageNumbers();
  const startItem = (currentPage - 1) * pageSize + 1;
  const endItem = Math.min(currentPage * pageSize, totalItems);

  return (
    <nav
      aria-label="Pagination"
      className="mt-12 flex flex-col items-center justify-between gap-4 border-t border-openbook-line/70 pt-6 sm:flex-row"
    >
      {/* Total count & range info */}
      <div className="flex items-center gap-3 text-xs sm:text-sm text-openbook-600">
        <span>
          Showing{" "}
          <span className="font-semibold text-openbook-900">
            {startItem}–{endItem}
          </span>{" "}
          of{" "}
          <span className="font-semibold text-openbook-900">{totalItems}</span>{" "}
          books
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
          className="inline-flex h-9 items-center gap-1 rounded-lg border border-openbook-line bg-white px-3 text-xs font-semibold text-openbook-700 transition hover:bg-openbook-100 hover:text-openbook-900 disabled:pointer-events-none disabled:opacity-40"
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
                  className="flex h-9 w-8 items-center justify-center text-xs font-medium text-openbook-400 select-none"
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
                className={`flex h-9 min-w-9 items-center justify-center rounded-lg px-2.5 text-xs font-semibold transition ${
                  isActive
                    ? "bg-openbook-600 text-white shadow-xs"
                    : "border border-openbook-line bg-white text-openbook-800 hover:border-openbook-300 hover:bg-openbook-50"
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
          disabled={currentPage >= totalPages}
          aria-label="Next page"
          className="inline-flex h-9 items-center gap-1 rounded-lg border border-openbook-line bg-white px-3 text-xs font-semibold text-openbook-700 transition hover:bg-openbook-100 hover:text-openbook-900 disabled:pointer-events-none disabled:opacity-40"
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
          max={totalPages}
          placeholder={String(currentPage)}
          value={jumpInput}
          onChange={(e) => setJumpInput(e.target.value)}
          aria-label="Target page number"
          className="h-9 w-14 rounded-lg border border-openbook-line bg-white px-2 text-center text-xs font-medium text-openbook-900 shadow-xs focus:border-openbook-500 focus:outline-none"
        />
        <span>page</span>
        <button
          type="submit"
          disabled={
            !jumpInput ||
            parseInt(jumpInput, 10) < 1 ||
            parseInt(jumpInput, 10) > totalPages
          }
          className="h-9 cursor-pointer rounded-lg bg-openbook-100 px-3 text-xs font-semibold text-openbook-700 transition hover:bg-openbook-600 hover:text-white disabled:pointer-events-none disabled:opacity-40"
        >
          Go
        </button>
      </form>
    </nav>
  );
}
