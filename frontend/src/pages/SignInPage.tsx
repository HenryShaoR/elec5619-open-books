import { useState, type FormEvent } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { Logo } from "../components/Logo";
import { ApiError, login } from "../api/auth";
import { useAuth } from "../hooks/useAuth";

export default function SignInPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const { signIn } = useAuth();
  // Set by RegisterPage after a successful sign-up.
  const registered = (location.state as { registered?: string } | null)?.registered;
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
      // Staff signing in here land in the console rather than the shop —
      // there is one set of credentials, so this door has to route by role
      // too, not just the one at /admin/login.
      navigate(user.role === "ADMIN" ? "/admin" : "/", { replace: true });
    } catch (failure) {
      if (failure instanceof ApiError) {
        // 401 is deliberately vague about which half was wrong, so show the
        // server's wording rather than pointing at a field.
        setError(failure.fields.email ?? failure.message);
      } else {
        setError("Something went wrong. Please try again.");
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="flex min-h-screen flex-col items-center bg-white px-6 py-10">
      <Logo className="justify-center" />

      <main className="mt-8 w-full max-w-[400px] rounded-2xl border border-openbook-line bg-white p-8 shadow-[0_4px_28px_rgba(24,54,16,0.06)] sm:p-10">
        <h1 className="font-serif text-3xl font-bold tracking-tight text-openbook-900">Welcome back</h1>
        <p className="mt-2 text-[15px] text-openbook-500">Sign in to your reading account</p>

        {registered && (
          <p className="mt-5 rounded-lg bg-openbook-50 px-4 py-3 text-sm text-openbook-600">
            {registered}
          </p>
        )}

        <form className="mt-7" onSubmit={handleSubmit} noValidate>
          <label htmlFor="email" className="block text-xs font-semibold tracking-wider text-openbook-600">
            EMAIL
          </label>
          <input
            id="email"
            type="email"
            autoComplete="email"
            value={email}
            onChange={(event) => setEmail(event.target.value)}
            placeholder="you@example.com"
            className="mt-2 w-full rounded-lg border border-openbook-line bg-openbook-50 px-4 py-2.5 text-[15px] text-openbook-900 placeholder:text-openbook-500/60 focus:border-openbook-500 focus:ring-2 focus:ring-openbook-400/40 focus:outline-none"
          />

          <div className="mt-5 flex items-baseline justify-between">
            <label
              htmlFor="password"
              className="block text-xs font-semibold tracking-wider text-openbook-600"
            >
              PASSWORD
            </label>
            <Link
              to="/forgot-password"
              className="text-sm font-semibold text-openbook-600 hover:underline"
            >
              Forgot?
            </Link>
          </div>
          <div className="relative mt-2">
            <input
              id="password"
              type={showPassword ? "text" : "password"}
              autoComplete="current-password"
              value={password}
              onChange={(event) => setPassword(event.target.value)}
              placeholder="••••••••"
              className="w-full rounded-lg border border-openbook-line bg-openbook-50 px-4 py-2.5 pr-11 text-[15px] text-openbook-900 placeholder:text-openbook-500/60 focus:border-openbook-500 focus:ring-2 focus:ring-openbook-400/40 focus:outline-none"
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
            className="mt-7 w-full cursor-pointer rounded-lg bg-openbook-600 py-3 text-[15px] font-semibold text-white transition-colors hover:bg-openbook-700 disabled:cursor-not-allowed disabled:bg-openbook-400"
          >
            {submitting ? "Signing in…" : "Sign in"}
          </button>
        </form>

        <div className="my-6 flex items-center gap-3">
          <span className="h-px flex-1 bg-openbook-line" />
          <span className="text-sm text-openbook-500">or</span>
          <span className="h-px flex-1 bg-openbook-line" />
        </div>

        <button
          type="button"
          className="flex w-full cursor-pointer items-center justify-center gap-2.5 rounded-lg border border-openbook-line bg-openbook-50 py-2.5 text-[14px] font-medium text-openbook-900 transition-colors hover:bg-openbook-100"
        >
          <GoogleMark />
          Continue with Google
        </button>

        <p className="mt-6 text-center text-sm text-openbook-500">
          New to OpenBooks?{" "}
          <Link to="/register" className="font-bold text-openbook-900 hover:underline">
            Create an account
          </Link>
        </p>
      </main>
    </div>
  );
}

function GoogleMark() {
  return (
    <svg width="18" height="18" viewBox="0 0 48 48" aria-hidden="true">
      <path
        fill="#EA4335"
        d="M24 9.5c3.5 0 6.6 1.2 9 3.6l6.7-6.7C35.6 2.6 30.2.5 24 .5 14.6.5 6.5 5.9 2.6 13.7l7.8 6.1C12.3 14 17.6 9.5 24 9.5z"
      />
      <path
        fill="#4285F4"
        d="M46.5 24.5c0-1.6-.1-3.2-.4-4.7H24v9h12.7c-.5 3-2.2 5.5-4.7 7.2l7.5 5.8c4.4-4 7-10 7-17.3z"
      />
      <path
        fill="#FBBC05"
        d="M10.4 28.4c-.5-1.5-.8-3-.8-4.6s.3-3.1.8-4.6l-7.8-6.1C.9 16.2 0 20 0 23.8s.9 7.6 2.6 10.7l7.8-6.1z"
      />
      <path
        fill="#34A853"
        d="M24 47.5c6.2 0 11.5-2 15.3-5.5l-7.5-5.8c-2.1 1.4-4.8 2.2-7.8 2.2-6.4 0-11.7-4.5-13.6-10.5l-7.8 6.1C6.5 41.9 14.6 47.5 24 47.5z"
      />
    </svg>
  );
}
