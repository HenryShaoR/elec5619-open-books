import { Outlet } from "react-router-dom";
import { useEffect, useRef, useState } from "react";
import { Link, useLocation, useSearchParams } from "react-router-dom";
import { Logo } from "../Logo";
import { useAuth } from "../../hooks/useAuth";
import { useCart } from "../../hooks/useCart";
import { Search, ShoppingBag } from "lucide-react";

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
          <span className="absolute -top-1.5 -right-2 flex h-5 min-w-5 items-center justify-center rounded-full bg-openbook-badge px-1 text-[11px] font-bold text-white">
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

  const [searchParams, setSearchParams] = useSearchParams();
  const query = searchParams.get("q") || "";
  const { pathname } = useLocation();
  const showSearch = pathname === "/gallery" || pathname === "/";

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
    <div className="relative min-h-screen">
      <header className="sticky top-0 z-20 border-b border-openbook-300/60 bg-openbook-200/80 backdrop-blur-md">
        <div className="mx-auto flex max-w-8xl flex-wrap items-center gap-4 px-6 py-4 sm:px-10 lg:flex-nowrap lg:gap-8 lg:px-16">
          <Logo />

          {showSearch && (
            <div className="order-3 w-full lg:order-none lg:mx-auto lg:w-auto lg:max-w-xl lg:flex-1">
              <label className="relative block">
                <span className="sr-only">Search books</span>
                <Search
                  className="absolute left-3 top-1/2 h-5 w-5 -translate-y-1/2 text-openbook-500"
                  aria-hidden="true"
                />
                <input
                  type="search"
                  value={query}
                  onChange={(event) => {
                    const next = new URLSearchParams(searchParams);
                    if (event.target.value) next.set("q", event.target.value);
                    else next.delete("q");
                    next.delete("page");
                    setSearchParams(next);
                  }}
                  placeholder="Search books..."
                  className="w-full rounded-full border border-openbook-300/70 bg-white py-3 pr-5 pl-12 text-[15px] text-openbook-900 placeholder:text-openbook-500/70 focus:border-openbook-500 focus:ring-2 focus:ring-openbook-400/40 focus:outline-none"
                />
              </label>
            </div>
          )}

          <nav className="ml-auto flex items-center gap-5">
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
                    className="flex h-10 w-10 cursor-pointer items-center justify-center rounded-full bg-openbook-600 font-serif text-[17px] font-bold text-white uppercase transition-colors hover:bg-openbook-700"
                  >
                    {initial(user.username)}
                  </button>

                  {menuOpen && (
                    <div
                      role="menu"
                      className="absolute top-12 right-0 z-30 w-56 rounded-xl border border-openbook-line bg-white p-1.5 shadow-[0_8px_28px_rgba(24,54,16,0.12)]"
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
                        to="/sell"
                        role="menuitem"
                        onClick={() => setMenuOpen(false)}
                        className="mt-1 block rounded-lg px-3 py-2 text-[15px] font-medium text-openbook-600 transition-colors hover:bg-openbook-100"
                      >
                        Sell a book
                      </Link>

                      <Link
                        to="/purchase-history"
                        role="menuitem"
                        onClick={() => setMenuOpen(false)}
                        className="mt-1 block rounded-lg px-3 py-2 text-[15px] font-medium text-openbook-600 transition-colors hover:bg-openbook-100"
                      >
                        Purchase History
                      </Link>

                      {user.role === "ADMIN" && (
                        <Link
                          to="/admin"
                          role="menuitem"
                          onClick={() => setMenuOpen(false)}
                          className="mt-1 block rounded-lg px-3 py-2 text-[15px] font-medium text-openbook-600 transition-colors hover:bg-openbook-100"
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
                        className="mt-1 w-full cursor-pointer rounded-lg px-3 py-2 text-left text-[15px] font-medium text-openbook-900 transition-colors hover:bg-openbook-100"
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
                  className="rounded-lg border border-openbook-600 px-5 py-2.5 text-[15px] font-semibold text-openbook-600 transition-colors hover:bg-openbook-100"
                >
                  Sign In
                </Link>

                <Link
                  to="/register"
                  className="rounded-lg bg-openbook-600 px-5 py-2.5 text-[15px] font-semibold text-white shadow-sm transition-colors hover:bg-openbook-700"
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
      </div>
    </div>
  );
}
