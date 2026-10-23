import { useState } from "react";
import { Navigate } from "react-router-dom";
import { useAuth } from "../../hooks/useAuth";
import { BooksPanel } from "./BooksPanel";
import { UsersPanel } from "./UsersPanel";
import { BookReturnPanel } from "./BookReturnPanel";
import TabSelector from "../../components/TabSelector.tsx";

type Tab = "books" | "users" | "returns";

export default function AdminPage() {
  const { user } = useAuth();
  const [tab, setTab] = useState<Tab>("books");

  if (!user) return <Navigate to="/signin" replace />;
  if (user.role !== "ADMIN") return <Navigate to="/" replace />;

  return (
    <>
      {/* Navigation Tabs */}
      <TabSelector<Tab>
        variant="full"
        options={[
          { label: "Books", value: "books" },
          { label: "Users", value: "users" },
          { label: "Book Return", value: "returns" },
        ]}
        value={tab}
        setValue={setTab}
      />

      {/* Content Body */}
      <div key={tab}>
        {tab === "returns" ? (
          <BookReturnPanel />
        ) : tab === "books" ? (
          <BooksPanel />
        ) : (
          <UsersPanel />
        )}
      </div>
    </>
  );
}
