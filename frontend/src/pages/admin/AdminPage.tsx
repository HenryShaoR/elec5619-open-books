import { useEffect, useState } from "react";
import { Navigate, useNavigate } from "react-router-dom";
import { Logo } from "../../components/Logo";
import { ApiError, type UserResponse } from "../../api/auth";
import {
  activateUser,
  addBook,
  listBooks,
  listUsers,
  removeBook,
  suspendUser,
  type BookResponse,
} from "../../api/admin";
import { useAuth } from "../../hooks/useAuth";
import { BooksPanel } from "./BooksPanel";
import { UsersPanel } from "./UsersPanel";

type Tab = "books" | "users";

export default function AdminPage() {
  const { user, signOut } = useAuth();
  const navigate = useNavigate();

  const [tab, setTab] = useState<Tab>("books");
  const [books, setBooks] = useState<BookResponse[]>([]);
  const [users, setUsers] = useState<UserResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  // Every setState lands in a callback rather than in the effect body: doing
  // it synchronously would kick off a second render before this one settles.
  useEffect(() => {
    if (user?.role !== "ADMIN") return;
    let cancelled = false;

    Promise.all([listBooks(), listUsers()])
      .then(([nextBooks, nextUsers]) => {
        if (cancelled) return;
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

  // AuthProvider seeds from localStorage, so `user` is populated on the first
  // paint and this does not flash. The server is the real gate: every
  // /api/admin call re-checks the role, so editing localStorage buys nothing
  // but a screen full of 403s.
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
    <div className="min-h-screen bg-openbook-50">
      <header className="border-b border-openbook-line bg-white">
        <div className="mx-auto flex max-w-[1100px] flex-wrap items-center gap-4 px-6 py-4">
          <Logo />
          <span className="rounded-full bg-openbook-100 px-3 py-1 text-[11px] font-bold tracking-[0.15em] text-openbook-700">
            ADMIN
          </span>

          <div className="ml-auto flex items-center gap-4">
            <span className="text-sm text-openbook-600">{user.email}</span>
            <button
              type="button"
              onClick={() => {
                void signOut().then(() => navigate("/admin/login", { replace: true }));
              }}
              className="cursor-pointer rounded-lg border border-openbook-600 px-4 py-2 text-sm font-semibold text-openbook-600 transition-colors hover:bg-openbook-100"
            >
              Sign out
            </button>
          </div>
        </div>
      </header>

      <main className="mx-auto max-w-[1100px] px-6 py-8">
        <nav className="flex gap-2" role="tablist">
          {(["books", "users"] as const).map((name) => (
            <button
              key={name}
              type="button"
              role="tab"
              aria-selected={tab === name}
              onClick={() => setTab(name)}
              className={`cursor-pointer rounded-lg px-4 py-2 text-[15px] font-semibold capitalize transition-colors ${
                tab === name
                  ? "bg-openbook-600 text-white"
                  : "text-openbook-600 hover:bg-openbook-100"
              }`}
            >
              {name} ({name === "books" ? books.length : users.length})
            </button>
          ))}
        </nav>

        {error && (
          <p className="mt-5 rounded-lg border border-openbook-badge/40 bg-openbook-badge/10 px-4 py-3 text-sm font-medium text-openbook-badge">
            {error}
          </p>
        )}

        {loading ? (
          <p className="mt-8 text-[15px] text-openbook-500">Loading…</p>
        ) : tab === "books" ? (
          <BooksPanel
            books={books}
            onAdd={(payload) =>
              act(
                () => addBook(payload),
                (created) => setBooks((current) => [created, ...current]),
              )
            }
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
