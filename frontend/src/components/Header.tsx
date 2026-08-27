import { Link } from "react-router-dom";
import { Logo } from "./Logo";
import { useCart } from "../hooks/useCart";

interface HeaderProps {
  query: string;
  onQueryChange: (value: string) => void;
}

export function Header({ query, onQueryChange }: HeaderProps) {
  const { count } = useCart();

  return (
    <header className="sticky top-0 z-20 border-b border-folio-300/60 bg-folio-200">
      <div className="mx-auto flex max-w-[1800px] flex-wrap items-center gap-4 px-6 py-4 sm:px-10 lg:flex-nowrap lg:gap-8 lg:px-16">
        <Logo />

        <div className="order-3 w-full lg:order-none lg:mx-auto lg:w-auto lg:max-w-xl lg:flex-1">
          <label className="relative block">
            <span className="sr-only">Search books</span>
            <svg
              className="pointer-events-none absolute top-1/2 left-4 -translate-y-1/2 stroke-folio-500"
              width="20"
              height="20"
              viewBox="0 0 24 24"
              fill="none"
              strokeWidth="2"
              strokeLinecap="round"
              aria-hidden="true"
            >
              <circle cx="11" cy="11" r="7" />
              <path d="M20 20l-3.5-3.5" />
            </svg>
            <input
              type="search"
              value={query}
              onChange={(event) => onQueryChange(event.target.value)}
              placeholder="Search books..."
              className="w-full rounded-full border border-folio-300/70 bg-white py-3 pr-5 pl-12 text-[15px] text-folio-900 placeholder:text-folio-500/70 focus:border-folio-500 focus:ring-2 focus:ring-folio-400/40 focus:outline-none"
            />
          </label>
        </div>

        <nav className="ml-auto flex items-center gap-5 lg:ml-0">
          <Link
            to="/signin"
            className="rounded-lg bg-folio-600 px-6 py-2.5 text-[15px] font-semibold text-white shadow-sm transition-colors hover:bg-folio-700"
          >
            Sign In
          </Link>

          <button
            type="button"
            className="relative cursor-pointer p-1 text-folio-900 transition-colors hover:text-folio-600"
            aria-label={`Shopping cart, ${count} items`}
          >
            <svg
              width="26"
              height="26"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="1.7"
              strokeLinecap="round"
              strokeLinejoin="round"
              aria-hidden="true"
            >
              <path d="M4 7h16v13a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V7z" />
              <path d="M9 10V6a3 3 0 0 1 6 0v4" />
            </svg>
            {count > 0 && (
              <span className="absolute -top-1 -right-1 flex h-5 min-w-5 items-center justify-center rounded-full bg-folio-badge px-1 text-[11px] font-bold text-white">
                {count}
              </span>
            )}
          </button>
        </nav>
      </div>
    </header>
  );
}
