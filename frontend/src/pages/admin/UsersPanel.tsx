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
    <section className="mt-6">
      <h2 className="font-serif text-2xl font-bold text-openbook-900">Accounts</h2>
      <p className="mt-1 text-[15px] text-openbook-500">
        Suspending blocks sign-in. It keeps the account, its listings and its reviews, and can
        be undone.
      </p>

      <div className="mt-6 overflow-x-auto rounded-xl border border-openbook-line bg-white">
        <table className="w-full min-w-[640px] text-left text-[15px]">
          <thead className="border-b border-openbook-line text-xs tracking-wider text-openbook-600">
            <tr>
              <th className="px-5 py-3 font-semibold">USER</th>
              <th className="px-5 py-3 font-semibold">EMAIL</th>
              <th className="px-5 py-3 font-semibold">ROLE</th>
              <th className="px-5 py-3 font-semibold">STATUS</th>
              <th className="px-5 py-3 font-semibold" />
            </tr>
          </thead>
          <tbody>
            {users.map((user) => {
              const isSelf = user.id === currentUserId;
              const isAdmin = user.role === "ADMIN";
              return (
                <tr key={user.id} className="border-b border-openbook-line/60 last:border-0">
                  <td className="px-5 py-3.5 font-semibold text-openbook-900">
                    {user.username}
                    {isSelf && (
                      <span className="ml-2 text-xs font-normal text-openbook-500">(you)</span>
                    )}
                  </td>
                  <td className="px-5 py-3.5 text-openbook-700">{user.email}</td>
                  <td className="px-5 py-3.5">
                    <span
                      className={`rounded-full px-2.5 py-1 text-[11px] font-bold tracking-wider ${
                        isAdmin
                          ? "bg-openbook-900 text-white"
                          : "bg-openbook-100 text-openbook-700"
                      }`}
                    >
                      {user.role}
                    </span>
                  </td>
                  <td className="px-5 py-3.5">
                    <span
                      className={`rounded-full px-2.5 py-1 text-[11px] font-bold tracking-wider ${
                        user.status === "ACTIVE"
                          ? "bg-openbook-200 text-openbook-800"
                          : "bg-openbook-badge/15 text-openbook-badge"
                      }`}
                    >
                      {user.status}
                    </span>
                  </td>
                  <td className="px-5 py-3.5 text-right">
                    {/* The server refuses these two cases as well; the button
                        is hidden so nobody aims at a wall. */}
                    {isSelf || isAdmin ? (
                      <span className="text-sm text-openbook-400">—</span>
                    ) : user.status === "ACTIVE" ? (
                      <button
                        type="button"
                        onClick={() => void onSuspend(user.id)}
                        className="cursor-pointer text-sm font-semibold text-openbook-badge hover:underline"
                      >
                        Suspend
                      </button>
                    ) : (
                      <button
                        type="button"
                        onClick={() => void onActivate(user.id)}
                        className="cursor-pointer text-sm font-semibold text-openbook-600 hover:underline"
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
    </section>
  );
}
