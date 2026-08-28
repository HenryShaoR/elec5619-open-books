import { useEffect, useState, type FormEvent, type ReactNode } from "react";
import { Link, useNavigate } from "react-router-dom";
import { Logo } from "../components/Logo";
import { ApiError, register, sendVerificationCode } from "../api/auth";

/**
 * One of each character class, over printable ASCII only (so no spaces and
 * nothing non-ASCII). Mirrors the @Pattern on the server's RegisterRequest,
 * so the form rejects exactly what the API would.
 */
const PASSWORD_PATTERN = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[!-/:-@[-`{-~])[!-~]+$/;
const PASSWORD_HINT =
  "At least 8 characters, with an uppercase letter, a lowercase letter, a number and a symbol.";
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const RESEND_SECONDS = 60;

type Fields = { username: string; email: string; code: string; password: string };
type Errors = Partial<Record<keyof Fields, string>>;

export default function RegisterPage() {
  const navigate = useNavigate();

  const [form, setForm] = useState<Fields>({ username: "", email: "", code: "", password: "" });
  const [errors, setErrors] = useState<Errors>({});
  const [formError, setFormError] = useState("");
  const [sendingCode, setSendingCode] = useState(false);
  const [cooldown, setCooldown] = useState(0);
  const [submitting, setSubmitting] = useState(false);
  const [showPassword, setShowPassword] = useState(false);

  useEffect(() => {
    if (cooldown <= 0) return;
    const timer = setTimeout(() => setCooldown((seconds) => seconds - 1), 1000);
    return () => clearTimeout(timer);
  }, [cooldown]);

  function update(field: keyof Fields, value: string) {
    setForm((current) => ({ ...current, [field]: value }));
    setErrors((current) => ({ ...current, [field]: undefined }));
    setFormError("");
  }

  function validate(): Errors {
    const next: Errors = {};

    const username = form.username.trim();
    if (!username) next.username = "Username is required";
    else if (username.length < 2) next.username = "Use at least 2 characters";
    else if (username.length > 100) next.username = "Use at most 100 characters";

    if (!form.email.trim()) next.email = "Email is required";
    else if (!EMAIL_PATTERN.test(form.email.trim())) next.email = "Enter a valid email address";

    if (!form.code.trim()) next.code = "Enter the code we emailed you";
    else if (!/^\d{6}$/.test(form.code.trim())) next.code = "The code is 6 digits";

    if (!form.password) {
      next.password = "Password is required";
    } else if (form.password.length < 8) {
      next.password = "Use at least 8 characters";
    } else if (!PASSWORD_PATTERN.test(form.password)) {
      next.password = "Needs an uppercase letter, a lowercase letter, a number and a symbol";
    }

    return next;
  }

  async function handleSendCode() {
    const email = form.email.trim();
    if (!email || !EMAIL_PATTERN.test(email)) {
      setErrors((current) => ({ ...current, email: "Enter a valid email address first" }));
      return;
    }

    setSendingCode(true);
    setFormError("");

    try {
      await sendVerificationCode(email);
      setCooldown(RESEND_SECONDS);
    } catch (error) {
      if (error instanceof ApiError) {
        if (error.fields.email) setErrors((current) => ({ ...current, email: error.fields.email }));
        else setFormError(error.message);
      } else {
        setFormError("Couldn't send the code. Please try again.");
      }
    } finally {
      setSendingCode(false);
    }
  }

  async function handleSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();

    const found = validate();
    setErrors(found);
    if (Object.keys(found).length > 0) return;

    setSubmitting(true);
    setFormError("");

    try {
      await register({
        username: form.username.trim(),
        email: form.email.trim(),
        code: form.code.trim(),
        password: form.password,
      });
      navigate("/signin", {
        state: { registered: "Your account is ready. Sign in to start reading." },
      });
    } catch (error) {
      if (error instanceof ApiError) {
        // Field errors come back from bean validation; the rest is a message
        // such as an expired code or an address taken while filling the form.
        setErrors((current) => ({ ...current, ...(error.fields as Errors) }));
        setFormError(Object.keys(error.fields).length > 0 ? "" : error.message);
      } else {
        setFormError("Something went wrong. Please try again.");
      }
    } finally {
      setSubmitting(false);
    }
  }

  const codeButtonLabel = cooldown > 0 ? `Resend ${cooldown}s` : sendingCode ? "Sending…" : "Send code";

  return (
    <div className="flex min-h-screen flex-col items-center bg-white px-6 py-10">
      <Logo className="justify-center" />

      <main className="mt-8 w-full max-w-[440px] rounded-2xl border border-openbook-line bg-white p-8 shadow-[0_4px_28px_rgba(24,54,16,0.06)] sm:p-10">
        <h1 className="font-serif text-3xl font-bold tracking-tight text-openbook-900">
          Create your account
        </h1>
        <p className="mt-2 text-[15px] text-openbook-500">Join OpenBooks and start collecting books</p>

        <form className="mt-7" onSubmit={handleSubmit} noValidate>
          <Field label="EMAIL" htmlFor="email" error={errors.email}>
            <input
              id="email"
              type="email"
              autoComplete="email"
              value={form.email}
              onChange={(event) => update("email", event.target.value)}
              className={inputClass(errors.email)}
            />
          </Field>

          <Field label="VERIFICATION CODE" htmlFor="code" error={errors.code} className="mt-5">
            <div className="flex gap-2">
              <input
                id="code"
                type="text"
                inputMode="numeric"
                autoComplete="one-time-code"
                maxLength={6}
                value={form.code}
                onChange={(event) => update("code", event.target.value.replace(/\D/g, ""))}
                className={`${inputClass(errors.code)} tracking-[0.4em]`}
              />
              <button
                type="button"
                onClick={handleSendCode}
                disabled={sendingCode || cooldown > 0}
                className="shrink-0 cursor-pointer rounded-lg border border-openbook-600 px-4 text-[13px] font-semibold text-openbook-600 transition-colors hover:bg-openbook-100 disabled:cursor-not-allowed disabled:border-openbook-line disabled:text-openbook-400"
              >
                {codeButtonLabel}
              </button>
            </div>
          </Field>

          <Field label="USERNAME" htmlFor="username" error={errors.username} className="mt-5">
            <input
              id="username"
              type="text"
              autoComplete="username"
              value={form.username}
              onChange={(event) => update("username", event.target.value)}
              className={inputClass(errors.username)}
            />
          </Field>

          <Field label="PASSWORD" htmlFor="password" error={errors.password} className="mt-5">
            <div className="relative">
              <input
                id="password"
                type={showPassword ? "text" : "password"}
                autoComplete="new-password"
                value={form.password}
                onChange={(event) => update("password", event.target.value)}
                className={`${inputClass(errors.password)} pr-11`}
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
            {!errors.password && (
              <p className="mt-1.5 text-xs leading-relaxed text-openbook-500">{PASSWORD_HINT}</p>
            )}
          </Field>

          {formError && <p className="mt-5 text-sm font-medium text-openbook-badge">{formError}</p>}

          <button
            type="submit"
            disabled={submitting}
            className="mt-7 w-full cursor-pointer rounded-lg bg-openbook-600 py-3 text-[15px] font-semibold text-white transition-colors hover:bg-openbook-700 disabled:cursor-not-allowed disabled:bg-openbook-400"
          >
            {submitting ? "Creating account…" : "Create account"}
          </button>
        </form>

        <p className="mt-6 text-center text-sm text-openbook-500">
          Already have an account?{" "}
          <Link to="/signin" className="font-bold text-openbook-900 hover:underline">
            Sign in
          </Link>
        </p>
      </main>
    </div>
  );
}

function inputClass(error?: string) {
  return `w-full rounded-lg border bg-openbook-50 px-4 py-2.5 text-[15px] text-openbook-900 focus:ring-2 focus:outline-none ${
    error
      ? "border-openbook-badge focus:border-openbook-badge focus:ring-openbook-badge/30"
      : "border-openbook-line focus:border-openbook-500 focus:ring-openbook-400/40"
  }`;
}

function Field({
  label,
  htmlFor,
  error,
  className = "",
  children,
}: {
  label: string;
  htmlFor: string;
  error?: string;
  className?: string;
  children: ReactNode;
}) {
  return (
    <div className={className}>
      <label htmlFor={htmlFor} className="block text-xs font-semibold tracking-wider text-openbook-600">
        {label}
      </label>
      <div className="mt-2">{children}</div>
      {error && <p className="mt-1.5 text-xs font-medium text-openbook-badge">{error}</p>}
    </div>
  );
}
