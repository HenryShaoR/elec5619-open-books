import { createContext } from "react";
import type { BookResponse } from "../api/books";

export interface AudioPlayerState {
  book: BookResponse | null;
  isLoading: boolean;
  isPlaying: boolean;
  isBuffering: boolean;
  currentTime: number;
  duration: number;
  playbackSpeed: number;
  volume: number;
  isMuted: boolean;
  error: string | null;
}

export interface AudioPlayerContextValue extends AudioPlayerState {
  /** Start (or switch to) an audiobook; saves progress of the previous one. */
  playAudiobook: (
    editionId: number | string,
    book?: BookResponse,
  ) => Promise<void>;
  togglePlay: () => void;
  skip: (deltaSeconds: number) => void;
  seek: (seconds: number) => void;
  setPlaybackSpeed: (speed: number) => void;
  setVolume: (volume: number) => void;
  toggleMute: () => void;
  /** Stop playback, save progress and dismiss the pill. */
  close: () => void;
}

export const AudioPlayerContext = createContext<AudioPlayerContextValue | null>(
  null,
);
