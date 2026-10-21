import { useEffect, useState, type FormEvent, type ReactNode } from "react";
import { Link, useNavigate } from "react-router-dom";
import { ApiError, register, sendVerificationCode } from "../api/auth";
import {
  isValidEmail,
  PASSWORD_HINT,
  validateEmail,
  validatePassword,
} from "../api/validation";
import { Eye, EyeOff } from "lucide-react";

const RESEND_SECONDS = 60;

type Fields = {
  username: string;
  email: string;
  code: string;
  password: string;
};
type Errors = Partial<Record<keyof Fields, string>>;

export default function RegisterPage() {
  const navigate = useNavigate();

  const [form, setForm] = useState<Fields>({
    username: "",
    email: "",
    code: "",
    password: "",
  });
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
    else if (username.length > 100)
      next.username = "Use at most 100 characters";

    const email = validateEmail(form.email);
    if (email) next.email = email;

    if (!form.code.trim()) next.code = "Enter the code we emailed you";
    else if (!/^\d{6}$/.test(form.code.trim()))
      next.code = "The code is 6 digits";

    const password = validatePassword(form.password);
    if (password) next.password = password;

    return next;
  }

  async function handleSendCode() {
    const email = form.email.trim();
    if (!isValidEmail(email)) {
      setErrors((current) => ({
        ...current,
        email: "Enter a valid email address first",
      }));
      return;
    }

    setSendingCode(true);
    setFormError("");

    try {
      await sendVerificationCode(email);
      setCooldown(RESEND_SECONDS);
    } catch (error) {
      if (error instanceof ApiError) {
        if (error.fields.email)
          setErrors((current) => ({ ...current, email: error.fields.email }));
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
        state: {
          registered: "Your account is ready. Sign in to start reading.",
        },
      });
    } catch (error) {
      if (error instanceof ApiError) {
        setErrors((current) => ({ ...current, ...(error.fields as Errors) }));
        setFormError(Object.keys(error.fields).length > 0 ? "" : error.message);
      } else {
        setFormError("Something went wrong. Please try again.");
      }
    } finally {
      setSubmitting(false);
    }
  }

  const codeButtonLabel =
    cooldown > 0
      ? `Resend ${cooldown}s`
      : sendingCode
        ? "Sending…"
        : "Send code";

  return (
    <main className="surface-card mt-8 w-full max-w-md rounded-2xl p-8 shadow-pop sm:p-10">
      <h1 className="font-serif text-3xl font-bold tracking-tight text-openbook-900">
        Create your account
      </h1>
      <p className="mt-2 text-sm text-openbook-600">
        Join OpenBooks and start collecting books
      </p>

      <form className="mt-7 space-y-5" onSubmit={handleSubmit} noValidate>
        <Field label="EMAIL" htmlFor="email" error={errors.email}>
          <input
            id="email"
            type="email"
            autoComplete="email"
            value={form.email}
            onChange={(event) => update("email", event.target.value)}
            className="field-input py-2.5 text-sm"
          />
        </Field>

        <Field label="VERIFICATION CODE" htmlFor="code" error={errors.code}>
          <div className="flex gap-2">
            <input
              id="code"
              type="text"
              inputMode="numeric"
              autoComplete="one-time-code"
              maxLength={6}
              value={form.code}
              onChange={(event) =>
                update("code", event.target.value.replace(/\D/g, ""))
              }
              className="field-input py-2.5 text-sm tracking-[0.4em]"
            />
            <button
              type="button"
              onClick={handleSendCode}
              disabled={sendingCode || cooldown > 0}
              className="btn btn-secondary shrink-0 px-3 py-2 text-xs font-semibold"
            >
              {codeButtonLabel}
            </button>
          </div>
        </Field>

        <Field label="USERNAME" htmlFor="username" error={errors.username}>
          <input
            id="username"
            type="text"
            autoComplete="username"
            value={form.username}
            onChange={(event) => update("username", event.target.value)}
            className="field-input py-2.5 text-sm"
          />
        </Field>

        <Field label="PASSWORD" htmlFor="password" error={errors.password}>
          <div className="relative">
            <input
              id="password"
              type={showPassword ? "text" : "password"}
              autoComplete="new-password"
              value={form.password}
              onChange={(event) => update("password", event.target.value)}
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
          {!errors.password && (
            <p className="mt-1.5 text-xs leading-relaxed text-openbook-500">
              {PASSWORD_HINT}
            </p>
          )}
        </Field>

        {formError && (
          <p className="mt-4 rounded-lg bg-red-50 p-2.5 text-xs font-medium text-red-600">
            {formError}
          </p>
        )}

        <button
          type="submit"
          disabled={submitting}
          className="btn btn-primary mt-2 w-full py-3 text-sm font-semibold"
        >
          {submitting ? "Creating account…" : "Create account"}
        </button>
      </form>

      <p className="mt-6 text-center text-sm text-openbook-600">
        Already have an account?{" "}
        <Link
          to="/signin"
          className="font-bold text-openbook-800 underline-offset-4 transition-colors hover:text-openbook-600 hover:underline"
        >
          Sign in
        </Link>
      </p>
    </main>
  );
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
      <label htmlFor={htmlFor} className="field-label text-xs tracking-wider">
        {label}
      </label>
      <div className="mt-1.5">{children}</div>
      {error && (
        <p className="mt-1.5 text-xs font-medium text-red-600">{error}</p>
      )}
    </div>
  );
}
