import { useState, type FormEvent } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { ApiError, login } from "../api/auth";
import { useAuth } from "../hooks/useAuth";
import { AlertCircle, CheckCircle2, Eye, EyeOff } from "lucide-react";

export default function SignInPage() {
  const navigate = useNavigate();
  const location = useLocation();
  const { signIn } = useAuth();
  // Set by RegisterPage after a successful sign-up.
  const registered = (location.state as { registered?: string } | null)
    ?.registered;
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
    <main className="surface-card mt-8 w-full max-w-md rounded-2xl p-8 shadow-pop sm:p-10">
      <h1 className="font-serif text-3xl font-bold tracking-tight text-openbook-900">
        Welcome back
      </h1>
      <p className="mt-2 text-sm text-openbook-600">
        Sign in to your reading account
      </p>

      {registered && (
        <p className="mt-6 flex items-start gap-2.5 rounded-xl border border-openbook-200 bg-openbook-50 px-4 py-3 text-sm text-openbook-700">
          <CheckCircle2
            className="mt-0.5 h-4 w-4 shrink-0 text-openbook-500"
            aria-hidden="true"
          />
          <span>{registered}</span>
        </p>
      )}

      <form className="mt-7 space-y-5" onSubmit={handleSubmit} noValidate>
        <div>
          <label
            htmlFor="email"
            className="field-label text-xs tracking-wider text-openbook-700"
          >
            EMAIL
          </label>
          <input
            id="email"
            type="email"
            autoComplete="email"
            value={email}
            onChange={(event) => setEmail(event.target.value)}
            placeholder="you@example.com"
            className="field-input py-2.5 text-sm"
          />
        </div>

        <div>
          <div className="flex items-baseline justify-between">
            <label
              htmlFor="password"
              className="field-label text-xs tracking-wider text-openbook-700"
            >
              PASSWORD
            </label>
            <Link
              to="/forgot-password"
              className="mb-1.5 rounded text-xs font-semibold text-openbook-600 transition-colors hover:text-openbook-800 hover:underline"
            >
              Forgot?
            </Link>
          </div>
          <div className="relative">
            <input
              id="password"
              type={showPassword ? "text" : "password"}
              autoComplete="current-password"
              value={password}
              onChange={(event) => setPassword(event.target.value)}
              placeholder="••••••••"
              className="field-input py-2.5 pr-11 text-sm"
            />
            <button
              type="button"
              onClick={() => setShowPassword((visible) => !visible)}
              aria-label={showPassword ? "Hide password" : "Show password"}
              className="absolute top-1/2 right-2 flex h-8 w-8 -translate-y-1/2 cursor-pointer items-center justify-center rounded-lg text-openbook-500 transition-colors hover:bg-paper-100 hover:text-openbook-700"
            >
              {showPassword ? (
                <EyeOff className="w-4 h-4" />
              ) : (
                <Eye className="w-4 h-4" />
              )}
            </button>
          </div>
        </div>

        {error && (
          <p className="flex items-start gap-2.5 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm font-medium text-red-700">
            <AlertCircle
              className="mt-0.5 h-4 w-4 shrink-0"
              aria-hidden="true"
            />
            <span>{error}</span>
          </p>
        )}

        <button
          type="submit"
          disabled={submitting}
          className="btn btn-primary mt-2 w-full py-3 text-sm"
        >
          {submitting ? "Signing in…" : "Sign in"}
        </button>
      </form>

      <div className="my-6 flex items-center gap-3">
        <span className="h-px flex-1 bg-openbook-line" />
        <span className="text-xs font-medium tracking-wider text-openbook-500 uppercase">
          or
        </span>
        <span className="h-px flex-1 bg-openbook-line" />
      </div>

      <p className="text-center text-sm text-openbook-600">
        New to OpenBooks?{" "}
        <Link
          to="/register"
          className="font-bold text-openbook-800 underline-offset-4 transition-colors hover:text-openbook-600 hover:underline"
        >
          Create an account
        </Link>
      </p>
    </main>
  );
}
