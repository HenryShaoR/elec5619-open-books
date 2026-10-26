import { useState } from "react";
import { Navigate } from "react-router-dom";
import { useAuth } from "../../hooks/useAuth";
import { BooksPanel } from "./BooksPanel";
import { UsersPanel } from "./UsersPanel";
import { TicketsPanel } from "./TicketsPanel";
import TabSelector from "../../components/TabSelector.tsx";

type Tab = "books" | "users" | "RETURN" | "REFUND" | "SELL" | "GENERAL";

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
          { label: "Return Book", value: "RETURN" },
          { label: "Refund Book", value: "REFUND" },
          { label: "Sell Book", value: "SELL" },
          { label: "Ticket", value: "GENERAL" },
        ]}
        value={tab}
        setValue={setTab}
      />

      {/* Content Body */}
      <div key={tab}>
        {tab === "books" ? (
          <BooksPanel />
        ) : tab === "users" ? (
          <UsersPanel />
        ) : (
          <TicketsPanel type={tab} />
        )}
      </div>
    </>
  );
}
