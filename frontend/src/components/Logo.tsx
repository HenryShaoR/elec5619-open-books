import { Link } from "react-router-dom";

export function Logo({ className = "" }: { className?: string }) {
  return (
    <Link
      to="/gallery"
      aria-label="OpenBooks home"
      className={`flex items-center gap-1 ${className}`}
    >
      <img
        src="/favicon.svg"
        className="w-12 h-12 relative top-0.5"
        alt="OpenBooks logo"
      />

      {/* Its own baseline row, so BOOK sits on Open's baseline rather than the mark's. */}
      <span className="flex items-baseline gap-1.5">
        <span className="font-serif text-3xl font-bold tracking-tight text-openbook-900">
          Open
        </span>
        <span className="font-serif text-xs font-bold tracking-[0.2em] text-openbook-600">
          BOOKS
        </span>
      </span>
    </Link>
  );
}
