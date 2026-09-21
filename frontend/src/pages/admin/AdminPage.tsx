import { useEffect, useState } from "react";
import { Link, Navigate, useNavigate } from "react-router-dom";
import { Logo } from "../../components/Logo";
import { ApiError, type UserResponse } from "../../api/auth";
import {
  activateUser,
  listBooks,
  listCopies,
  listUsers,
  removeBook,
  removeCopy,
  suspendUser,
  type AdminCopyResponse,
  type BookResponse,
} from "../../api/admin";
import { useAuth } from "../../hooks/useAuth";
import { BooksPanel } from "./BooksPanel";
import { CopiesPanel } from "./CopiesPanel";
import { UsersPanel } from "./UsersPanel";

type Tab = "stock" | "catalogue" | "users";

export default function AdminPage() {
  const { user, signOut } = useAuth();
  const navigate = useNavigate();

  const [tab, setTab] = useState<Tab>("stock");
  const [copies, setCopies] = useState<AdminCopyResponse[]>([]);
  const [books, setBooks] = useState<BookResponse[]>([]);
  const [users, setUsers] = useState<UserResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    if (user?.role !== "ADMIN") return;
    let cancelled = false;

    Promise.all([listCopies(), listBooks(), listUsers()])
      .then(([nextCopies, nextBooks, nextUsers]) => {
        if (cancelled) return;
        setCopies(nextCopies);
        setBooks(nextBooks);
        setUsers(nextUsers);
        setLoading(false);
      })
      .catch((failure: unknown) => {
        if (cancelled) return;
        setError(failure instanceof ApiError ? failure.message : "Couldn't load the console.");
        setLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [user]);

  if (!user) return <Navigate to="/admin/login" replace />;
  if (user.role !== "ADMIN") return <Navigate to="/" replace />;

  async function act<T>(action: () => Promise<T>, apply: (result: T) => void) {
    setError("");
    try {
      apply(await action());
    } catch (failure) {
      setError(failure instanceof ApiError ? failure.message : "That didn't work.");
    }
  }

  return (
    <div className="min-h-screen bg-openbook-50/50 pb-16">
      {/* Admin Top Navigation Bar - Aligned to max-w-[1800px] and px-6 sm:px-10 lg:px-16 */}
      <header className="sticky top-0 z-30 border-b border-openbook-line bg-white/95 backdrop-blur-xs">
        <div className="mx-auto flex max-w-[1800px] flex-wrap items-center justify-between gap-4 px-6 py-4 sm:px-10 lg:px-16">
          <div className="flex items-center gap-3">
            <Logo />
            <span className="rounded-md bg-openbook-900 px-2.5 py-1 text-[10px] font-bold tracking-[0.15em] text-white">
              ADMIN CONSOLE
            </span>
          </div>

          <div className="flex items-center gap-4 text-sm">
            <Link
              to="/"
              className="text-openbook-600 hover:text-openbook-900 font-medium transition-colors"
            >
              Back to Store
            </Link>
            <span className="h-4 w-px bg-openbook-line" />
            <span className="text-openbook-700 font-mono text-xs">{user.email}</span>
            <button
              type="button"
              onClick={() => {
                void signOut().then(() => navigate("/admin/login", { replace: true }));
              }}
              className="cursor-pointer rounded-lg border border-openbook-300 bg-white px-3.5 py-1.5 text-xs font-semibold text-openbook-700 transition hover:bg-openbook-100"
            >
              Sign out
            </button>
          </div>
        </div>
      </header>

      {/* Main Admin Content - Aligned to max-w-[1800px] and px-6 sm:px-10 lg:px-16 */}
      <main className="mx-auto max-w-[1800px] px-6 py-10 sm:px-10 lg:px-16">
        {/* Navigation Tabs */}
        <div className="flex flex-wrap items-center justify-between gap-4 border-b border-openbook-line pb-4">
          <nav className="flex flex-wrap gap-2" role="tablist">
            <button
              type="button"
              role="tab"
              aria-selected={tab === "stock"}
              onClick={() => setTab("stock")}
              className={`flex cursor-pointer items-center gap-2 rounded-xl px-4 py-2.5 text-sm font-semibold transition-all ${
                tab === "stock"
                  ? "bg-openbook-600 text-white shadow-xs"
                  : "bg-white text-openbook-700 border border-openbook-line/80 hover:bg-openbook-100"
              }`}
            >
              <span>Books in Stock</span>
              <span
                className={`rounded-full px-2 py-0.5 text-xs font-bold ${
                  tab === "stock" ? "bg-white/20 text-white" : "bg-openbook-100 text-openbook-700"
                }`}
              >
                {copies.length}
              </span>
            </button>

            <button
              type="button"
              role="tab"
              aria-selected={tab === "catalogue"}
              onClick={() => setTab("catalogue")}
              className={`flex cursor-pointer items-center gap-2 rounded-xl px-4 py-2.5 text-sm font-semibold transition-all ${
                tab === "catalogue"
                  ? "bg-openbook-600 text-white shadow-xs"
                  : "bg-white text-openbook-700 border border-openbook-line/80 hover:bg-openbook-100"
              }`}
            >
              <span>Category List</span>
              <span
                className={`rounded-full px-2 py-0.5 text-xs font-bold ${
                  tab === "catalogue" ? "bg-white/20 text-white" : "bg-openbook-100 text-openbook-700"
                }`}
              >
                {books.length}
              </span>
            </button>

            <button
              type="button"
              role="tab"
              aria-selected={tab === "users"}
              onClick={() => setTab("users")}
              className={`flex cursor-pointer items-center gap-2 rounded-xl px-4 py-2.5 text-sm font-semibold transition-all ${
                tab === "users"
                  ? "bg-openbook-600 text-white shadow-xs"
                  : "bg-white text-openbook-700 border border-openbook-line/80 hover:bg-openbook-100"
              }`}
            >
              <span>User Accounts</span>
              <span
                className={`rounded-full px-2 py-0.5 text-xs font-bold ${
                  tab === "users" ? "bg-white/20 text-white" : "bg-openbook-100 text-openbook-700"
                }`}
              >
                {users.length}
              </span>
            </button>
          </nav>
        </div>

        {/* Error notification */}
        {error && (
          <div className="mt-6 flex items-center justify-between rounded-xl border border-red-200 bg-red-50 p-4 text-sm font-medium text-red-700 shadow-xs">
            <div className="flex items-center gap-2">
              <svg className="h-5 w-5 text-red-500 shrink-0" fill="none" viewBox="0 0 24 24" stroke="currentColor">
                <path strokeLinecap="round" strokeLinejoin="round" strokeWidth={2} d="M12 8v4m0 4h.01M21 12a9 9 0 11-18 0 9 9 0 0118 0z" />
              </svg>
              <span>{error}</span>
            </div>
            <button
              type="button"
              onClick={() => setError("")}
              className="text-red-500 hover:text-red-700 p-1 cursor-pointer"
            >
              ✕
            </button>
          </div>
        )}

        {/* Content Body */}
        {loading ? (
          <div className="mt-12 flex flex-col items-center justify-center gap-3 py-16 text-openbook-500">
            <svg className="h-8 w-8 animate-spin text-openbook-600" viewBox="0 0 24 24" fill="none">
              <circle className="opacity-25" cx="12" cy="12" r="10" stroke="currentColor" strokeWidth="4" />
              <path
                className="opacity-75"
                fill="currentColor"
                d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4zm2 5.291A7.962 7.962 0 014 12H0c0 3.042 1.135 5.824 3 7.938l3-2.647z"
              />
            </svg>
            <p className="text-sm font-medium">Loading console data…</p>
          </div>
        ) : tab === "stock" ? (
          <CopiesPanel
            copies={copies}
            onRemove={(id) =>
              act(
                () => removeCopy(id),
                () => setCopies((current) => current.filter((copy) => copy.id !== id)),
              )
            }
          />
        ) : tab === "catalogue" ? (
          <BooksPanel
            books={books}
            onRemove={(id) =>
              act(
                () => removeBook(id),
                () => setBooks((current) => current.filter((book) => book.id !== id)),
              )
            }
          />
        ) : (
          <UsersPanel
            users={users}
            currentUserId={user.id}
            onSuspend={(id) =>
              act(() => suspendUser(id), (updated) => replaceUser(setUsers, updated))
            }
            onActivate={(id) =>
              act(() => activateUser(id), (updated) => replaceUser(setUsers, updated))
            }
          />
        )}
      </main>
    </div>
  );
}

function replaceUser(
  setUsers: React.Dispatch<React.SetStateAction<UserResponse[]>>,
  updated: UserResponse,
) {
  setUsers((current) =>
    current.map((user) => (user.id === updated.id ? updated : user)),
  );
}
