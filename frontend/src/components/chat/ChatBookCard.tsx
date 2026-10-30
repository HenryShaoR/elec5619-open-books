import { Link } from "react-router-dom";
import { BookOpen, ArrowRight } from "lucide-react";
import type { BookToolResult } from "../../api/chat";

export interface ChatBookCardProps {
  book: BookToolResult;
  onNavigate?: () => void;
}

/**
 * Interactive book card rendered inside the chatbot drawer for recommended books.
 */
export function ChatBookCard({ book, onNavigate }: ChatBookCardProps) {
  return (
    <Link
      to={`/gallery/view/${book.id}`}
      onClick={onNavigate}
      className="group flex min-w-0 max-w-full gap-3 overflow-hidden rounded-xl border border-openbook-line bg-white p-2.5 transition-all hover:border-openbook-500 hover:bg-white hover:shadow-md"
    >
      <div className="h-16 w-12 shrink-0 overflow-hidden rounded-md bg-paper-200 shadow-xs">
        {book.coverImage ? (
          <img
            src={book.coverImage}
            alt={book.title}
            className="h-full w-full object-cover transition-transform group-hover:scale-105"
          />
        ) : (
          <div className="flex h-full w-full items-center justify-center bg-openbook-900 text-gold-400">
            <BookOpen className="h-5 w-5" />
          </div>
        )}
      </div>

      <div className="min-w-0 flex-1 flex flex-col justify-center">
        <h4 className="truncate text-xs font-semibold text-openbook-950 group-hover:text-openbook-700">
          {book.title}
        </h4>
        <p className="truncate text-[11px] text-black/60">
          {book.authors?.join(", ") || "Unknown Author"}
        </p>

        {book.tags && book.tags.length > 0 && (
          <div className="mt-1 flex flex-wrap gap-1">
            {book.tags.slice(0, 2).map((t) => (
              <span
                key={t}
                className="rounded-full bg-openbook-100 px-1.5 py-0.5 text-[9px] font-medium text-openbook-800"
              >
                {t.replace(/_/g, " ")}
              </span>
            ))}
            {book.tags.length > 2 && (
              <span className="text-[9px] text-black/40">
                +{book.tags.length - 2}
              </span>
            )}
          </div>
        )}
      </div>

      <div className="flex items-center text-openbook-600 transition-transform group-hover:translate-x-0.5">
        <ArrowRight className="h-4 w-4" />
      </div>
    </Link>
  );
}

