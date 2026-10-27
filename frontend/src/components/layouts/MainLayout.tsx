import { Outlet } from "react-router-dom";
import { useEffect, useRef, useState } from "react";
import {
  Link,
  useLocation,
  useNavigate,
  useSearchParams,
} from "react-router-dom";
import { Logo } from "../Logo";
import { useAuth } from "../../hooks/useAuth";
import { useCart } from "../../hooks/useCart";
import { useAudioPlayer } from "../../hooks/useAudioPlayer";
import { AudioPlayerPill } from "../AudioPlayerPill";
import { ChatbotWidget } from "../ChatbotWidget";
import { Search, ShoppingBag, ScanBarcode } from "lucide-react";
import { BarcodeScannerModal } from "../common/BarcodeScannerModal";

function CartButton({ count }: { count: number }) {
  return (
    <Link
      to="/shopping-cart"
      className="flex h-10 w-10 cursor-pointer items-center justify-center text-openbook-900 transition-colors hover:text-openbook-600"
      aria-label={`Shopping cart, ${count} items`}
    >
      <span className="relative flex">
        <ShoppingBag className="h-6 w-6" />
        {count > 0 && (
          <span className="absolute -top-1.5 -right-2 flex h-5 min-w-5 items-center justify-center rounded-full bg-openbook-badge px-1 text-[11px] font-bold text-white shadow-xs">
            {count}
          </span>
        )}
      </span>
    </Link>
  );
}

/** Array.from, not charAt, so a name starting with an emoji is not cut in half. */
function initial(username: string) {
  return Array.from(username.trim())[0] ?? "?";
}

export default function MainLayout() {
  const { count } = useCart();
  const { user, signOut } = useAuth();
  const [menuOpen, setMenuOpen] = useState(false);
  const menuRef = useRef<HTMLDivElement>(null);
  const navigate = useNavigate();
  const { close: closeAudioPlayer } = useAudioPlayer();

  // Leaving MainLayout (ebook reader, auth pages, admin) stops the player.
  useEffect(() => closeAudioPlayer, [closeAudioPlayer]);

  const [searchParams, setSearchParams] = useSearchParams();
  const query = searchParams.get("q") || "";
  const { pathname } = useLocation();
  const showSearch = pathname === "/gallery" || pathname === "/";

  const [inputValue, setInputValue] = useState(query);
  const [prevQuery, setPrevQuery] = useState(query);
  const [isScannerOpen, setIsScannerOpen] = useState(false);
  if (query !== prevQuery) {
    setPrevQuery(query);
    setInputValue(query);
  }

  const handleSearchSubmit = (event: React.FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const next = new URLSearchParams(searchParams);
    const trimmed = inputValue.trim();
    if (trimmed) {
      next.set("q", trimmed);
    } else {
      next.delete("q");
    }
    next.delete("page");
    if (pathname !== "/gallery") {
      const searchStr = next.toString();
      navigate(searchStr ? `/gallery?${searchStr}` : "/gallery");
    } else {
      setSearchParams(next);
    }
  };

  const handleBarcodeScan = (scannedIsbn: string) => {
    setInputValue(scannedIsbn);
    const next = new URLSearchParams(searchParams);
    next.set("q", scannedIsbn);
    next.delete("page");
    if (pathname !== "/gallery") {
      navigate(`/gallery?${next.toString()}`);
    } else {
      setSearchParams(next);
    }
  };

  // A click anywhere outside the menu, or Escape, closes it — the listeners
  // only exist while it is open.
  useEffect(() => {
    if (!menuOpen) return;

    function handlePointerDown(event: MouseEvent) {
      if (!menuRef.current?.contains(event.target as Node)) setMenuOpen(false);
    }

    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === "Escape") setMenuOpen(false);
    }

    document.addEventListener("mousedown", handlePointerDown);
    document.addEventListener("keydown", handleKeyDown);
    return () => {
      document.removeEventListener("mousedown", handlePointerDown);
      document.removeEventListener("keydown", handleKeyDown);
    };
  }, [menuOpen]);

  return (
    <div className="relative min-h-screen bg-paper-50 text-openbook-900">
      <header className="sticky top-0 z-20 border-b border-openbook-line/80 bg-paper-50/85 backdrop-blur-md shadow-2xs">
        <div className="mx-auto flex max-w-8xl flex-wrap items-center gap-4 px-6 py-3.5 sm:px-10 lg:flex-nowrap lg:gap-8 lg:px-16">
          <Logo />

          {showSearch && (
            <div className="order-3 w-full lg:order-none lg:mx-auto lg:w-auto lg:max-w-xl lg:flex-1">
              <form role="search" onSubmit={handleSearchSubmit}>
                <label className="relative block">
                  <span className="sr-only">Search books</span>
                  <Search
                    className="absolute left-3.5 top-1/2 h-4 w-4 -translate-y-1/2 text-openbook-500"
                    aria-hidden="true"
                  />
                  <input
                    type="search"
                    value={inputValue}
                    onChange={(event) => setInputValue(event.target.value)}
                    placeholder="Search by title, author, or ISBN..."
                    className="w-full rounded-full border border-openbook-line bg-white py-2.5 pr-11 pl-10 text-[14px] text-openbook-900 shadow-card placeholder:text-openbook-500/70 focus:border-openbook-600 focus:ring-2 focus:ring-openbook-500/20 focus:outline-none"
                  />
                  <button
                    type="button"
                    onClick={() => setIsScannerOpen(true)}
                    title="Scan book barcode"
                    aria-label="Scan book barcode"
                    className="absolute right-2.5 top-1/2 -translate-y-1/2 flex h-7 w-7 items-center justify-center rounded-full text-openbook-400 hover:bg-paper-100 hover:text-openbook-700 transition-colors cursor-pointer"
                  >
                    <ScanBarcode className="h-4 w-4" />
                  </button>
                </label>
              </form>
            </div>
          )}

          <nav className="ml-auto flex items-center gap-4">
            {user ? (
              <div className="flex items-center gap-4">
                <CartButton count={count} />

                <div className="relative" ref={menuRef}>
                  <button
                    type="button"
                    onClick={() => setMenuOpen((open) => !open)}
                    aria-haspopup="menu"
                    aria-expanded={menuOpen}
                    aria-label={`Account menu for ${user.username}`}
                    className="flex h-10 w-10 cursor-pointer items-center justify-center rounded-full bg-openbook-600 font-serif text-[17px] font-bold text-white uppercase shadow-xs transition-colors hover:bg-openbook-700"
                  >
                    {initial(user.username)}
                  </button>

                  {menuOpen && (
                    <div
                      role="menu"
                      className="surface-card absolute top-12 right-0 z-30 w-56 p-1.5 shadow-pop"
                    >
                      <div className="px-3 py-2">
                        <p className="truncate text-[15px] font-semibold text-openbook-900">
                          {user.username}
                        </p>
                        <p className="truncate text-xs text-openbook-500">
                          {user.email}
                        </p>
                      </div>

                      <span className="mx-1 block h-px bg-openbook-line" />

                      <Link
                        to="/profile"
                        role="menuitem"
                        onClick={() => setMenuOpen(false)}
                        className="mt-1 block rounded-lg px-3 py-2 text-[14px] font-medium text-openbook-700 transition-colors hover:bg-paper-100 hover:text-openbook-900"
                      >
                        Personal Info
                      </Link>

                      <Link
                        to="/sell"
                        role="menuitem"
                        onClick={() => setMenuOpen(false)}
                        className="mt-1 block rounded-lg px-3 py-2 text-[14px] font-medium text-openbook-700 transition-colors hover:bg-paper-100 hover:text-openbook-900"
                      >
                        Sell a book
                      </Link>

                      <Link
                        to="/bookshelf"
                        role="menuitem"
                        onClick={() => setMenuOpen(false)}
                        className="mt-1 block rounded-lg px-3 py-2 text-[14px] font-medium text-openbook-700 transition-colors hover:bg-paper-100 hover:text-openbook-900"
                      >
                        My Bookshelf
                      </Link>

                      <Link
                        to="/purchase-history"
                        role="menuitem"
                        onClick={() => setMenuOpen(false)}
                        className="mt-1 block rounded-lg px-3 py-2 text-[14px] font-medium text-openbook-700 transition-colors hover:bg-paper-100 hover:text-openbook-900"
                      >
                        Purchase History
                      </Link>

                      <Link
                        to="/tickets"
                        role="menuitem"
                        onClick={() => setMenuOpen(false)}
                        className="mt-1 block rounded-lg px-3 py-2 text-[14px] font-medium text-openbook-700 transition-colors hover:bg-paper-100 hover:text-openbook-900"
                      >
                        My Tickets
                      </Link>

                      {user.role === "ADMIN" && (
                        <Link
                          to="/admin"
                          role="menuitem"
                          onClick={() => setMenuOpen(false)}
                          className="mt-1 block rounded-lg px-3 py-2 text-[14px] font-medium text-openbook-700 transition-colors hover:bg-paper-100 hover:text-openbook-900"
                        >
                          Admin console
                        </Link>
                      )}

                      <button
                        type="button"
                        role="menuitem"
                        onClick={() => {
                          setMenuOpen(false);
                          void signOut();
                        }}
                        className="mt-1 w-full cursor-pointer rounded-lg px-3 py-2 text-left text-[14px] font-medium text-openbook-900 transition-colors hover:bg-paper-100"
                      >
                        Sign out
                      </button>
                    </div>
                  )}
                </div>
              </div>
            ) : (
              <>
                <Link
                  to="/signin"
                  className="btn btn-secondary px-4 py-2 text-xs"
                >
                  Sign In
                </Link>

                <Link
                  to="/register"
                  className="btn btn-primary px-4 py-2 text-xs"
                >
                  Sign Up
                </Link>

                <CartButton count={count} />
              </>
            )}
          </nav>
        </div>
      </header>
      <div className="w-full">
        <Outlet />

        <BarcodeScannerModal
          isOpen={isScannerOpen}
          onClose={() => setIsScannerOpen(false)}
          onScan={handleBarcodeScan}
          title="Scan Book Barcode"
          description="Scan an ISBN barcode to search our catalog."
        />
      </div>
      <AudioPlayerPill />
      <ChatbotWidget />
    </div>
  );
}
