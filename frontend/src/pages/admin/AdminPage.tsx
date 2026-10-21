import { useState } from "react";
import { Navigate } from "react-router-dom";
import { BookCopy, Library, Users } from "lucide-react";
import { useAuth } from "../../hooks/useAuth";
import { BooksPanel } from "./BooksPanel";
import { UsersPanel } from "./UsersPanel";
import { BookReturnPanel } from "./BookReturnPanel";

type Tab = "catalogue" | "users" | "returns";

const tabClass = (active: boolean) =>
  `relative flex cursor-pointer items-center gap-2 rounded-lg px-4 py-2 text-sm font-semibold transition-all duration-200 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-openbook-500 ${
    active
      ? "bg-white text-openbook-900 shadow-card ring-1 ring-openbook-line"
      : "text-openbook-600 hover:bg-white/60 hover:text-openbook-900"
  }`;

const iconClass = (active: boolean) =>
  `h-4 w-4 transition-colors ${active ? "text-openbook-600" : "text-openbook-400"}`;

export default function AdminPage() {
  const { user } = useAuth();
  const [tab, setTab] = useState<Tab>("catalogue");

  if (!user) return <Navigate to="/signin" replace />;
  if (user.role !== "ADMIN") return <Navigate to="/" replace />;

  return (
    <>
      {/* Navigation Tabs */}
      <div className="flex flex-wrap items-center justify-between gap-4 border-b border-openbook-line pb-4">
        <nav
          className="inline-flex flex-wrap gap-1 rounded-xl bg-paper-200/70 p-1 shadow-inset-line"
          role="tablist"
        >
          <button
            type="button"
            role="tab"
            aria-selected={tab === "catalogue"}
            onClick={() => setTab("catalogue")}
            className={tabClass(tab === "catalogue")}
          >
            <Library className={iconClass(tab === "catalogue")} aria-hidden />
            <span>Category List</span>
          </button>

          <button
            type="button"
            role="tab"
            aria-selected={tab === "users"}
            onClick={() => setTab("users")}
            className={tabClass(tab === "users")}
          >
            <Users className={iconClass(tab === "users")} aria-hidden />
            <span>User Accounts</span>
          </button>

          <button
            type="button"
            role="tab"
            aria-selected={tab === "returns"}
            onClick={() => setTab("returns")}
            className={tabClass(tab === "returns")}
          >
            <BookCopy className={iconClass(tab === "returns")} aria-hidden />
            <span>Book Return</span>
          </button>
        </nav>
      </div>

      {/* Content Body */}
      <div key={tab}>
        {tab === "returns" ? (
          <BookReturnPanel />
        ) : tab === "catalogue" ? (
          <BooksPanel />
        ) : (
          <UsersPanel />
        )}
      </div>
    </>
  );
}
