import { useState, type FormEvent } from "react";
import { Link, useNavigate } from "react-router-dom";
import { Logo } from "../../components/Logo";
import { ApiError, login } from "../../api/auth";
import { useAuth } from "../../hooks/useAuth";

/**
 * A separate door into the same building.
 *
 * There is no separate admin credential: this posts to /api/auth/login like
 * the ordinary sign-in page does, and the account's role decides what happens
 * next. A second identity system would be a second thing to get wrong.
 */
export default function AdminSignInPage() {
  const navigate = useNavigate();
  const { signIn } = useAuth();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();

    if (!email.trim() || !password) {
      setError("Please enter both your email and password.");
      return;
    }

    setSubmitting(true);
    setError("");

    try {
      const user = await login({ email: email.trim(), password });
      signIn(user);

      if (user.role !== "ADMIN") {
        // The credentials were right, so they are signed in — just not here.
        setError("That account doesn't have admin access.");
        return;
      }
      navigate("/admin", { replace: true });
    } catch (failure) {
      setError(
        failure instanceof ApiError
          ? failure.message
          : "Something went wrong. Please try again.",
      );
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="flex min-h-screen flex-col items-center bg-openbook-50 px-6 py-10">
      <Logo className="justify-center" />

      <main className="mt-8 w-full max-w-[400px] rounded-2xl border border-openbook-line bg-white p-8 shadow-[0_4px_28px_rgba(24,54,16,0.06)] sm:p-10">
        <span className="inline-block rounded-full bg-openbook-100 px-3 py-1 text-[11px] font-bold tracking-[0.15em] text-openbook-700">
          ADMIN
        </span>
        <h1 className="mt-3 font-serif text-3xl font-bold tracking-tight text-openbook-900">
          Console sign in
        </h1>
        <p className="mt-2 text-[15px] text-openbook-500">
          Staff access to the catalogue and accounts
        </p>

        <form className="mt-7" onSubmit={handleSubmit} noValidate>
          <label
            htmlFor="email"
            className="block text-xs font-semibold tracking-wider text-openbook-600"
          >
            EMAIL
          </label>
          <input
            id="email"
            type="email"
            autoComplete="email"
            value={email}
            onChange={(event) => setEmail(event.target.value)}
            className="mt-2 w-full rounded-lg border border-openbook-line bg-openbook-50 px-4 py-2.5 text-[15px] text-openbook-900 focus:border-openbook-500 focus:ring-2 focus:ring-openbook-400/40 focus:outline-none"
          />

          <label
            htmlFor="password"
            className="mt-5 block text-xs font-semibold tracking-wider text-openbook-600"
          >
            PASSWORD
          </label>
          <div className="relative mt-2">
            <input
              id="password"
              type={showPassword ? "text" : "password"}
              autoComplete="current-password"
              value={password}
              onChange={(event) => setPassword(event.target.value)}
              className="w-full rounded-lg border border-openbook-line bg-openbook-50 px-4 py-2.5 pr-11 text-[15px] text-openbook-900 focus:border-openbook-500 focus:ring-2 focus:ring-openbook-400/40 focus:outline-none"
            />
            <button
              type="button"
              onClick={() => setShowPassword((visible) => !visible)}
              aria-label={showPassword ? "Hide password" : "Show password"}
              className="absolute top-1/2 right-3.5 -translate-y-1/2 cursor-pointer text-openbook-500 hover:text-openbook-600"
            >
              <svg
                width="19"
                height="19"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                strokeWidth="1.7"
                strokeLinecap="round"
                strokeLinejoin="round"
                aria-hidden="true"
              >
                <path d="M2 12s3.6-6.5 10-6.5S22 12 22 12s-3.6 6.5-10 6.5S2 12 2 12z" />
                <circle cx="12" cy="12" r="3" />
                {!showPassword && <path d="M4 20L20 4" />}
              </svg>
            </button>
          </div>

          {error && <p className="mt-4 text-sm font-medium text-openbook-badge">{error}</p>}

          <button
            type="submit"
            disabled={submitting}
            className="mt-7 w-full cursor-pointer rounded-lg bg-openbook-900 py-3 text-[15px] font-semibold text-white transition-colors hover:bg-openbook-800 disabled:cursor-not-allowed disabled:bg-openbook-400"
          >
            {submitting ? "Signing in…" : "Sign in to console"}
          </button>
        </form>

        <p className="mt-6 text-center text-sm text-openbook-500">
          Not staff?{" "}
          <Link to="/signin" className="font-bold text-openbook-900 hover:underline">
            Ordinary sign in
          </Link>
        </p>
      </main>
    </div>
  );
}
