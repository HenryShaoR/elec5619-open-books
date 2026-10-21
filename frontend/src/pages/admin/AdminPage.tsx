import { useState } from "react";
import { Navigate } from "react-router-dom";
import { useAuth } from "../../hooks/useAuth";
import { BooksPanel } from "./BooksPanel";
import { UsersPanel } from "./UsersPanel";
import { BookReturnPanel } from "./BookReturnPanel";

type Tab = "catalogue" | "users" | "returns";

export default function AdminPage() {
  const { user } = useAuth();
  const [tab, setTab] = useState<Tab>("catalogue");

  if (!user) return <Navigate to="/signin" replace />;
  if (user.role !== "ADMIN") return <Navigate to="/" replace />;

  return (
    <>
      {/* Navigation Tabs */}
      <div className="flex flex-wrap items-center justify-between gap-4 border-b border-openbook-line pb-4">
        <nav className="flex flex-wrap gap-2" role="tablist">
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
            <span>Book Return</span>
          </button>
        </nav>
      </div>

      {/* Content Body */}
      {tab === "returns" ? (
        <BookReturnPanel />
      ) : tab === "catalogue" ? (
        <BooksPanel />
      ) : (
        <UsersPanel />
      )}
    </>
  );
}
