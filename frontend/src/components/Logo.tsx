import { Link } from "react-router-dom";

export function Logo({ className = "" }: { className?: string }) {
  return (
    <Link to="/" className={`flex items-baseline gap-2 ${className}`}>
      <span className="font-serif text-3xl font-bold tracking-tight text-folio-900">Folio</span>
      <span className="text-xs font-semibold tracking-[0.2em] text-folio-600">BOOKS</span>
    </Link>
  );
}
