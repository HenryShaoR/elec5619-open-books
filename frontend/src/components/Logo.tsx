import { Link } from "react-router-dom";
import { useAuth } from "../hooks/useAuth";

export function Logo({
  className = "",
  to,
}: {
  className?: string;
  to?: string;
}) {
  const { user } = useAuth();
  const target = to ?? (user?.role === "ADMIN" ? "/admin" : "/gallery");

  return (
    <Link
      to={target}
      aria-label="OpenBooks home"
      className={`flex items-center gap-2 group transition-opacity hover:opacity-90 ${className}`}
    >
      <img
        src="/favicon.svg"
        className="w-10 h-10 relative top-0.5"
        alt="OpenBooks logo"
      />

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
