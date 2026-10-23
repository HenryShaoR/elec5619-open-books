import { useEffect, useRef, useState } from "react";
import { Link } from "react-router-dom";
import {
  AlertCircle,
  Headphones,
  Loader2,
  Pause,
  Play,
  RotateCcw,
  RotateCw,
  Volume1,
  Volume2,
  VolumeX,
  X,
  SlidersHorizontal,
  ChevronRight,
  ChevronLeft,
} from "lucide-react";
import { useAudioPlayer } from "../hooks/useAudioPlayer";
import DropDownList, { type DropDownOption } from "./DropDownList";

const SPEED_OPTIONS: DropDownOption[] = [
  { value: "0.75", label: "0.75x" },
  { value: "1", label: "1.0x" },
  { value: "1.25", label: "1.25x" },
  { value: "1.5", label: "1.5x" },
  { value: "1.75", label: "1.75x" },
  { value: "2", label: "2.0x" },
];

function formatTime(seconds: number): string {
  if (isNaN(seconds) || seconds < 0) return "0:00";
  const h = Math.floor(seconds / 3600);
  const m = Math.floor((seconds % 3600) / 60);
  const s = Math.floor(seconds % 60);
  return h > 0
    ? `${h}:${String(m).padStart(2, "0")}:${String(s).padStart(2, "0")}`
    : `${m}:${String(s).padStart(2, "0")}`;
}

export function AudioPlayerPill() {
  const {
    book,
    isLoading,
    isPlaying,
    isBuffering,
    currentTime,
    duration,
    playbackSpeed,
    volume,
    isMuted,
    error,
    togglePlay,
    skip,
    seek,
    setPlaybackSpeed,
    setVolume,
    toggleMute,
    close,
  } = useAudioPlayer();

  const [isCollapsed, setIsCollapsed] = useState(false);
  const [settingsOpen, setSettingsOpen] = useState(false);
  const settingsBtnRef = useRef<HTMLButtonElement>(null);
  const popoverRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!settingsOpen) return;
    const onDown = (e: MouseEvent) => {
      const target = e.target as Node;
      if (
        !popoverRef.current?.contains(target) &&
        !settingsBtnRef.current?.contains(target)
      ) {
        setSettingsOpen(false);
      }
    };
    document.addEventListener("mousedown", onDown);
    return () => document.removeEventListener("mousedown", onDown);
  }, [settingsOpen]);

  if (!book && !isLoading && !error) return null;

  const effectiveDuration =
    duration > 0 ? duration : book?.pageNumber ? book.pageNumber * 60 : 0;
  const progress =
    effectiveDuration > 0
      ? Math.min(100, (currentTime / effectiveDuration) * 100)
      : 0;
  const authors = book?.authors?.join(", ");
  const currentVolume = isMuted ? 0 : volume;
  const volumePercent = Math.min(100, Math.max(0, currentVolume * 100));
  const VolumeIcon =
    isMuted || volume === 0 ? VolumeX : volume < 0.5 ? Volume1 : Volume2;

  const iconBtn =
    "flex h-8 w-8 shrink-0 cursor-pointer items-center justify-center rounded-full text-white/75 transition hover:bg-white/10 hover:text-white active:scale-95";

  return (
    <div
      role="region"
      aria-label="Audiobook player"
      className={`pointer-events-none fixed bottom-4 z-40 flex flex-col transition-all duration-300 ${
        isCollapsed
          ? "left-4 sm:left-6 items-start"
          : "inset-x-0 items-center px-3 sm:bottom-6"
      }`}
    >
      {/* Collapsed Minimized State */}
      {isCollapsed ? (
        <div className="pointer-events-auto flex items-center gap-2 rounded-full border border-black/20 bg-black/10 py-1.5 pr-2 pl-1.5 shadow-2xl backdrop-blur-sm transition-all duration-300 hover:scale-105">
          {/* Expand Button */}
          <button
            type="button"
            onClick={() => setIsCollapsed(false)}
            className={iconBtn}
            aria-label="Expand player"
            title="Expand"
          >
            <ChevronRight className="h-4 w-4 text-black/80" />
          </button>
          {/* Expand Button */}
          <button
            type="button"
            onClick={() => setIsCollapsed(false)}
            className={iconBtn}
            aria-label="Expand player"
            title="Expand"
          >
            <X className="h-4 w-4 text-black/80" />
          </button>
        </div>
      ) : (
        /* Expanded Full Pill State */
        <div className="relative w-[80%] transition-all duration-300">
          {/* Settings Popover un-nested as sibling outside backdrop-blur-xl container */}
          {settingsOpen && book && !error && (
            <div
              ref={popoverRef}
              className="pointer-events-auto absolute right-12 bottom-full mb-3 w-64 rounded-2xl border border-white/20 bg-white/25 text-black p-4 shadow-2xl backdrop-blur-sm"
            >
              <div className="space-y-4">
                {/* Volume Slider */}
                <div>
                  <div className="flex items-center gap-2.5">
                    <button
                      type="button"
                      onClick={toggleMute}
                      className="cursor-pointer transition hover:text-purple-600"
                      aria-label={isMuted ? "Unmute" : "Mute"}
                    >
                      <VolumeIcon className="h-4 w-4" />
                    </button>
                    <input
                      type="range"
                      min="0"
                      max="1"
                      step="0.01"
                      value={currentVolume}
                      onChange={(e) => setVolume(parseFloat(e.target.value))}
                      className="h-2 w-full cursor-pointer appearance-none rounded-full accent-purple-500 focus:outline-none"
                      style={{
                        background: `linear-gradient(to right, rgb(168 85 247) 0%, rgb(192 132 252) ${volumePercent}%, rgba(255, 255, 255, 0.4) ${volumePercent}%, rgba(255, 255, 255, 0.4) 100%)`,
                      }}
                      aria-label="Volume"
                    />
                  </div>
                </div>

                {/* Speed Control with DropDownList */}
                <div className="flex items-center justify-between gap-3 border-t border-black/10 pt-3">
                  <span className="text-xs font-medium text-black/80">
                    Playback Speed
                  </span>
                  <DropDownList
                    options={SPEED_OPTIONS}
                    value={String(playbackSpeed)}
                    setValue={(val) => setPlaybackSpeed(parseFloat(val))}
                    className="bg-white/30 border-black/10 py-1 pr-8 pl-3 text-black font-semibold shadow-xs hover:border-purple-400"
                  />
                </div>
              </div>
            </div>
          )}

          {/* Main Pill */}
          <div className="pointer-events-auto group relative w-full overflow-visible rounded-full bg-white/20 py-2.5 pr-2.5 pl-2.5 shadow-2xl shadow-black/50 backdrop-blur-sm">
            {/* Seekable progress bar along the bottom edge of the pill */}
            {book && !error && (
              <div className="absolute inset-x-8 bottom-0 flex h-3 items-center">
                <input
                  type="range"
                  min="0"
                  max={effectiveDuration || 100}
                  step="0.5"
                  value={currentTime}
                  onChange={(e) => seek(parseFloat(e.target.value))}
                  aria-label="Seek track position"
                  className="h-1 w-full cursor-pointer appearance-none rounded-full transition-all group-hover:h-1.5 focus:h-1.5 focus:outline-none accent-purple-400"
                  style={{
                    background: `linear-gradient(to right, rgb(192 132 252) 0%, rgb(168 85 247) ${progress}%, rgba(255, 255, 255, 0.2) ${progress}%, rgba(255, 255, 255, 0.2) 100%)`,
                  }}
                />
              </div>
            )}

            <div className="flex items-center gap-2">
              {/* Cover + title (links to the book) */}
              <Link
                to={book ? `/gallery/view/${book.id}` : "#"}
                className="flex min-w-0 flex-1 items-center gap-2.5 rounded-full pr-1 outline-offset-2"
                aria-label={book ? `Open ${book.title}` : "Audiobook"}
              >
                <span
                  className={`relative h-10 w-10 shrink-0 overflow-hidden rounded-full border border-white/20 bg-purple-900/60 ${
                    isPlaying ? "animate-[spin_12s_linear_infinite]" : ""
                  }`}
                >
                  {book?.coverImage ? (
                    <img
                      src={book.coverImage}
                      alt=""
                      className="h-full w-full object-cover"
                    />
                  ) : (
                    <Headphones className="m-2.5 h-5 w-5 text-purple-200" />
                  )}
                </span>
                <span className="min-w-0 text-left">
                  {error ? (
                    <span className="flex items-center gap-1.5 text-xs font-semibold text-red-300">
                      <AlertCircle className="h-3.5 w-3.5 shrink-0" />
                      <span className="line-clamp-2">{error}</span>
                    </span>
                  ) : (
                    <>
                      <span className="block truncate text-sm leading-tight font-semibold">
                        {book?.title ?? "Loading audiobook…"}
                      </span>
                      <span className="block truncate text-[11px] leading-tight text-black/55 tabular-nums">
                        {book
                          ? `${formatTime(currentTime)} / ${
                              effectiveDuration > 0
                                ? formatTime(effectiveDuration)
                                : "—:—"
                            }${authors ? ` · ${authors}` : ""}`
                          : "Preparing stream"}
                      </span>
                    </>
                  )}
                </span>
              </Link>

              {book && !error && (
                <>
                  <button
                    type="button"
                    onClick={() => skip(-15)}
                    className={`${iconBtn} hidden sm:flex`}
                    aria-label="Skip backward 15 seconds"
                    title="Back 15s"
                  >
                    <RotateCcw className="h-4.5 w-4.5 text-black/80" />
                  </button>

                  <button
                    type="button"
                    onClick={togglePlay}
                    className="flex h-10 w-10 shrink-0 cursor-pointer items-center justify-center rounded-full text-white/90 bg-gradient-to-tr from-purple-600 to-indigo-500 shadow-lg shadow-purple-600/40 transition hover:scale-105 active:scale-95"
                    aria-label={isPlaying ? "Pause" : "Play"}
                  >
                    {isBuffering ? (
                      <Loader2 className="h-5 w-5 animate-spin" />
                    ) : isPlaying ? (
                      <Pause className="h-5 w-5" />
                    ) : (
                      <Play className="ml-0.5 h-5 w-5" />
                    )}
                  </button>

                  <button
                    type="button"
                    onClick={() => skip(15)}
                    className={`${iconBtn} hidden sm:flex`}
                    aria-label="Skip forward 15 seconds"
                    title="Forward 15s"
                  >
                    <RotateCw className="h-4.5 w-4.5 text-black/80" />
                  </button>

                  {/* Speed & Volume popover toggle button */}
                  <button
                    ref={settingsBtnRef}
                    type="button"
                    onClick={() => setSettingsOpen((o) => !o)}
                    className={iconBtn}
                    aria-label="Playback settings"
                    aria-expanded={settingsOpen}
                  >
                    <SlidersHorizontal className="h-4 w-4 text-black/80" />
                  </button>
                </>
              )}

              {isLoading && !book && (
                <Loader2 className="h-5 w-5 shrink-0 animate-spin text-black/80" />
              )}

              {/* Minimize/Collapse button */}
              <button
                type="button"
                onClick={() => {
                  setSettingsOpen(false);
                  setIsCollapsed(true);
                }}
                className={iconBtn}
                aria-label="Minimize player"
                title="Minimize"
              >
                <ChevronLeft className="h-4 w-4 text-black/80" />
              </button>

              {/* Close button */}
              <button
                type="button"
                onClick={close}
                className={iconBtn}
                aria-label="Close player"
                title="Close"
              >
                <X className="h-4 w-4 text-black/80" />
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
