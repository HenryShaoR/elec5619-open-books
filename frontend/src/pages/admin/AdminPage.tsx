import { useEffect, useState } from "react";
import { Navigate } from "react-router-dom";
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
import { BookReturnPanel } from "./BookReturnPanel";
import { CircleAlert } from "lucide-react";
import { Loading } from "../../components/Loading.tsx";

type Tab = "stock" | "catalogue" | "users" | "returns";

export default function AdminPage() {
  const { user } = useAuth();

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
        setError(
          failure instanceof ApiError
            ? failure.message
            : "Couldn't load the console.",
        );
        setLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [user]);

  if (!user) return <Navigate to="/login" replace />;
  if (user.role !== "ADMIN") return <Navigate to="/" replace />;

  async function act<T>(action: () => Promise<T>, apply: (result: T) => void) {
    setError("");
    try {
      apply(await action());
    } catch (failure) {
      setError(
        failure instanceof ApiError ? failure.message : "That didn't work.",
      );
    }
  }

  return (
    <>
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
                tab === "stock"
                  ? "bg-white/20 text-white"
                  : "bg-openbook-100 text-openbook-700"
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
                tab === "catalogue"
                  ? "bg-white/20 text-white"
                  : "bg-openbook-100 text-openbook-700"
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
                tab === "users"
                  ? "bg-white/20 text-white"
                  : "bg-openbook-100 text-openbook-700"
              }`}
            >
              {users.length}
            </span>
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={tab === "returns"}
            onClick={() => setTab("returns")}
            className={`flex cursor-pointer items-center gap-2 rounded-xl px-4 py-2.5 text-sm font-semibold transition-all ${
              tab === "returns"
                ? "bg-openbook-600 text-white shadow-xs"
                : "bg-white text-openbook-700 border border-openbook-line/80 hover:bg-openbook-100"
            }`}
          >
            Book Return
          </button>
        </nav>
      </div>

      {/* Error notification */}
      {error && (
        <div className="mt-6 flex items-center justify-between rounded-xl border border-red-200 bg-red-50 p-4 text-sm font-medium text-red-700 shadow-xs">
          <div className="flex items-center gap-2">
            <CircleAlert />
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
      {tab === "returns" ? (
        <BookReturnPanel />
      ) : loading ? (
        <Loading
          className="mt-12 flex flex-col items-center justify-center gap-3 py-16 text-openbook-500"
          spinnerClassName="h-8 w-8 text-openbook-600"
          message="Loading console data…"
        />
      ) : tab === "stock" ? (
        <CopiesPanel
          copies={copies}
          onRemove={(id) =>
            act(
              () => removeCopy(id),
              () =>
                setCopies((current) =>
                  current.filter((copy) => copy.id !== id),
                ),
            )
          }
        />
      ) : tab === "catalogue" ? (
        <BooksPanel
          books={books}
          onRemove={(id) =>
            act(
              () => removeBook(id),
              () =>
                setBooks((current) => current.filter((book) => book.id !== id)),
            )
          }
        />
      ) : (
        <UsersPanel
          users={users}
          currentUserId={user.id}
          onSuspend={(id) =>
            act(
              () => suspendUser(id),
              (updated) => replaceUser(setUsers, updated),
            )
          }
          onActivate={(id) =>
            act(
              () => activateUser(id),
              (updated) => replaceUser(setUsers, updated),
            )
          }
        />
      )}
    </>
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
