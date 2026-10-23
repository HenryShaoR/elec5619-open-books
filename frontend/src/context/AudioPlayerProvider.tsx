import {
  useCallback,
  useEffect,
  useMemo,
  useRef,
  useState,
  type ReactNode,
} from "react";
import { fetchBookById, type BookResponse } from "../api/books";
import {
  getAudiobookContentUrl,
  getAudiobookProgress,
  saveAudiobookProgress,
} from "../api/digitalBooks";
import {
  AudioPlayerContext,
  type AudioPlayerContextValue,
} from "./audioPlayerContext";
import { useAuth } from "../hooks/useAuth";

const PROGRESS_SAVE_INTERVAL_MS = 10000;

export function AudioPlayerProvider({ children }: { children: ReactNode }) {
  const { user } = useAuth();
  const [book, setBook] = useState<BookResponse | null>(null);
  const [streamUrl, setStreamUrl] = useState<string | null>(null);
  const [isLoading, setIsLoading] = useState(false);
  const [isPlaying, setIsPlaying] = useState(false);
  const [isBuffering, setIsBuffering] = useState(false);
  const [currentTime, setCurrentTime] = useState(0);
  const [duration, setDuration] = useState(0);
  const [playbackSpeed, setPlaybackSpeedState] = useState(1);
  const [volume, setVolumeState] = useState(1);
  const [isMuted, setIsMuted] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const audioRef = useRef<HTMLAudioElement | null>(null);
  const bookIdRef = useRef<string | null>(null);
  const initialPosition = useRef<number | null>(null);
  const lastSaved = useRef(0);
  const requestToken = useRef(0);

  const saveProgress = useCallback((seconds?: number) => {
    const id = bookIdRef.current;
    const pos = seconds ?? audioRef.current?.currentTime ?? 0;
    if (!id || pos <= 0 || Math.abs(pos - lastSaved.current) < 2) return;
    lastSaved.current = pos;
    void saveAudiobookProgress(id, pos).catch(console.error);
  }, []);

  useEffect(() => {
    if (audioRef.current) {
      audioRef.current.volume = isMuted ? 0 : volume;
      audioRef.current.playbackRate = playbackSpeed;
    }
  }, [volume, isMuted, playbackSpeed, streamUrl]);

  // Periodic progress sync while playing.
  useEffect(() => {
    if (!isPlaying) return;
    const timer = setInterval(() => saveProgress(), PROGRESS_SAVE_INTERVAL_MS);
    return () => clearInterval(timer);
  }, [isPlaying, saveProgress]);

  // Best-effort save when the tab closes.
  useEffect(() => {
    const onUnload = () => saveProgress();
    window.addEventListener("beforeunload", onUnload);
    return () => window.removeEventListener("beforeunload", onUnload);
  }, [saveProgress]);

  const resetState = useCallback(() => {
    setBook(null);
    setStreamUrl(null);
    setIsLoading(false);
    setIsPlaying(false);
    setIsBuffering(false);
    setCurrentTime(0);
    setDuration(0);
    setError(null);
    bookIdRef.current = null;
    initialPosition.current = null;
    lastSaved.current = 0;
  }, []);

  const close = useCallback(() => {
    requestToken.current += 1;
    audioRef.current?.pause();
    saveProgress();
    resetState();
  }, [resetState, saveProgress]);

  // Stop playback and reset player whenever user logs out or account changes
  const prevUserRef = useRef(user);
  useEffect(() => {
    if (prevUserRef.current && (!user || user.id !== prevUserRef.current.id)) {
      close();
    }
    prevUserRef.current = user;
  }, [user, close]);

  const playAudiobook = useCallback<AudioPlayerContextValue["playAudiobook"]>(
    async (editionId, bookData) => {
      const id = String(editionId);

      // Same book already loaded: just make sure it is playing.
      if (bookIdRef.current === id && streamUrl) {
        void audioRef.current?.play().catch(console.error);
        return;
      }

      // Switching books: persist the previous one first.
      audioRef.current?.pause();
      saveProgress();

      const token = ++requestToken.current;
      resetState();
      bookIdRef.current = id;
      setIsLoading(true);

      try {
        const [bookInfo, url, progress] = await Promise.all([
          bookData ? Promise.resolve(bookData) : fetchBookById(id),
          getAudiobookContentUrl(id),
          getAudiobookProgress(id).catch(() => ({
            location: null,
            lastReadAt: null,
          })),
        ]);
        if (token !== requestToken.current) return;

        const saved = progress.location ? parseFloat(progress.location) : NaN;
        if (!isNaN(saved) && saved > 0) {
          initialPosition.current = saved;
          lastSaved.current = saved;
          setCurrentTime(saved);
        }
        setBook(bookInfo);
        setStreamUrl(url);
      } catch (err) {
        if (token !== requestToken.current) return;
        setError(
          err instanceof Error ? err.message : "Failed to load audiobook.",
        );
      } finally {
        if (token === requestToken.current) setIsLoading(false);
      }
    },
    [resetState, saveProgress, streamUrl],
  );

  const togglePlay = useCallback(() => {
    const audio = audioRef.current;
    if (!audio) return;
    if (audio.paused) {
      void audio.play().catch(console.error);
    } else {
      audio.pause();
    }
  }, []);

  const seek = useCallback((seconds: number) => {
    if (!audioRef.current) return;
    audioRef.current.currentTime = seconds;
    setCurrentTime(seconds);
  }, []);

  const skip = useCallback(
    (delta: number) => {
      const audio = audioRef.current;
      if (!audio) return;
      const max = audio.duration || Infinity;
      const target = Math.max(0, Math.min(max, audio.currentTime + delta));
      seek(target);
      saveProgress(target);
    },
    [saveProgress, seek],
  );

  const setPlaybackSpeed = useCallback((speed: number) => {
    setPlaybackSpeedState(speed);
  }, []);

  const setVolume = useCallback((v: number) => {
    setVolumeState(v);
    setIsMuted(v === 0);
  }, []);

  const toggleMute = useCallback(() => setIsMuted((m) => !m), []);

  const value = useMemo<AudioPlayerContextValue>(
    () => ({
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
      playAudiobook,
      togglePlay,
      skip,
      seek,
      setPlaybackSpeed,
      setVolume,
      toggleMute,
      close,
    }),
    [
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
      playAudiobook,
      togglePlay,
      skip,
      seek,
      setPlaybackSpeed,
      setVolume,
      toggleMute,
      close,
    ],
  );

  return (
    <AudioPlayerContext.Provider value={value}>
      {children}
      {streamUrl && (
        <audio
          ref={audioRef}
          src={streamUrl}
          autoPlay
          preload="metadata"
          onLoadedMetadata={(e) => {
            const audio = e.currentTarget;
            if (!isNaN(audio.duration) && audio.duration > 0) {
              setDuration(audio.duration);
            }
            if (initialPosition.current != null) {
              audio.currentTime = initialPosition.current;
              initialPosition.current = null;
            }
          }}
          onTimeUpdate={(e) => setCurrentTime(e.currentTarget.currentTime)}
          onPlay={() => setIsPlaying(true)}
          onPause={() => {
            setIsPlaying(false);
            saveProgress();
          }}
          onEnded={() => {
            setIsPlaying(false);
            saveProgress();
          }}
          onWaiting={() => setIsBuffering(true)}
          onCanPlay={() => setIsBuffering(false)}
          onError={() =>
            setError(
              "Audio stream could not be loaded. Please try Listen again to renew the secure link.",
            )
          }
        />
      )}
    </AudioPlayerContext.Provider>
  );
}
