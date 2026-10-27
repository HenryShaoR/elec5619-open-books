import { useState } from "react";
import { Navigate } from "react-router-dom";
import { useAuth } from "../../hooks/useAuth";
import { BooksPanel } from "./BooksPanel";
import { UsersPanel } from "./UsersPanel";
import { TicketsPanel } from "./TicketsPanel";
import TabSelector from "../../components/TabSelector.tsx";
import { ticketLabels, type TicketType } from "../../api/tickets";

type Tab = "books" | "users" | "tickets";

export default function AdminPage() {
  const { user } = useAuth();
  const [tab, setTab] = useState<Tab>("books");
  const [ticketType, setTicketType] = useState<TicketType>("RETURN");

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
          { label: "Tickets", value: "tickets" },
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
          <>
            <nav aria-label="Ticket types" className="pt-5">
              <TabSelector<TicketType>
                options={(["RETURN", "REFUND", "SELL", "GENERAL"] as const).map(
                  (value) => ({ label: ticketLabels[value], value }),
                )}
                value={ticketType}
                setValue={setTicketType}
              />
            </nav>
            <TicketsPanel key={ticketType} type={ticketType} />
          </>
        )}
      </div>
    </>
  );
}
