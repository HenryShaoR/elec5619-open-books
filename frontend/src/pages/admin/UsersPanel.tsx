import { useEffect, useState } from "react";
import { ApiError, type UserResponse } from "../../api/auth";
import { activateUser, listUsers, suspendUser } from "../../api/admin";
import { AdminTableShell } from "../../components/admin/AdminTableShell";
import { useAuth } from "../../hooks/useAuth";
import { CircleAlert, X } from "lucide-react";

export function UsersPanel() {
  const { user: currentUser } = useAuth();
  const [users, setUsers] = useState<UserResponse[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [actingId, setActingId] = useState<number | null>(null);

  useEffect(() => {
    let cancelled = false;

    listUsers()
      .then((data) => {
        if (cancelled) return;
        setUsers(data);
        setError("");
        setLoading(false);
      })
      .catch((err: unknown) => {
        if (cancelled) return;
        setError(
          err instanceof ApiError
            ? err.message
            : "Failed to load user accounts.",
        );
        setLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, []);

  const handleSuspend = async (id: number) => {
    setError("");
    setActingId(id);
    try {
      const updated = await suspendUser(id);
      setUsers((prev) => prev.map((u) => (u.id === updated.id ? updated : u)));
    } catch (err: unknown) {
      setError(
        err instanceof ApiError ? err.message : "Failed to suspend user.",
      );
    } finally {
      setActingId(null);
    }
  };

  const handleActivate = async (id: number) => {
    setError("");
    setActingId(id);
    try {
      const updated = await activateUser(id);
      setUsers((prev) => prev.map((u) => (u.id === updated.id ? updated : u)));
    } catch (err: unknown) {
      setError(
        err instanceof ApiError ? err.message : "Failed to activate user.",
      );
    } finally {
      setActingId(null);
    }
  };

  return (
    <div className="space-y-4">
      {error && (
        <div className="mt-6 flex items-center justify-between rounded-xl border border-red-200 bg-red-50 p-4 text-sm font-medium text-red-700 shadow-card">
          <div className="flex items-center gap-2">
            <CircleAlert className="h-4 w-4 shrink-0" />
            <span>{error}</span>
          </div>
          <button
            type="button"
            onClick={() => setError("")}
            aria-label="Dismiss error"
            className="inline-flex h-7 w-7 cursor-pointer items-center justify-center rounded-lg text-red-500 transition hover:bg-red-100 hover:text-red-700"
          >
            <X className="h-4 w-4" />
          </button>
        </div>
      )}

      <AdminTableShell
        title="User Accounts"
        subtitle={`Manage user permissions and account statuses (${users.length} registered).`}
        maxWidthClassName="max-w-8xl mx-auto"
      >
        <table className="w-full border-collapse text-left text-[14px]">
          <thead className="border-b border-openbook-line bg-paper-100/70 text-[11px] font-semibold uppercase tracking-wide text-openbook-600">
            <tr>
              <th className="px-5 py-3 text-left font-semibold">User</th>
              <th className="px-5 py-3 text-left font-semibold">Email</th>
              <th className="w-[110px] whitespace-nowrap px-3 py-3 text-center font-semibold">
                Role
              </th>
              <th className="w-[130px] whitespace-nowrap px-3 py-3 text-center font-semibold">
                Status
              </th>
              <th className="w-[120px] whitespace-nowrap px-4 py-3 text-center font-semibold">
                Action
              </th>
            </tr>
          </thead>
          <tbody className="divide-y divide-openbook-line/60">
            {loading
              ? Array.from({ length: 5 }).map((_, i) => (
                  <tr key={`skeleton-${i}`} aria-hidden>
                    <td className="px-5 py-4">
                      <div className="flex items-center gap-3">
                        <div className="skeleton h-8 w-8 rounded-full" />
                        <div className="skeleton h-4 w-28" />
                      </div>
                    </td>
                    <td className="px-5 py-4">
                      <div className="skeleton h-4 w-48" />
                    </td>
                    <td className="px-3 py-4">
                      <div className="skeleton mx-auto h-5 w-14 rounded-full" />
                    </td>
                    <td className="px-3 py-4">
                      <div className="skeleton mx-auto h-5 w-16 rounded-full" />
                    </td>
                    <td className="px-4 py-4">
                      <div className="skeleton mx-auto h-7 w-20 rounded-lg" />
                    </td>
                  </tr>
                ))
              : users.map((u) => {
                  const isSelf = u.id === currentUser?.id;
                  const isAdmin = u.role === "ADMIN";
                  const isBusy = actingId === u.id;

                  return (
                    <tr
                      key={u.id}
                      className="transition-colors duration-150 hover:bg-openbook-50/60"
                    >
                      <td className="px-5 py-3.5 text-left font-semibold text-openbook-900">
                        <div className="flex items-center gap-3">
                          <span
                            aria-hidden
                            className="flex h-8 w-8 shrink-0 items-center justify-center rounded-full bg-gradient-to-br from-openbook-100 to-openbook-200 text-xs font-bold uppercase text-openbook-800 ring-1 ring-openbook-200/70"
                          >
                            {u.username.charAt(0)}
                          </span>
                          <span>{u.username}</span>
                          {isSelf && (
                            <span className="chip bg-gold-100 font-medium text-gold-600 ring-1 ring-gold-400/30">
                              you
                            </span>
                          )}
                        </div>
                      </td>
                      <td className="px-5 py-3.5 text-left font-mono text-xs text-openbook-700">
                        {u.email}
                      </td>
                      <td className="whitespace-nowrap px-3 py-3.5 text-center">
                        <span
                          className={`chip tracking-wider ${
                            isAdmin
                              ? "bg-openbook-900 text-white"
                              : "bg-openbook-50 text-openbook-700 ring-1 ring-openbook-200/70"
                          }`}
                        >
                          {u.role}
                        </span>
                      </td>
                      <td className="whitespace-nowrap px-3 py-3.5 text-center">
                        <span
                          className={`chip justify-center gap-1.5 tracking-wider ring-1 ${
                            u.status === "ACTIVE"
                              ? "bg-emerald-50 text-emerald-800 ring-emerald-200/70"
                              : "bg-amber-50 text-amber-800 ring-amber-200/70"
                          }`}
                        >
                          <span
                            className={`h-1.5 w-1.5 rounded-full ${
                              u.status === "ACTIVE"
                                ? "bg-emerald-500"
                                : "bg-amber-500"
                            }`}
                          />
                          {u.status}
                        </span>
                      </td>
                      <td className="whitespace-nowrap px-4 py-3.5 text-center">
                        {isSelf || isAdmin ? (
                          <span className="text-sm font-medium text-openbook-300">
                            —
                          </span>
                        ) : u.status === "ACTIVE" ? (
                          <button
                            type="button"
                            disabled={isBusy}
                            onClick={() => void handleSuspend(u.id)}
                            className="btn px-3 py-1.5 text-xs text-openbook-badge ring-1 ring-openbook-badge/25 hover:bg-openbook-badge/10 disabled:opacity-40"
                          >
                            {isBusy ? "Updating…" : "Suspend"}
                          </button>
                        ) : (
                          <button
                            type="button"
                            disabled={isBusy}
                            onClick={() => void handleActivate(u.id)}
                            className="btn px-3 py-1.5 text-xs text-openbook-700 ring-1 ring-openbook-300/60 hover:bg-openbook-50 disabled:opacity-40"
                          >
                            {isBusy ? "Updating…" : "Activate"}
                          </button>
                        )}
                      </td>
                    </tr>
                  );
                })}
          </tbody>
        </table>
        {loading && <span className="sr-only">Loading user accounts…</span>}
      </AdminTableShell>
    </div>
  );
}
