import { useEffect, useState } from "react";
import { ApiError, type UserResponse } from "../../api/auth";
import { activateUser, listUsers, suspendUser } from "../../api/admin";
import { AdminTableShell } from "../../components/admin/AdminTableShell";
import { useAuth } from "../../hooks/useAuth";
import { Loading } from "../../components/Loading";
import { CircleAlert } from "lucide-react";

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
        <div className="flex items-center justify-between rounded-xl border border-red-200 bg-red-50 p-4 text-sm font-medium text-red-700 shadow-xs">
          <div className="flex items-center gap-2">
            <CircleAlert className="h-4 w-4 shrink-0" />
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

      <AdminTableShell
        title="User Accounts"
        subtitle={`Manage user permissions and account statuses (${users.length} registered).`}
        maxWidthClassName="max-w-[1150px] mx-auto"
      >
        {loading ? (
          <Loading
            className="flex flex-col items-center justify-center gap-3 py-16 text-openbook-500"
            spinnerClassName="h-7 w-7 text-openbook-600"
            message="Loading user accounts…"
          />
        ) : (
          <table className="w-full text-left border-collapse text-[14px]">
            <thead className="border-b border-openbook-line bg-openbook-50/60 text-[11px] font-bold uppercase tracking-wider text-openbook-600">
              <tr>
                <th className="px-5 py-3.5 text-left font-semibold">User</th>
                <th className="px-5 py-3.5 text-left font-semibold">Email</th>
                <th className="w-[110px] px-3 py-3.5 text-center font-semibold whitespace-nowrap">
                  Role
                </th>
                <th className="w-[130px] px-3 py-3.5 text-center font-semibold whitespace-nowrap">
                  Status
                </th>
                <th className="w-[110px] px-4 py-3.5 text-center font-semibold whitespace-nowrap">
                  Action
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-openbook-line/50">
              {users.map((u) => {
                const isSelf = u.id === currentUser?.id;
                const isAdmin = u.role === "ADMIN";
                const isBusy = actingId === u.id;

                return (
                  <tr
                    key={u.id}
                    className="transition-colors hover:bg-openbook-50/40"
                  >
                    <td className="px-5 py-3.5 text-left font-semibold text-openbook-900">
                      <div className="flex items-center gap-2">
                        <span>{u.username}</span>
                        {isSelf && (
                          <span className="inline-flex items-center rounded-md bg-openbook-100 px-2 py-0.5 text-xs font-normal text-openbook-700">
                            you
                          </span>
                        )}
                      </div>
                    </td>
                    <td className="px-5 py-3.5 text-left font-mono text-xs text-openbook-700">
                      {u.email}
                    </td>
                    <td className="px-3 py-3.5 text-center whitespace-nowrap">
                      <span
                        className={`inline-block rounded-full px-2.5 py-0.5 text-[11px] font-bold tracking-wider ${
                          isAdmin
                            ? "bg-openbook-900 text-white"
                            : "bg-openbook-100 text-openbook-700"
                        }`}
                      >
                        {u.role}
                      </span>
                    </td>
                    <td className="px-3 py-3.5 text-center whitespace-nowrap">
                      <span
                        className={`inline-flex items-center justify-center gap-1.5 rounded-full px-2.5 py-0.5 text-[11px] font-bold tracking-wider ${
                          u.status === "ACTIVE"
                            ? "bg-green-100 text-green-800"
                            : "bg-amber-100 text-amber-800"
                        }`}
                      >
                        <span
                          className={`h-1.5 w-1.5 rounded-full ${
                            u.status === "ACTIVE"
                              ? "bg-green-600"
                              : "bg-amber-600"
                          }`}
                        />
                        {u.status}
                      </span>
                    </td>
                    <td className="px-4 py-3.5 text-center whitespace-nowrap">
                      {isSelf || isAdmin ? (
                        <span className="text-sm text-openbook-300 font-medium">
                          —
                        </span>
                      ) : u.status === "ACTIVE" ? (
                        <button
                          type="button"
                          disabled={isBusy}
                          onClick={() => void handleSuspend(u.id)}
                          className="cursor-pointer text-xs font-semibold text-openbook-badge hover:underline disabled:opacity-40"
                        >
                          {isBusy ? "Updating…" : "Suspend"}
                        </button>
                      ) : (
                        <button
                          type="button"
                          disabled={isBusy}
                          onClick={() => void handleActivate(u.id)}
                          className="cursor-pointer text-xs font-semibold text-openbook-600 hover:underline disabled:opacity-40"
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
        )}
      </AdminTableShell>
    </div>
  );
}
