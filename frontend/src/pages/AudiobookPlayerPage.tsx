import { useEffect, useState } from "react";
import { Link, useParams } from "react-router-dom";
import {
  ArrowLeft,
  Headphones,
  Play,
  Pause,
  RotateCcw,
  RotateCw,
  Volume2,
} from "lucide-react";
import { fetchBookById, type BookResponse } from "../api/books";
import { checkDigitalBookEntitlement } from "../api/digitalBooks";
import { useAuth } from "../hooks/useAuth";
import { Loading } from "../components/Loading";
import { BookFormats } from "../models/BookFormat";

export default function AudiobookPlayerPage() {
  const { id } = useParams<{ id: string }>();
  const { user } = useAuth();
  const [book, setBook] = useState<BookResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [isOwned, setIsOwned] = useState(false);
  const [isPlaying, setIsPlaying] = useState(false);
  const [playbackSpeed, setPlaybackSpeed] = useState("1.0x");

  useEffect(() => {
    if (!id) return;
    let active = true;

    fetchBookById(id)
      .then((data) => {
        if (!active) return;
        setBook(data);
        if (user) {
          return checkDigitalBookEntitlement(data.id);
        }
        return { owned: false };
      })
      .then((entitlement) => {
        if (active && entitlement) {
          setIsOwned(entitlement.owned);
        }
      })
      .catch(console.error)
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [id, user]);

  if (loading) {
    return <Loading fullPage message="Loading audiobook player…" />;
  }

  if (!book) {
    return (
      <div className="flex min-h-screen flex-col items-center justify-center p-6 text-center">
        <h1 className="font-serif text-2xl font-bold text-openbook-900">
          Audiobook Not Found
        </h1>
        <Link to="/gallery" className="btn btn-primary mt-4">
          Return to Gallery
        </Link>
      </div>
    );
  }

  const format = BookFormats.from(book.bookType);
  const authorsText = book.authors?.length
    ? book.authors.join(", ")
    : "Unknown Author";

  return (
    <div className="min-h-screen bg-gradient-to-b from-purple-950 via-openbook-950 to-black text-white flex flex-col justify-between">
      {/* Header bar */}
      <header className="flex items-center justify-between px-6 py-4 border-b border-white/10 backdrop-blur-md">
        <Link
          to={`/gallery/view/${book.id}`}
          className="inline-flex items-center gap-2 text-sm font-semibold text-white/80 hover:text-white transition-colors"
        >
          <ArrowLeft className="h-4 w-4" />
          <span>Back to Book Details</span>
        </Link>
        <span className="chip bg-purple-500/20 text-purple-200 border border-purple-400/30 text-xs tracking-wider uppercase">
          Audiobook Player
        </span>
      </header>

      {/* Main player display */}
      <main className="mx-auto flex w-full max-w-lg flex-1 flex-col items-center justify-center px-6 py-10 text-center">
        {/* Album Artwork */}
        <div className="relative aspect-square w-64 max-w-full overflow-hidden rounded-3xl border border-white/15 bg-white/5 shadow-2xl shadow-purple-950/80">
          {book.coverImage ? (
            <img
              src={book.coverImage}
              alt={book.title}
              className="h-full w-full object-cover"
            />
          ) : (
            <div className="flex h-full w-full flex-col items-center justify-center bg-purple-900/40 p-6">
              <Headphones className="h-16 w-16 text-purple-300/80 mb-3" />
              <p className="font-serif text-lg font-bold">{book.title}</p>
            </div>
          )}
        </div>

        {/* Title and Author */}
        <h1 className="mt-6 font-serif text-2xl font-bold text-white line-clamp-2">
          {book.title}
        </h1>
        <p className="mt-1 text-sm text-white/60">{authorsText}</p>
        <p className="mt-1 text-xs text-purple-300/80 font-medium">
          {format.formatLength(book.pageNumber)}
        </p>

        {/* Phase notification banner */}
        {!isOwned && (
          <div className="mt-6 rounded-xl border border-amber-400/30 bg-amber-500/10 p-3 text-xs text-amber-200">
            Preview Mode: You have not purchased this audiobook yet.
          </div>
        )}

        {/* Scrubber / Progress Bar Shell */}
        <div className="mt-8 w-full space-y-1.5">
          <div className="h-1.5 w-full overflow-hidden rounded-full bg-white/20">
            <div className="h-full w-1/4 rounded-full bg-purple-400" />
          </div>
          <div className="flex justify-between text-[11px] text-white/50">
            <span>0:00</span>
            <span>{format.formatLength(book.pageNumber)}</span>
          </div>
        </div>

        {/* Playback Controls */}
        <div className="mt-6 flex items-center justify-center gap-6">
          <button
            type="button"
            className="rounded-full p-2 text-white/70 hover:bg-white/10 hover:text-white transition-colors cursor-pointer"
            title="Skip back 15 seconds"
          >
            <RotateCcw className="h-5 w-5" />
          </button>

          <button
            type="button"
            onClick={() => setIsPlaying(!isPlaying)}
            className="flex h-14 w-14 items-center justify-center rounded-full bg-purple-600 text-white shadow-lg shadow-purple-600/40 hover:bg-purple-500 hover:scale-105 transition-all cursor-pointer"
          >
            {isPlaying ? (
              <Pause className="h-6 w-6" />
            ) : (
              <Play className="h-6 w-6 ml-0.5" />
            )}
          </button>

          <button
            type="button"
            className="rounded-full p-2 text-white/70 hover:bg-white/10 hover:text-white transition-colors cursor-pointer"
            title="Skip forward 15 seconds"
          >
            <RotateCw className="h-5 w-5" />
          </button>
        </div>

        {/* Speed & Volume Tools */}
        <div className="mt-6 flex items-center gap-4 text-xs text-white/60">
          <button
            type="button"
            onClick={() => {
              const speeds = ["0.75x", "1.0x", "1.25x", "1.5x", "2.0x"];
              const next =
                speeds[(speeds.indexOf(playbackSpeed) + 1) % speeds.length];
              setPlaybackSpeed(next);
            }}
            className="rounded-lg border border-white/15 px-2.5 py-1 font-semibold hover:border-white/30 hover:text-white transition-colors cursor-pointer"
          >
            {playbackSpeed}
          </button>

          <div className="flex items-center gap-1.5 text-white/70">
            <Volume2 className="h-4 w-4" />
            <div className="h-1 w-16 rounded-full bg-white/20">
              <div className="h-full w-3/4 rounded-full bg-white/60" />
            </div>
          </div>
        </div>
      </main>

      {/* Footer info */}
      <footer className="px-6 py-4 text-center text-xs text-white/40 border-t border-white/10">
        Audiobook streaming engine and playback position sync will connect to
        backend storage in Phase 5.
      </footer>
    </div>
  );
}
