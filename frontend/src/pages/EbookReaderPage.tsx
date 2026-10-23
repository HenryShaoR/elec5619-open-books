import { useCallback, useEffect, useRef, useState } from "react";
import { Link, Navigate, useLocation, useParams } from "react-router-dom";
import ePub, {
  Book,
  Rendition,
  type NavItem,
  type Location,
  type Contents,
} from "epubjs";
import {
  ArrowLeft,
  ChevronLeft,
  ChevronRight,
  Menu,
  X,
  Type,
  Sun,
  Moon,
  BookOpen,
  AlertTriangle,
  RotateCcw,
} from "lucide-react";
import { fetchBookById, type BookResponse } from "../api/books";
import {
  fetchEbookContent,
  getEbookProgress,
  saveEbookProgress,
} from "../api/digitalBooks.ts";
import { ApiError } from "../api/auth";
import { useAuth } from "../hooks/useAuth";

type ThemeMode = "light" | "sepia" | "dark";

const THEME_STYLES: Record<
  ThemeMode,
  {
    pageBg: string;
    readerBg: string;
    textColor: string;
    toolbarBg: string;
    border: string;
    buttonHover: string;
    chipBg: string;
  }
> = {
  light: {
    pageBg: "bg-paper-50",
    readerBg: "#ffffff",
    textColor: "#18181b",
    toolbarBg:
      "bg-white/95 backdrop-blur-md text-openbook-900 border-openbook-line",
    border: "border-openbook-line",
    buttonHover: "hover:bg-paper-100",
    chipBg: "bg-paper-100 text-openbook-800",
  },
  sepia: {
    pageBg: "bg-[#f4ebd0]",
    readerBg: "#fbf0d9",
    textColor: "#433422",
    toolbarBg:
      "bg-[#f4ebd0]/95 backdrop-blur-md text-[#433422] border-[#e6d0a7]",
    border: "border-[#e6d0a7]",
    buttonHover: "hover:bg-[#ebd9b2]",
    chipBg: "bg-[#ebd9b2] text-[#433422]",
  },
  dark: {
    pageBg: "bg-zinc-950",
    readerBg: "#18181b",
    textColor: "#e4e4e7",
    toolbarBg: "bg-zinc-900/95 backdrop-blur-md text-zinc-100 border-zinc-800",
    border: "border-zinc-800",
    buttonHover: "hover:bg-zinc-800",
    chipBg: "bg-zinc-800 text-zinc-200",
  },
};

const THROTTLE_SYNC_MS = 2 * 60 * 1000; // 2 minutes

export default function EbookReaderPage() {
  const { id } = useParams<{ id: string }>();
  const editionId = id ? parseInt(id, 10) : NaN;
  const location = useLocation();
  const { user } = useAuth();

  const [bookMeta, setBookMeta] = useState<BookResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadingMsg, setLoadingMsg] = useState("Loading eBook content…");
  const [error, setError] = useState<{
    status: number;
    message: string;
  } | null>(null);

  const [theme, setTheme] = useState<ThemeMode>(() => {
    const saved = localStorage.getItem("ebook_theme");
    return saved === "dark" || saved === "sepia" || saved === "light"
      ? saved
      : "light";
  });
  const [fontSize, setFontSize] = useState<number>(() => {
    const saved = localStorage.getItem("ebook_font_size");
    const parsed = saved ? parseInt(saved, 10) : 100;
    return isNaN(parsed) ? 100 : Math.max(70, Math.min(160, parsed));
  });

  const [toc, setToc] = useState<NavItem[]>([]);
  const [isTocOpen, setIsTocOpen] = useState(false);
  const [currentChapter, setCurrentChapter] = useState<string | null>(null);
  const [progressPercent, setProgressPercent] = useState<number | null>(null);

  const viewerRef = useRef<HTMLDivElement | null>(null);
  const bookRef = useRef<Book | null>(null);
  const renditionRef = useRef<Rendition | null>(null);
  const latestCfiRef = useRef<string | null>(null);
  const lastSyncRef = useRef<number>(0);

  const themeRef = useRef<ThemeMode>(theme);
  const fontSizeRef = useRef<number>(fontSize);
  const tocRef = useRef<NavItem[]>(toc);

  useEffect(() => {
    themeRef.current = theme;
  }, [theme]);

  useEffect(() => {
    fontSizeRef.current = fontSize;
  }, [fontSize]);

  useEffect(() => {
    tocRef.current = toc;
  }, [toc]);

  const applyThemeToContents = useCallback(
    (targetTheme: ThemeMode, targetFontSize: number) => {
      if (!renditionRef.current) return;

      const themeConfig = {
        light: {
          bg: "#ffffff",
          text: "#18181b",
          link: "#2563eb",
          border: "#e4e4e7",
        },
        sepia: {
          bg: "#fbf0d9",
          text: "#433422",
          link: "#8a5b28",
          border: "#e6d0a7",
        },
        dark: {
          bg: "#18181b",
          text: "#e4e4e7",
          link: "#93c5fd",
          border: "#27272a",
        },
      }[targetTheme];

      const contentsList = renditionRef.current.getContents();
      contentsList.forEach((contents: Contents) => {
        if (!contents || !contents.document) return;
        const doc = contents.document;

        // Clean up any lingering default epubjs theme style tags that conflict with cascade
        const oldEpubStyles = doc.querySelectorAll(
          "[id^='epubjs-inserted-css']",
        );
        oldEpubStyles.forEach((el: Element) => el.remove());

        // Single controlled style element for active theme
        let styleEl = doc.getElementById("openbook-reader-theme");
        if (!styleEl) {
          styleEl = doc.createElement("style");
          styleEl.id = "openbook-reader-theme";
          doc.head.appendChild(styleEl);
        }

        styleEl.textContent = `
          html, body {
            background-color: ${themeConfig.bg} !important;
            color: ${themeConfig.text} !important;
            font-family: system-ui, -apple-system, Georgia, serif !important;
            line-height: 1.75 !important;
            font-size: ${targetFontSize}% !important;
          }
          p, span, div, li, blockquote, dt, dd, h1, h2, h3, h4, h5, h6 {
            color: ${themeConfig.text} !important;
          }
          a, a * {
            color: ${themeConfig.link} !important;
          }
          hr {
            border-color: ${themeConfig.border} !important;
          }
          img, svg, video {
            max-width: 100% !important;
            height: auto !important;
          }
        `;
      });
    },
    [],
  );

  // Sync to database throttled
  const pushProgressToDb = useCallback(
    async (cfiToSync: string) => {
      if (!cfiToSync || isNaN(editionId)) return;
      try {
        await saveEbookProgress(editionId, cfiToSync);
        lastSyncRef.current = Date.now();
      } catch (err) {
        console.warn("Failed to persist reading progress:", err);
      }
    },
    [editionId],
  );

  // Flush on beforeunload & unmount
  useEffect(() => {
    const handleBeforeUnload = () => {
      if (latestCfiRef.current && !isNaN(editionId)) {
        saveEbookProgress(editionId, latestCfiRef.current).catch(() => {});
      }
    };

    window.addEventListener("beforeunload", handleBeforeUnload);
    return () => {
      window.removeEventListener("beforeunload", handleBeforeUnload);
      if (latestCfiRef.current && !isNaN(editionId)) {
        saveEbookProgress(editionId, latestCfiRef.current).catch(() => {});
      }
    };
  }, [editionId]);

  // Load Book metadata
  useEffect(() => {
    if (!id || isNaN(editionId)) return;
    let active = true;
    fetchBookById(id)
      .then((data) => {
        if (active) setBookMeta(data);
      })
      .catch(() => {});
    return () => {
      active = false;
    };
  }, [id, editionId]);

  // Initialize and load EPUB
  useEffect(() => {
    if (!user || isNaN(editionId)) return;

    let active = true;
    let bookInstance: Book | null = null;
    let renditionInstance: Rendition | null = null;

    async function loadBook() {
      setLoading(true);
      setError(null);
      setLoadingMsg("Fetching book content from secure storage…");

      try {
        const buffer = await fetchEbookContent(editionId, "eBook");
        if (!active) return;

        setLoadingMsg("Rendering eBook pages…");
        const book = ePub(buffer);
        bookInstance = book;
        bookRef.current = book;

        // Load navigation (TOC)
        book.loaded.navigation
          .then((nav) => {
            if (active && nav.toc) {
              setToc(nav.toc);
            }
          })
          .catch(console.warn);

        // Pre-generate locations for progress percentage estimation
        book.ready.then(() => {
          book.locations.generate(1000).catch(() => {});
        });

        if (!viewerRef.current) return;
        viewerRef.current.innerHTML = "";

        const rendition = book.renderTo(viewerRef.current, {
          width: "100%",
          height: "100%",
          flow: "paginated",
          spread: "auto",
        });
        renditionInstance = rendition;
        renditionRef.current = rendition;

        // Automatically apply active theme to each rendered section/chapter
        rendition.hooks.content.register(() => {
          applyThemeToContents(themeRef.current, fontSizeRef.current);
        });

        // Resolve initial reading progress (Local priority)
        const localPos = localStorage.getItem(`ebook_pos_${editionId}`);
        let targetCfi = localPos;
        if (!targetCfi) {
          try {
            const serverProgress = await getEbookProgress(editionId);
            if (serverProgress.location) {
              targetCfi = serverProgress.location;
            }
          } catch {
            // no-op
          }
        }

        await rendition.display(targetCfi || undefined);
        applyThemeToContents(themeRef.current, fontSizeRef.current);

        // Relocation tracker
        rendition.on("relocated", (loc: Location) => {
          if (!loc || !loc.start) return;
          const cfi = loc.start.cfi;
          latestCfiRef.current = cfi;
          localStorage.setItem(`ebook_pos_${editionId}`, cfi);

          // Update chapter title if TOC matches
          if (loc.start.href) {
            const found = tocRef.current.find((item) =>
              loc.start.href.includes(item.href),
            );
            if (found) setCurrentChapter(found.label.trim());
          }

          // Progress percentage
          if (book.locations && book.locations.length() > 0) {
            const pct = book.locations.percentageFromCfi(cfi);
            setProgressPercent(Math.round(pct * 100));
          }

          // Throttled sync to server
          if (Date.now() - lastSyncRef.current >= THROTTLE_SYNC_MS) {
            pushProgressToDb(cfi);
          }
        });

        // Keyboard navigation inside iframe
        rendition.on("keyup", (e: KeyboardEvent) => {
          if (e.key === "ArrowLeft") {
            rendition.prev();
          } else if (e.key === "ArrowRight") {
            rendition.next();
          }
        });

        if (active) {
          setLoading(false);
        }
      } catch (err: unknown) {
        if (!active) return;
        setLoading(false);
        let status = 500;
        let message =
          "Unable to load this eBook. Please check your network and try again.";

        if (err instanceof ApiError) {
          status = err.status || 500;
          message = err.message || message;
        } else if (err instanceof Error) {
          message = err.message || message;
        } else if (typeof err === "object" && err !== null) {
          const errObj = err as { status?: unknown; message?: unknown };
          if (typeof errObj.status === "number") {
            status = errObj.status;
          }
          if (typeof errObj.message === "string") {
            message = errObj.message;
          }
        }

        setError({ status, message });
      }
    }

    loadBook();

    return () => {
      active = false;
      if (renditionInstance) {
        try {
          renditionInstance.destroy();
        } catch {
          // ignore
        }
      }
      if (bookInstance) {
        try {
          bookInstance.destroy();
        } catch {
          // ignore
        }
      }
    };
  }, [user, editionId, pushProgressToDb, applyThemeToContents]);

  // Window-level keyboard listener (when focus is outside iframe)
  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === "ArrowLeft") {
        renditionRef.current?.prev();
      } else if (e.key === "ArrowRight") {
        renditionRef.current?.next();
      } else if (e.key === "Escape") {
        setIsTocOpen(false);
      }
    };

    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, []);

  // Update theme when changed
  const handleThemeChange = (newTheme: ThemeMode) => {
    setTheme(newTheme);
    themeRef.current = newTheme;
    localStorage.setItem("ebook_theme", newTheme);
    applyThemeToContents(newTheme, fontSizeRef.current);
  };

  // Update font size
  const handleFontSizeChange = (delta: number) => {
    setFontSize((prev) => {
      const next = Math.max(70, Math.min(160, prev + delta));
      fontSizeRef.current = next;
      localStorage.setItem("ebook_font_size", String(next));
      applyThemeToContents(themeRef.current, next);
      return next;
    });
  };

  const handlePrev = () => {
    renditionRef.current?.prev();
  };

  const handleNext = () => {
    renditionRef.current?.next();
  };

  const handleChapterClick = (href: string) => {
    renditionRef.current?.display(href);
    setIsTocOpen(false);
  };

  if (!user) {
    return <Navigate to="/signin" state={{ from: location }} replace />;
  }

  const currentStyle = THEME_STYLES[theme];

  return (
    <div
      className={`relative flex h-screen w-screen flex-col overflow-hidden select-none ${currentStyle.pageBg}`}
      style={{ color: currentStyle.textColor }}
    >
      {/* Top Distraction-Free Reader Toolbar */}
      <header
        className={`z-20 flex h-14 shrink-0 items-center justify-between border-b px-4 sm:px-6 transition-colors duration-200 ${currentStyle.toolbarBg}`}
      >
        {/* Left Section: Back link & Chapter Drawer trigger */}
        <div className="flex items-center gap-3">
          <Link
            to={`/gallery/view/${id}`}
            aria-label="Back to book details"
            className={`flex items-center gap-1.5 rounded-lg px-2.5 py-1.5 text-xs font-semibold transition ${currentStyle.buttonHover}`}
          >
            <ArrowLeft className="h-4 w-4" />
            <span className="hidden sm:inline">Back</span>
          </Link>

          <div
            className={`h-4 w-px ${theme === "dark" ? "bg-zinc-800" : "bg-openbook-line"}`}
          />

          <button
            type="button"
            onClick={() => setIsTocOpen((prev) => !prev)}
            aria-label="Table of Contents"
            className={`flex items-center gap-1.5 rounded-lg px-2.5 py-1.5 text-xs font-semibold transition ${currentStyle.buttonHover}`}
          >
            <Menu className="h-4 w-4" />
            <span className="hidden sm:inline">Chapters</span>
          </button>
        </div>

        {/* Center Section: Book Title & Progress */}
        <div className="mx-4 flex min-w-0 max-w-md flex-col items-center text-center">
          <h1 className="w-full truncate font-serif text-sm font-bold tracking-tight">
            {bookMeta?.title || "eBook Reader"}
          </h1>
          {currentChapter && (
            <p className="w-full truncate text-[11px] opacity-75">
              {currentChapter}
            </p>
          )}
        </div>

        {/* Right Section: Font Size & Theme Controls */}
        <div className="flex items-center gap-2 sm:gap-3">
          {/* Font Controls */}
          <div className="flex items-center gap-1 rounded-lg border border-inherit/60 p-0.5">
            <button
              type="button"
              onClick={() => handleFontSizeChange(-10)}
              disabled={fontSize <= 70}
              aria-label="Decrease font size"
              className={`rounded px-1.5 py-1 text-xs font-bold transition disabled:opacity-30 ${currentStyle.buttonHover}`}
            >
              A-
            </button>
            <span className="px-1 text-[11px] tabular-nums font-semibold opacity-80">
              {fontSize}%
            </span>
            <button
              type="button"
              onClick={() => handleFontSizeChange(10)}
              disabled={fontSize >= 160}
              aria-label="Increase font size"
              className={`rounded px-1.5 py-1 text-xs font-bold transition disabled:opacity-30 ${currentStyle.buttonHover}`}
            >
              A+
            </button>
          </div>

          <div
            className={`h-4 w-px ${theme === "dark" ? "bg-zinc-800" : "bg-openbook-line"}`}
          />

          {/* Theme Toggles */}
          <div className="flex items-center gap-1">
            <button
              type="button"
              onClick={() => handleThemeChange("light")}
              title="Light theme"
              className={`flex h-7 w-7 items-center justify-center rounded-full border border-openbook-line bg-white text-openbook-900 shadow-2xs transition ${
                theme === "light"
                  ? "ring-2 ring-openbook-600 ring-offset-1"
                  : "opacity-60 hover:opacity-100"
              }`}
            >
              <Sun className="h-3.5 w-3.5" />
            </button>

            <button
              type="button"
              onClick={() => handleThemeChange("sepia")}
              title="Sepia theme"
              className={`flex h-7 w-7 items-center justify-center rounded-full border border-[#d6bf94] bg-[#fbf0d9] text-[#543d2b] shadow-2xs transition ${
                theme === "sepia"
                  ? "ring-2 ring-[#a47b46] ring-offset-1"
                  : "opacity-60 hover:opacity-100"
              }`}
            >
              <Type className="h-3.5 w-3.5" />
            </button>

            <button
              type="button"
              onClick={() => handleThemeChange("dark")}
              title="Dark theme"
              className={`flex h-7 w-7 items-center justify-center rounded-full border border-zinc-700 bg-zinc-900 text-zinc-100 shadow-2xs transition ${
                theme === "dark"
                  ? "ring-2 ring-zinc-400 ring-offset-1"
                  : "opacity-60 hover:opacity-100"
              }`}
            >
              <Moon className="h-3.5 w-3.5" />
            </button>
          </div>
        </div>
      </header>

      {/* Main Reading Stage */}
      <main className="relative flex flex-1 items-center justify-center overflow-hidden">
        {/* Loading Overlay */}
        {loading && (
          <div className="absolute inset-0 z-10 flex flex-col items-center justify-center bg-inherit">
            <div className="h-10 w-10 animate-spin rounded-full border-3 border-inherit/20 border-t-inherit" />
            <p className="mt-4 font-serif text-sm font-semibold tracking-wide">
              {loadingMsg}
            </p>
          </div>
        )}

        {/* Error Fallback Card */}
        {error && (
          <div className="absolute z-10 mx-6 max-w-md rounded-2xl border border-red-200 bg-white p-8 text-center text-openbook-900 shadow-pop">
            <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-2xl bg-red-50 text-red-600">
              <AlertTriangle className="h-7 w-7" />
            </div>
            <h2 className="mt-4 font-serif text-xl font-bold">
              {error.status === 403
                ? "Access Restricted"
                : error.status === 404
                  ? "eBook File Unavailable"
                  : "Failed to Open eBook"}
            </h2>
            <p className="mt-2 text-xs leading-relaxed text-openbook-600">
              {error.message}
            </p>
            <div className="mt-6 flex flex-col sm:flex-row items-center justify-center gap-3">
              <button
                type="button"
                onClick={() => window.location.reload()}
                className="btn btn-secondary w-full sm:w-auto px-4 py-2 text-xs font-semibold"
              >
                <RotateCcw className="mr-1.5 h-3.5 w-3.5" />
                Retry
              </button>
              <Link
                to={`/gallery/view/${id}`}
                className="btn btn-primary w-full sm:w-auto px-4 py-2 text-xs font-semibold"
              >
                Back to Book Details
              </Link>
            </div>
          </div>
        )}

        {/* Paginated EPUB Viewer Container */}
        <div
          ref={viewerRef}
          className="h-full w-full max-w-[1200px] select-text"
          style={{
            backgroundColor: currentStyle.readerBg,
          }}
        />

        {/* Onscreen Navigation Prev/Next Arrows */}
        {!loading && !error && (
          <>
            <button
              type="button"
              onClick={handlePrev}
              aria-label="Previous page"
              className={`group absolute left-3 top-1/2 -translate-y-1/2 rounded-full p-3 transition shadow-md backdrop-blur-xs ${currentStyle.toolbarBg} ${currentStyle.buttonHover}`}
            >
              <ChevronLeft className="h-6 w-6 transition-transform group-hover:-translate-x-0.5" />
            </button>

            <button
              type="button"
              onClick={handleNext}
              aria-label="Next page"
              className={`group absolute right-3 top-1/2 -translate-y-1/2 rounded-full p-3 transition shadow-md backdrop-blur-xs ${currentStyle.toolbarBg} ${currentStyle.buttonHover}`}
            >
              <ChevronRight className="h-6 w-6 transition-transform group-hover:translate-x-0.5" />
            </button>
          </>
        )}
      </main>

      {/* Chapter Drawer (Table of Contents Slide-Over) */}
      {isTocOpen && (
        <div className="fixed inset-0 z-30 flex">
          {/* Backdrop */}
          <div
            className="fixed inset-0 bg-black/40 backdrop-blur-xs transition-opacity"
            onClick={() => setIsTocOpen(false)}
          />

          {/* Drawer Panel */}
          <aside
            className={`relative flex h-full w-80 max-w-[85vw] flex-col border-r shadow-2xl transition-transform ${currentStyle.toolbarBg}`}
          >
            <div className="flex h-14 items-center justify-between border-b px-5">
              <div className="flex items-center gap-2">
                <BookOpen className="h-4 w-4" />
                <h2 className="font-serif text-sm font-bold">
                  Table of Contents
                </h2>
              </div>
              <button
                type="button"
                onClick={() => setIsTocOpen(false)}
                className={`rounded-lg p-1.5 transition ${currentStyle.buttonHover}`}
              >
                <X className="h-4 w-4" />
              </button>
            </div>

            <div className="flex-1 overflow-y-auto p-4 space-y-1">
              {toc.length === 0 ? (
                <p className="py-8 text-center text-xs opacity-60">
                  No chapters detected in this publication.
                </p>
              ) : (
                toc.map((item, idx) => (
                  <button
                    key={item.id || item.href || idx}
                    type="button"
                    onClick={() => handleChapterClick(item.href)}
                    className={`w-full rounded-lg px-3 py-2 text-left text-xs font-medium transition ${currentStyle.buttonHover}`}
                  >
                    {item.label ? item.label.trim() : `Chapter ${idx + 1}`}
                  </button>
                ))
              )}
            </div>
          </aside>
        </div>
      )}

      {/* Bottom Progress Bar & Indicator */}
      <footer
        className={`flex h-8 shrink-0 items-center justify-between border-t px-6 text-[11px] font-medium opacity-80 ${currentStyle.toolbarBg}`}
      >
        <span className="truncate">Use ← and → arrow keys to flip pages</span>
        {progressPercent !== null && (
          <span className="tabular-nums font-semibold">
            {progressPercent}% read
          </span>
        )}
      </footer>
    </div>
  );
}
