import { useState, type FormEvent } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { Logo } from "../components/Logo";
import { ApiError, login } from "../api/auth";
import { useAuth } from "../hooks/useAuth";
import {Eye, EyeOff} from "lucide-react";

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
              { showPassword ?
                <EyeOff className="w-4 h-4"/> :
                <Eye className="w-4 h-4"/>
              }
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
