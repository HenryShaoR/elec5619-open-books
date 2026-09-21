import type { UserResponse } from "../../api/auth";

export function UsersPanel({
  users,
  currentUserId,
  onSuspend,
  onActivate,
}: {
  users: UserResponse[];
  currentUserId: number;
  onSuspend: (id: number) => Promise<void>;
  onActivate: (id: number) => Promise<void>;
}) {
  return (
    <section className="mt-6 max-w-[1150px] mx-auto">
      <div className="pb-2">
        <h2 className="font-serif text-2xl font-bold text-openbook-900">User Accounts</h2>
        <p className="mt-1 text-sm text-openbook-600">
          Manage user permissions and account statuses. Suspending blocks sign-in but retains user data.
        </p>
      </div>

      <div className="mt-6 overflow-hidden rounded-2xl border border-openbook-line bg-white shadow-xs">
        <div className="overflow-x-auto">
          <table className="w-full text-left border-collapse text-[14px]">
            <thead className="border-b border-openbook-line bg-openbook-50/60 text-[11px] font-bold uppercase tracking-wider text-openbook-600">
              <tr>
                <th className="px-5 py-3.5 text-left font-semibold">User</th>
                <th className="px-5 py-3.5 text-left font-semibold">Email</th>
                <th className="w-[110px] px-3 py-3.5 text-center font-semibold whitespace-nowrap">Role</th>
                <th className="w-[130px] px-3 py-3.5 text-center font-semibold whitespace-nowrap">Status</th>
                <th className="w-[100px] px-4 py-3.5" />
              </tr>
            </thead>
            <tbody className="divide-y divide-openbook-line/50">
              {users.map((user) => {
                const isSelf = user.id === currentUserId;
                const isAdmin = user.role === "ADMIN";
                return (
                  <tr
                    key={user.id}
                    className="transition-colors hover:bg-openbook-50/40"
                  >
                    <td className="px-5 py-3.5 text-left font-semibold text-openbook-900">
                      <div className="flex items-center gap-2">
                        <span>{user.username}</span>
                        {isSelf && (
                          <span className="inline-flex items-center rounded-md bg-openbook-100 px-2 py-0.5 text-xs font-normal text-openbook-700">
                            you
                          </span>
                        )}
                      </div>
                    </td>
                    <td className="px-5 py-3.5 text-left font-mono text-xs text-openbook-700">{user.email}</td>
                    <td className="px-3 py-3.5 text-center whitespace-nowrap">
                      <span
                        className={`inline-block rounded-full px-2.5 py-0.5 text-[11px] font-bold tracking-wider ${
                          isAdmin
                            ? "bg-openbook-900 text-white"
                            : "bg-openbook-100 text-openbook-700"
                        }`}
                      >
                        {user.role}
                      </span>
                    </td>
                    <td className="px-3 py-3.5 text-center whitespace-nowrap">
                      <span
                        className={`inline-flex items-center justify-center gap-1.5 rounded-full px-2.5 py-0.5 text-[11px] font-bold tracking-wider ${
                          user.status === "ACTIVE"
                            ? "bg-green-100 text-green-800"
                            : "bg-amber-100 text-amber-800"
                        }`}
                      >
                        <span
                          className={`h-1.5 w-1.5 rounded-full ${
                            user.status === "ACTIVE" ? "bg-green-600" : "bg-amber-600"
                          }`}
                        />
                        {user.status}
                      </span>
                    </td>
                    <td className="px-4 py-3.5 text-center whitespace-nowrap">
                      {isSelf || isAdmin ? (
                        <span className="text-sm text-openbook-300 font-medium">—</span>
                      ) : user.status === "ACTIVE" ? (
                        <button
                          type="button"
                          onClick={() => void onSuspend(user.id)}
                          className="cursor-pointer text-xs font-semibold text-openbook-badge hover:underline"
                        >
                          Suspend
                        </button>
                      ) : (
                        <button
                          type="button"
                          onClick={() => void onActivate(user.id)}
                          className="cursor-pointer text-xs font-semibold text-openbook-600 hover:underline"
                        >
                          Activate
                        </button>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </div>
    </section>
  );
}
