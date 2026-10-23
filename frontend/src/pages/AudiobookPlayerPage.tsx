import { useCallback, useEffect, useRef, useState } from "react";
import { Link, useParams } from "react-router-dom";
import {
  ArrowLeft,
  Headphones,
  Play,
  Pause,
  RotateCcw,
  RotateCw,
  Volume2,
  Volume1,
  VolumeX,
  Loader2,
  AlertCircle,
  ShoppingCart,
  Sparkles,
} from "lucide-react";
import { fetchBookById, type BookResponse } from "../api/books";
import {
  checkDigitalBookEntitlement,
  getAudiobookContentUrl,
  getAudiobookProgress,
  saveAudiobookProgress,
} from "../api/digitalBooks";
import { useAuth } from "../hooks/useAuth";
import { useCart } from "../hooks/useCart";
import { Loading } from "../components/Loading";
import { BookFormats } from "../models/BookFormat";
import { getDefaultCartSelection } from "../utils/cart";

function formatTime(seconds: number): string {
  if (isNaN(seconds) || seconds < 0) return "0:00";
  const h = Math.floor(seconds / 3600);
  const m = Math.floor((seconds % 3600) / 60);
  const s = Math.floor(seconds % 60);
  if (h > 0) {
    return `${h}:${m.toString().padStart(2, "0")}:${s.toString().padStart(2, "0")}`;
  }
  return `${m}:${s.toString().padStart(2, "0")}`;
}

const SPEED_OPTIONS = [0.75, 1.0, 1.25, 1.5, 1.75, 2.0];

export default function AudiobookPlayerPage() {
  const { id } = useParams<{ id: string }>();
  const { user } = useAuth();
  const { items, add } = useCart();

  const [book, setBook] = useState<BookResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [isOwned, setIsOwned] = useState(false);
  const [streamUrl, setStreamUrl] = useState<string | null>(null);
  const [loadError, setLoadError] = useState<string | null>(null);

  const [isPlaying, setIsPlaying] = useState(false);
  const [currentTime, setCurrentTime] = useState(0);
  const [duration, setDuration] = useState(0);
  const [isBuffering, setIsBuffering] = useState(false);
  const [playbackSpeed, setPlaybackSpeed] = useState(1.0);
  const [volume, setVolume] = useState(1.0);
  const [isMuted, setIsMuted] = useState(false);
  const [resumeNotice, setResumeNotice] = useState<string | null>(null);

  const audioRef = useRef<HTMLAudioElement | null>(null);
  const initialPositionSeconds = useRef<number | null>(null);
  const lastSavedPosition = useRef<number>(0);
  const saveTimeoutRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  // Sync state to audio element volume and speed
  useEffect(() => {
    if (audioRef.current) {
      audioRef.current.volume = isMuted ? 0 : volume;
      audioRef.current.playbackRate = playbackSpeed;
    }
  }, [volume, isMuted, playbackSpeed]);

  // Initial data load: book metadata, entitlement, stream URL, saved progress
  useEffect(() => {
    if (!id) return;
    let active = true;

    async function loadAudiobook() {
      setLoading(true);
      setLoadError(null);

      try {
        const bookData = await fetchBookById(id!);
        if (!active) return;
        setBook(bookData);

        if (!user) {
          setIsOwned(false);
          return;
        }

        const entitlement = await checkDigitalBookEntitlement(bookData.id);
        if (!active) return;
        setIsOwned(entitlement.owned);

        if (entitlement.owned) {
          // Parallel fetch of content URL and saved progress
          const [url, progress] = await Promise.all([
            getAudiobookContentUrl(bookData.id),
            getAudiobookProgress(bookData.id).catch(() => ({
              location: null,
              lastReadAt: null,
            })),
          ]);

          if (!active) return;
          setStreamUrl(url);

          if (progress.location) {
            const savedSeconds = parseFloat(progress.location);
            if (!isNaN(savedSeconds) && savedSeconds > 0) {
              initialPositionSeconds.current = savedSeconds;
              setCurrentTime(savedSeconds);
              setResumeNotice(`Resuming from ${formatTime(savedSeconds)}`);
              setTimeout(() => {
                if (active) setResumeNotice(null);
              }, 4000);
            }
          }
        }
      } catch (err) {
        if (active) {
          setLoadError(
            err instanceof Error ? err.message : "Failed to load audiobook.",
          );
        }
      } finally {
        if (active) setLoading(false);
      }
    }

    void loadAudiobook();

    return () => {
      active = false;
    };
  }, [id, user]);

  // Progress saver helper
  const persistProgress = useCallback(
    (seconds: number) => {
      if (!id || !isOwned || seconds <= 0) return;
      if (Math.abs(seconds - lastSavedPosition.current) < 2) return;
      lastSavedPosition.current = seconds;
      void saveAudiobookProgress(id, seconds).catch(console.error);
    },
    [id, isOwned],
  );

  // Save progress on unmount or tab close
  useEffect(() => {
    const audioElement = audioRef.current;
    return () => {
      if (audioElement && isOwned && id) {
        const pos = audioElement.currentTime;
        if (pos > 0) {
          void saveAudiobookProgress(id, pos).catch(console.error);
        }
      }
    };
  }, [id, isOwned]);

  // Audio event handlers
  const handleLoadedMetadata = () => {
    if (!audioRef.current) return;
    const audioDur = audioRef.current.duration;
    if (!isNaN(audioDur) && audioDur > 0) {
      setDuration(audioDur);
    }
    if (initialPositionSeconds.current != null) {
      audioRef.current.currentTime = initialPositionSeconds.current;
      initialPositionSeconds.current = null;
    }
  };

  const handleTimeUpdate = () => {
    if (!audioRef.current) return;
    const current = audioRef.current.currentTime;
    setCurrentTime(current);

    // Debounced automatic progress sync every 10 seconds of playback
    if (!saveTimeoutRef.current && isPlaying) {
      saveTimeoutRef.current = setTimeout(() => {
        saveTimeoutRef.current = null;
        if (audioRef.current) {
          persistProgress(audioRef.current.currentTime);
        }
      }, 10000);
    }
  };

  const togglePlay = () => {
    if (!audioRef.current || !streamUrl) return;
    if (isPlaying) {
      audioRef.current.pause();
      persistProgress(audioRef.current.currentTime);
    } else {
      audioRef.current.play().catch((err) => {
        console.error("Playback failed:", err);
      });
    }
  };

  const skipTime = (delta: number) => {
    if (!audioRef.current) return;
    const target = Math.max(
      0,
      Math.min(duration || Infinity, audioRef.current.currentTime + delta),
    );
    audioRef.current.currentTime = target;
    setCurrentTime(target);
    persistProgress(target);
  };

  const handleSeek = (newTime: number) => {
    if (!audioRef.current) return;
    audioRef.current.currentTime = newTime;
    setCurrentTime(newTime);
  };

  const cycleSpeed = () => {
    const currentIndex = SPEED_OPTIONS.indexOf(playbackSpeed);
    const nextSpeed = SPEED_OPTIONS[(currentIndex + 1) % SPEED_OPTIONS.length];
    setPlaybackSpeed(nextSpeed);
    if (audioRef.current) {
      audioRef.current.playbackRate = nextSpeed;
    }
  };

  // Keyboard shortcut controls
  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      const activeTag = (document.activeElement?.tagName || "").toLowerCase();
      if (activeTag === "input" || activeTag === "textarea") return;

      if (e.code === "Space") {
        e.preventDefault();
        togglePlay();
      } else if (e.code === "ArrowLeft") {
        e.preventDefault();
        skipTime(-15);
      } else if (e.code === "ArrowRight") {
        e.preventDefault();
        skipTime(15);
      } else if (e.code === "ArrowUp") {
        e.preventDefault();
        setVolume((v) => Math.min(1, Math.round((v + 0.1) * 10) / 10));
        setIsMuted(false);
      } else if (e.code === "ArrowDown") {
        e.preventDefault();
        setVolume((v) => Math.max(0, Math.round((v - 0.1) * 10) / 10));
      } else if (e.key === "m" || e.key === "M") {
        e.preventDefault();
        setIsMuted((m) => !m);
      }
    };

    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  });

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

  const effectiveDuration =
    duration > 0 ? duration : book.pageNumber ? book.pageNumber * 60 : 0;

  const progressPercent =
    effectiveDuration > 0
      ? Math.min(100, (currentTime / effectiveDuration) * 100)
      : 0;

  const inCart = items.some((item) => String(item.bookId) === String(book.id));

  return (
    <div className="relative flex min-h-screen flex-col justify-between overflow-hidden bg-gradient-to-b from-purple-950 via-slate-950 to-black text-white selection:bg-purple-500 selection:text-white">
      {/* Hidden HTML5 Audio Element */}
      {streamUrl && (
        <audio
          ref={audioRef}
          src={streamUrl}
          preload="metadata"
          onLoadedMetadata={handleLoadedMetadata}
          onTimeUpdate={handleTimeUpdate}
          onPlay={() => setIsPlaying(true)}
          onPause={() => {
            setIsPlaying(false);
            if (audioRef.current) persistProgress(audioRef.current.currentTime);
          }}
          onEnded={() => {
            setIsPlaying(false);
            if (audioRef.current) persistProgress(audioRef.current.currentTime);
          }}
          onWaiting={() => setIsBuffering(true)}
          onCanPlay={() => setIsBuffering(false)}
          onError={() => {
            setLoadError(
              "Audio playback stream could not be loaded. Please refresh to renew the secure link.",
            );
          }}
        />
      )}

      {/* Decorative ambient background glows */}
      <div className="pointer-events-none absolute -top-40 left-1/2 -z-10 h-96 w-96 -translate-x-1/2 rounded-full bg-purple-600/20 blur-[120px]" />
      <div className="pointer-events-none absolute -bottom-40 right-10 -z-10 h-96 w-96 rounded-full bg-indigo-600/15 blur-[140px]" />

      {/* Top Navigation Bar */}
      <header className="flex items-center justify-between border-b border-white/10 px-6 py-4 backdrop-blur-md">
        <Link
          to={`/gallery/view/${book.id}`}
          className="inline-flex items-center gap-2 text-sm font-semibold text-white/80 transition-colors hover:text-white"
        >
          <ArrowLeft className="h-4 w-4" />
          <span>Back to Book Details</span>
        </Link>
        <div className="flex items-center gap-3">
          {resumeNotice && (
            <span className="chip flex items-center gap-1.5 border border-purple-400/30 bg-purple-500/20 text-xs text-purple-200">
              <Sparkles className="h-3 w-3 text-purple-300" />
              {resumeNotice}
            </span>
          )}
          <span className="chip border border-purple-400/30 bg-purple-500/20 text-xs tracking-wider uppercase text-purple-200">
            Audiobook Player
          </span>
        </div>
      </header>

      {/* Main Center Player Section */}
      <main className="mx-auto flex w-full max-w-lg flex-1 flex-col items-center justify-center px-6 py-8 text-center">
        {/* Album Artwork with Ambient Shadow & Rotation Glow */}
        <div className="relative group aspect-square w-64 max-w-full overflow-hidden rounded-3xl border border-white/15 bg-white/5 shadow-2xl shadow-purple-950/90 transition-transform duration-500">
          {book.coverImage ? (
            <img
              src={book.coverImage}
              alt={book.title}
              className={`h-full w-full object-cover transition-transform duration-700 ${
                isPlaying ? "scale-105" : "scale-100"
              }`}
            />
          ) : (
            <div className="flex h-full w-full flex-col items-center justify-center bg-purple-900/40 p-6">
              <Headphones className="mb-3 h-16 w-16 text-purple-300/80" />
              <p className="font-serif text-lg font-bold">{book.title}</p>
            </div>
          )}

          {/* Equalizer Visualizer Overlay when Playing */}
          {isPlaying && (
            <div className="pointer-events-none absolute bottom-3 right-3 flex items-end gap-1 rounded-xl bg-black/60 px-2.5 py-1.5 backdrop-blur-md">
              <div className="h-3 w-1 animate-pulse rounded-full bg-purple-400" />
              <div className="h-5 w-1 animate-pulse rounded-full bg-purple-300 delay-100" />
              <div className="h-4 w-1 animate-pulse rounded-full bg-purple-400 delay-200" />
              <div className="h-2 w-1 animate-pulse rounded-full bg-purple-200 delay-300" />
            </div>
          )}
        </div>

        {/* Title and Author Metadata */}
        <h1 className="mt-6 font-serif text-2xl font-bold text-white line-clamp-2">
          {book.title}
        </h1>
        <p className="mt-1 text-sm text-white/60">{authorsText}</p>
        <p className="mt-1 text-xs font-medium text-purple-300/80">
          {format.formatLength(book.pageNumber)}
        </p>

        {/* Preview / Entitlement Warning & CTA */}
        {!isOwned ? (
          <div className="mt-6 w-full rounded-2xl border border-amber-400/30 bg-amber-500/10 p-5 text-center text-amber-200 backdrop-blur-sm">
            <div className="flex items-center justify-center gap-2 font-semibold">
              <AlertCircle className="h-4 w-4" />
              <span>Preview Mode</span>
            </div>
            <p className="mt-1 text-xs text-amber-200/80">
              You do not own this audiobook yet. Purchase this digital title to
              unlock the full listening experience.
            </p>
            <div className="mt-4 flex justify-center gap-3">
              {inCart ? (
                <Link
                  to="/cart"
                  className="btn btn-primary px-4 py-2 text-xs font-semibold"
                >
                  <ShoppingCart className="mr-1.5 h-3.5 w-3.5" />
                  View in Cart
                </Link>
              ) : (
                <button
                  type="button"
                  onClick={() => {
                    const selection = getDefaultCartSelection(book);
                    if (selection) {
                      add(String(book.id), selection);
                    }
                  }}
                  className="btn btn-primary px-4 py-2 text-xs font-semibold cursor-pointer"
                >
                  <ShoppingCart className="mr-1.5 h-3.5 w-3.5" />
                  Add to Cart · {book.price ? `$${book.price}` : "Buy"}
                </button>
              )}
            </div>
          </div>
        ) : loadError ? (
          <div className="mt-6 w-full rounded-2xl border border-red-400/30 bg-red-500/10 p-4 text-xs text-red-200">
            <p className="font-semibold">{loadError}</p>
            <button
              type="button"
              onClick={() => window.location.reload()}
              className="mt-3 rounded-lg border border-red-300/30 bg-red-500/20 px-3 py-1.5 font-semibold text-white transition hover:bg-red-500/30"
            >
              Retry Streaming Link
            </button>
          </div>
        ) : (
          <>
            {/* Interactive Progress Bar / Scrubber */}
            <div className="mt-8 w-full space-y-2">
              <div className="relative group flex items-center">
                <input
                  type="range"
                  min="0"
                  max={effectiveDuration || 100}
                  step="0.5"
                  value={currentTime}
                  onChange={(e) => handleSeek(parseFloat(e.target.value))}
                  onMouseUp={() => persistProgress(currentTime)}
                  onTouchEnd={() => persistProgress(currentTime)}
                  className="h-2 w-full cursor-pointer appearance-none rounded-full bg-white/20 accent-purple-400 transition hover:bg-white/30"
                  style={{
                    background: `linear-gradient(to right, rgb(192 132 252) 0%, rgb(168 85 247) ${progressPercent}%, rgba(255, 255, 255, 0.2) ${progressPercent}%, rgba(255, 255, 255, 0.2) 100%)`,
                  }}
                  aria-label="Audio scrubber"
                />
              </div>

              <div className="flex justify-between text-xs tabular-nums text-white/50">
                <span>{formatTime(currentTime)}</span>
                <span>
                  {effectiveDuration > 0
                    ? `-${formatTime(Math.max(0, effectiveDuration - currentTime))}`
                    : "—:—"}
                </span>
              </div>
            </div>

            {/* Playback Controls Toolbar */}
            <div className="mt-6 flex items-center justify-center gap-7">
              {/* Skip Back 15s */}
              <button
                type="button"
                onClick={() => skipTime(-15)}
                className="rounded-full p-2.5 text-white/70 transition-all hover:bg-white/10 hover:text-white active:scale-95 cursor-pointer"
                title="Skip backward 15 seconds (Left Arrow)"
                aria-label="Skip backward 15 seconds"
              >
                <RotateCcw className="h-6 w-6" />
              </button>

              {/* Main Play / Pause Button with Glow & Buffering Spinner */}
              <button
                type="button"
                onClick={togglePlay}
                disabled={!streamUrl}
                className="relative flex h-16 w-16 items-center justify-center rounded-full bg-gradient-to-tr from-purple-600 to-indigo-500 text-white shadow-xl shadow-purple-600/50 transition-all hover:scale-105 hover:from-purple-500 hover:to-indigo-400 active:scale-95 cursor-pointer disabled:opacity-50"
                title={isPlaying ? "Pause (Spacebar)" : "Play (Spacebar)"}
                aria-label={isPlaying ? "Pause" : "Play"}
              >
                {isBuffering ? (
                  <Loader2 className="h-7 w-7 animate-spin" />
                ) : isPlaying ? (
                  <Pause className="h-7 w-7" />
                ) : (
                  <Play className="ml-1 h-7 w-7" />
                )}
              </button>

              {/* Skip Forward 15s */}
              <button
                type="button"
                onClick={() => skipTime(15)}
                className="rounded-full p-2.5 text-white/70 transition-all hover:bg-white/10 hover:text-white active:scale-95 cursor-pointer"
                title="Skip forward 15 seconds (Right Arrow)"
                aria-label="Skip forward 15 seconds"
              >
                <RotateCw className="h-6 w-6" />
              </button>
            </div>

            {/* Secondary Toolbar: Playback Speed & Volume Slider */}
            <div className="mt-8 flex w-full max-w-sm items-center justify-between gap-6 rounded-2xl border border-white/10 bg-white/5 px-5 py-3 text-xs backdrop-blur-md">
              {/* Speed Selector Button */}
              <button
                type="button"
                onClick={cycleSpeed}
                className="rounded-lg border border-purple-400/30 bg-purple-500/15 px-3 py-1 font-bold text-purple-200 transition-colors hover:border-purple-400/50 hover:bg-purple-500/25 hover:text-white cursor-pointer"
                title="Cycle playback speed"
              >
                {playbackSpeed.toFixed(2).replace(/\.00$/, "")}x
              </button>

              {/* Volume Slider and Mute Toggle */}
              <div className="flex items-center gap-2.5 text-white/80">
                <button
                  type="button"
                  onClick={() => setIsMuted((m) => !m)}
                  className="rounded-md p-1 hover:text-white cursor-pointer"
                  title={isMuted ? "Unmute (M)" : "Mute (M)"}
                  aria-label={isMuted ? "Unmute" : "Mute"}
                >
                  {isMuted || volume === 0 ? (
                    <VolumeX className="h-4 w-4 text-red-400" />
                  ) : volume < 0.5 ? (
                    <Volume1 className="h-4 w-4" />
                  ) : (
                    <Volume2 className="h-4 w-4" />
                  )}
                </button>
                <input
                  type="range"
                  min="0"
                  max="1"
                  step="0.05"
                  value={isMuted ? 0 : volume}
                  onChange={(e) => {
                    const nextVol = parseFloat(e.target.value);
                    setVolume(nextVol);
                    setIsMuted(nextVol === 0);
                  }}
                  className="h-1.5 w-20 cursor-pointer appearance-none rounded-full bg-white/20 accent-purple-400 hover:bg-white/30"
                  aria-label="Volume control"
                />
              </div>
            </div>
          </>
        )}
      </main>

      {/* Footer Instructions / Keyboard shortcuts hint */}
      <footer className="border-t border-white/10 px-6 py-4 text-center text-xs text-white/40">
        <span className="hidden sm:inline">
          Keyboard controls:{" "}
          <kbd className="font-mono text-white/60">Space</kbd> Play/Pause ·{" "}
          <kbd className="font-mono text-white/60">←</kbd> /{" "}
          <kbd className="font-mono text-white/60">→</kbd> ±15s ·{" "}
          <kbd className="font-mono text-white/60">↑</kbd> /{" "}
          <kbd className="font-mono text-white/60">↓</kbd> Volume ·{" "}
          <kbd className="font-mono text-white/60">M</kbd> Mute
        </span>
        <span className="sm:hidden">
          Listening position automatically synchronizes to your account.
        </span>
      </footer>
    </div>
  );
}
