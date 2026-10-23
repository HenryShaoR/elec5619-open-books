import { Link, Navigate, Outlet, useNavigate } from "react-router-dom";
import { Logo } from "../Logo";
import { useAuth } from "../../hooks/useAuth";

export default function AdminLayout() {
  const { user, signOut } = useAuth();
  const navigate = useNavigate();

  if (!user) return <Navigate to="/signin" replace />;
  if (user.role !== "ADMIN") return <Navigate to="/" replace />;

  return (
    <div className="min-h-screen bg-paper-50 text-openbook-900">
      <header className="sticky top-0 z-30 border-b border-openbook-line/80 bg-paper-50/85 backdrop-blur-md shadow-2xs">
        <div className="mx-auto flex max-w-[1800px] flex-wrap items-center justify-between gap-4 px-6 py-3.5 sm:px-10 lg:px-16">
          <div className="flex items-center gap-3">
            <Logo />
            <span className="chip bg-openbook-900 tracking-wider text-white">
              ADMIN CONSOLE
            </span>
          </div>

          <div className="flex items-center gap-4 text-sm">
            <Link
              to="/"
              className="text-openbook-700 hover:text-openbook-900 font-medium transition-colors"
            >
              Back to Store
            </Link>
            <span className="h-4 w-px bg-openbook-line" />
            <Link
              to="/profile"
              className="text-openbook-700 hover:text-openbook-900 font-medium transition-colors"
            >
              Personal Info
            </Link>
            <span className="h-4 w-px bg-openbook-line" />
            <span className="text-openbook-700 font-mono text-xs">
              {user.email}
            </span>
            <button
              type="button"
              onClick={() => {
                void signOut().then(() =>
                  navigate("/signin", { replace: true }),
                );
              }}
              className="btn btn-secondary px-3 py-1.5 text-xs"
            >
              Sign out
            </button>
          </div>
        </div>
      </header>

      <main className="mx-auto max-w-[1800px] px-6 py-10 sm:px-10 lg:px-16">
        <Outlet />
      </main>
    </div>
  );
}
