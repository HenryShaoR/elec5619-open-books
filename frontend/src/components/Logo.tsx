import { Link } from "react-router-dom";

export function Logo({ className = "" }: { className?: string }) {
  return (
    <Link to="/gallery" aria-label="OpenBooks home" className={`flex items-center gap-1 ${className}`}>
      {/*
        items-center lines the mark's box up with the text's line box, which is
        not the same thing as lining it up with the word: 'Open' hangs a
        descender below the baseline, so its ink sits 2px lower than its box.
        Measured against a render, not guessed.
      */}
      <BookMark className="relative top-[2px]" />

      {/* Its own baseline row, so BOOK sits on Open's baseline rather than the mark's. */}
      <span className="flex items-baseline gap-1.5">
        <span className="font-serif text-3xl font-bold tracking-tight text-openbook-900">Open</span>
        <span className="font-serif text-xs font-bold tracking-[0.2em] text-openbook-600">BOOKS</span>
      </span>
    </Link>
  );
}

/**
 * The mark on its own, for the favicon and any square crop.
 *
 * Two solid pages and the gutter between them, and no more: page lines or a
 * spine detail would close up at favicon size.
 */
export function BookMark({ className = "" }: { className?: string }) {
  return (
    <svg
      width="44"
      height="44"
      viewBox="0 0 24 24"
      fill="currentColor"
      aria-hidden="true"
      className={`shrink-0 text-openbook-600 ${className}`}
    >
      <path d="M11.1 6.9C8.9 5.2 6.2 4.5 3.8 4.7a.9.9 0 0 0-.8.9v11.2c0 .5.4.9 1 .9 2.1-.1 4.7.5 7.1 2Z" />
      <path d="M12.9 6.9c2.2-1.7 4.9-2.4 7.3-2.2a.9.9 0 0 1 .8.9v11.2c0 .5-.4.9-1 .9-2.1-.1-4.7.5-7.1 2Z" />
    </svg>
  );
}
