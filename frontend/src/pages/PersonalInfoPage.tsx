import { useEffect, useState, type FormEvent } from "react";
import { Navigate, useNavigate } from "react-router-dom";
import { QRCodeSVG } from "qrcode.react";
import {
  AlertCircle,
  ArrowLeft,
  ArrowRight,
  Calendar,
  Check,
  CheckCircle2,
  Copy,
  KeyRound,
  Mail,
  QrCode,
  User as UserIcon,
  X,
} from "lucide-react";
import { BackButton } from "../components/BackButton";
import { Loading } from "../components/Loading";
import { useAuth } from "../hooks/useAuth";
import {
  ApiError,
  disableTotp,
  fetchMe,
  getTotpStatus,
  setupTotp,
  verifyTotp,
  type TotpSetupResponse,
  type TotpStatusResponse,
  type UserResponse,
} from "../api/auth";

function formatDate(iso: string | null | undefined): string {
  if (!iso) return "—";
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return "—";
  return date.toLocaleDateString("en-AU", {
    year: "numeric",
    month: "long",
    day: "numeric",
  });
}

function initial(username: string): string {
  return Array.from(username.trim())[0] ?? "?";
}

type SetupStep = 1 | 2 | 3;

export default function PersonalInfoPage() {
  const navigate = useNavigate();
  const { user, signIn } = useAuth();
  const [profileUser, setProfileUser] = useState<UserResponse | null>(user);

  const [totpStatus, setTotpStatus] = useState<TotpStatusResponse | null>(null);
  const [loadingStatus, setLoadingStatus] = useState(true);

  // Setup modal state
  const [setupModalOpen, setSetupModalOpen] = useState(false);
  const [setupStep, setSetupStep] = useState<SetupStep>(1);
  const [setupData, setSetupData] = useState<TotpSetupResponse | null>(null);
  const [recoveryKeySaved, setRecoveryKeySaved] = useState(false);
  const [verifyCode, setVerifyCode] = useState("");

  // Disable modal state
  const [disableModalOpen, setDisableModalOpen] = useState(false);
  const [disableMode, setDisableMode] = useState<"recovery" | "code">(
    "recovery",
  );
  const [disableRecoveryKey, setDisableRecoveryKey] = useState("");
  const [disableCode, setDisableCode] = useState("");

  // Shared feedback state
  const [submitting, setSubmitting] = useState(false);
  const [modalError, setModalError] = useState("");
  const [pageError, setPageError] = useState("");
  const [successMessage, setSuccessMessage] = useState("");
  const [copiedField, setCopiedField] = useState<string | null>(null);

  // Synchronize profile data with the fresh authority from /api/auth/me
  useEffect(() => {
    let active = true;
    fetchMe()
      .then((fresh) => {
        if (active) {
          setProfileUser(fresh);
          signIn(fresh);
        }
      })
      .catch((err) => {
        if (!active) return;
        if (err instanceof ApiError && err.status === 401) {
          navigate("/signin", { replace: true });
        }
      });

    return () => {
      active = false;
    };
  }, [signIn, navigate]);

  useEffect(() => {
    let active = true;

    getTotpStatus()
      .then((status) => {
        if (active) {
          setTotpStatus(status);
        }
      })
      .catch((failure) => {
        if (!active) return;
        if (failure instanceof ApiError && failure.status === 401) {
          navigate("/signin", { replace: true });
          return;
        }
        setPageError("Failed to load two-factor authentication status.");
      })
      .finally(() => {
        if (active) {
          setLoadingStatus(false);
        }
      });

    return () => {
      active = false;
    };
  }, [navigate]);

  useEffect(() => {
    if (!setupModalOpen && !disableModalOpen) return;

    function handleKeyDown(event: KeyboardEvent) {
      if (event.key === "Escape" && !submitting) {
        setSetupModalOpen(false);
        setDisableModalOpen(false);
      }
    }

    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, [setupModalOpen, disableModalOpen, submitting]);

  if (!user) {
    return <Navigate to="/signin" replace />;
  }

  async function handleCopy(text: string, field: string) {
    try {
      await navigator.clipboard.writeText(text);
      setCopiedField(field);
      setTimeout(() => {
        setCopiedField((current) => (current === field ? null : current));
      }, 2000);
    } catch {
      // Clipboard API may not be available in some contexts
    }
  }

  async function handleOpenEnableModal() {
    setSubmitting(true);
    setPageError("");
    setModalError("");
    setSuccessMessage("");

    try {
      const response = await setupTotp();
      setSetupData(response);
      setSetupStep(1);
      setRecoveryKeySaved(false);
      setVerifyCode("");
      setSetupModalOpen(true);
    } catch (failure) {
      if (failure instanceof ApiError) {
        setPageError(failure.message);
      } else {
        setPageError("Failed to start TOTP setup. Please try again.");
      }
    } finally {
      setSubmitting(false);
    }
  }

  function handleOpenDisableModal() {
    setPageError("");
    setModalError("");
    setSuccessMessage("");
    setDisableMode("recovery");
    setDisableRecoveryKey("");
    setDisableCode("");
    setDisableModalOpen(true);
  }

  function handleCloseSetupModal() {
    if (submitting) return;
    setSetupModalOpen(false);
    setSetupData(null);
    setVerifyCode("");
    setModalError("");
  }

  function handleCloseDisableModal() {
    if (submitting) return;
    setDisableModalOpen(false);
    setDisableRecoveryKey("");
    setDisableCode("");
    setModalError("");
  }

  async function handleVerifySetup(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!verifyCode.trim()) {
      setModalError(
        "Please enter the 6-digit code from your authenticator app.",
      );
      return;
    }

    setSubmitting(true);
    setModalError("");

    try {
      const updated = await verifyTotp(verifyCode.trim());
      setTotpStatus(updated);
      setSetupModalOpen(false);
      setSetupData(null);
      setVerifyCode("");
      setSuccessMessage(
        "Two-factor authentication (TOTP) has been enabled for your account.",
      );
    } catch (failure) {
      if (failure instanceof ApiError) {
        setModalError(failure.message);
      } else {
        setModalError("Failed to verify code. Please try again.");
      }
    } finally {
      setSubmitting(false);
    }
  }

  async function handleDisableTotp(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();

    if (disableMode === "recovery" && !disableRecoveryKey.trim()) {
      setModalError("Please enter your recovery key to disable TOTP.");
      return;
    }
    if (disableMode === "code" && !disableCode.trim()) {
      setModalError(
        "Please enter your 6-digit authenticator code to disable TOTP.",
      );
      return;
    }

    setSubmitting(true);
    setModalError("");

    try {
      const updated = await disableTotp(
        disableMode === "recovery"
          ? { recoveryKey: disableRecoveryKey.trim() }
          : { code: disableCode.trim() },
      );
      setTotpStatus(updated);
      setDisableModalOpen(false);
      setDisableRecoveryKey("");
      setDisableCode("");
      setSuccessMessage(
        "Two-factor authentication (TOTP) has been disabled for your account.",
      );
    } catch (failure) {
      if (failure instanceof ApiError) {
        setModalError(failure.message);
      } else {
        setModalError("Failed to disable TOTP. Please try again.");
      }
    } finally {
      setSubmitting(false);
    }
  }

  const isTotpEnabled = Boolean(totpStatus?.enabled);

  return (
    <main className="mx-auto max-w-3xl px-6 py-8 sm:px-10">
      <div className="mb-8 border-b border-openbook-line/80 pb-6">
        <BackButton to={user.role === "ADMIN" ? "/admin" : undefined} />
        <div className="mt-4">
          <h1 className="mt-1 font-serif text-3xl font-bold tracking-tight text-openbook-900 sm:text-4xl">
            Personal Information
          </h1>
        </div>
      </div>

      {successMessage && (
        <div className="mb-6 flex items-start gap-2.5 rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-3 text-sm text-emerald-800">
          <CheckCircle2
            className="mt-0.5 h-4 w-4 shrink-0 text-emerald-600"
            aria-hidden="true"
          />
          <span>{successMessage}</span>
        </div>
      )}

      {pageError && (
        <div className="mb-6 flex items-start gap-2.5 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm font-medium text-red-700">
          <AlertCircle className="mt-0.5 h-4 w-4 shrink-0" aria-hidden="true" />
          <span>{pageError}</span>
        </div>
      )}

      {/* Top-to-bottom vertical list of personal information */}
      <section className="surface-card overflow-hidden rounded-2xl shadow-card">
        {/* Profile Header Row */}
        <div className="flex items-center gap-4 border-b border-openbook-line bg-paper-50/60 px-6 py-5 sm:px-8">
          <div className="flex h-12 w-12 shrink-0 items-center justify-center rounded-full bg-openbook-600 font-serif text-xl font-bold text-white uppercase shadow-xs">
            {initial((profileUser ?? user).username)}
          </div>
          <div className="min-w-0">
            <h2 className="truncate font-serif text-lg font-bold text-openbook-900">
              {(profileUser ?? user).username}
            </h2>
            <p className="truncate text-xs text-openbook-600">
              {(profileUser ?? user).email}
            </p>
          </div>
        </div>

        {/* Vertical Info List Rows */}
        <dl className="divide-y divide-openbook-line text-sm">
          {/* Row 1: Username */}
          <div className="flex flex-col gap-1 px-6 py-4 sm:flex-row sm:items-center sm:justify-between sm:px-8">
            <dt className="flex items-center gap-2.5 font-medium text-openbook-600">
              <UserIcon className="h-4 w-4 shrink-0 text-openbook-500" />
              Username
            </dt>
            <dd className="font-semibold text-openbook-900">
              {(profileUser ?? user).username}
            </dd>
          </div>

          {/* Row 2: Email */}
          <div className="flex flex-col gap-1 px-6 py-4 sm:flex-row sm:items-center sm:justify-between sm:px-8">
            <dt className="flex items-center gap-2.5 font-medium text-openbook-600">
              <Mail className="h-4 w-4 shrink-0 text-openbook-500" />
              Email Address
            </dt>
            <dd className="font-semibold text-openbook-900">
              {(profileUser ?? user).email}
            </dd>
          </div>

          {/* Row 3: Account Status */}
          <div className="flex flex-col gap-1 px-6 py-4 sm:flex-row sm:items-center sm:justify-between sm:px-8">
            <dt className="flex items-center gap-2.5 font-medium text-openbook-600">
              <CheckCircle2 className="h-4 w-4 shrink-0 text-openbook-500" />
              Account Status
            </dt>
            <dd>
              <span className="chip bg-emerald-50 text-emerald-700 ring-1 ring-emerald-200">
                {(profileUser ?? user).status}
              </span>
            </dd>
          </div>

          {/* Row 4: Member Since */}
          <div className="flex flex-col gap-1 px-6 py-4 sm:flex-row sm:items-center sm:justify-between sm:px-8">
            <dt className="flex items-center gap-2.5 font-medium text-openbook-600">
              <Calendar className="h-4 w-4 shrink-0 text-openbook-500" />
              Member Since
            </dt>
            <dd className="font-semibold text-openbook-900">
              {formatDate((profileUser ?? user).createdAt)}
            </dd>
          </div>

          {/* Row 5: Two-Factor Authentication (TOTP) */}
          <div className="flex flex-col gap-3 px-6 py-4 sm:flex-row sm:items-center sm:justify-between sm:px-8">
            <dt className="flex items-center gap-2.5 font-medium text-openbook-600">
              <QrCode className="h-4 w-4 shrink-0 text-openbook-500" />
              <div>
                <span className="text-openbook-900 font-semibold">
                  Two-Factor Authentication
                </span>
                <p className="text-xs font-normal text-openbook-500">
                  {loadingStatus
                    ? "Loading MFA status..."
                    : isTotpEnabled
                      ? "MFA is enabled for your account."
                      : "Enable MFA to add an extra layer of security to your account."}
                </p>
              </div>
            </dt>

            <dd className="flex items-center">
              {loadingStatus ? (
                <Loading
                  size="sm"
                  className="flex items-center gap-2 text-xs text-openbook-500"
                  message="Loading..."
                />
              ) : isTotpEnabled ? (
                <button
                  type="button"
                  disabled={submitting}
                  onClick={handleOpenDisableModal}
                  className="btn btn-secondary border-red-200 text-red-700 hover:bg-red-50 px-4 py-1.5 text-xs font-semibold"
                >
                  Disable
                </button>
              ) : (
                <button
                  type="button"
                  disabled={submitting}
                  onClick={() => void handleOpenEnableModal()}
                  className="btn btn-primary px-4 py-1.5 text-xs"
                >
                  {submitting ? "Loading…" : "Enable"}
                </button>
              )}
            </dd>
          </div>
        </dl>
      </section>

      {/* Step-by-Step Setup Modal Popup */}
      {setupModalOpen && setupData && (
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="totp-setup-modal-title"
          className="fixed inset-0 z-50 flex items-center justify-center p-4"
        >
          <div
            className="fixed inset-0 bg-black/40 backdrop-blur-xs transition-opacity"
            onClick={handleCloseSetupModal}
          />

          <div className="surface-card relative z-10 flex max-h-[90vh] w-full max-w-lg flex-col overflow-y-auto rounded-2xl p-6 shadow-pop sm:p-8">
            <button
              type="button"
              onClick={handleCloseSetupModal}
              disabled={submitting}
              aria-label="Close modal"
              className="absolute top-4 right-4 inline-flex h-8 w-8 cursor-pointer items-center justify-center rounded-lg text-openbook-400 transition-colors hover:bg-paper-100 hover:text-openbook-700 disabled:opacity-50"
            >
              <X className="h-4 w-4" />
            </button>

            {/* Modal Header & Step Progress */}
            <div className="pr-8">
              <p className="eyebrow">Step {setupStep} of 3</p>
              <h2
                id="totp-setup-modal-title"
                className="mt-1 font-serif text-xl font-bold text-openbook-900"
              >
                {setupStep === 1 && "Scan QR Code"}
                {setupStep === 2 && "Save Your Recovery Key"}
                {setupStep === 3 && "Verify & Activate TOTP"}
              </h2>
            </div>

            {/* Step Indicator Bar */}
            <div className="mt-4 grid grid-cols-3 gap-2">
              {[1, 2, 3].map((step) => (
                <div
                  key={step}
                  className={`h-1.5 rounded-full transition-colors ${
                    step <= setupStep ? "bg-openbook-700" : "bg-openbook-line"
                  }`}
                />
              ))}
            </div>

            {modalError && (
              <p className="mt-4 flex items-start gap-2.5 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm font-medium text-red-700">
                <AlertCircle
                  className="mt-0.5 h-4 w-4 shrink-0"
                  aria-hidden="true"
                />
                <span>{modalError}</span>
              </p>
            )}

            {/* STEP 1: Scan QR Code */}
            {setupStep === 1 && (
              <div className="mt-5 flex flex-1 flex-col justify-between gap-5">
                <div className="space-y-5">
                  <p className="text-sm text-openbook-600">
                    Open your authenticator app (such as Google Authenticator,
                    Authy, 1Password, or Apple Passwords) and scan this QR code:
                  </p>

                  <div className="flex flex-col items-center rounded-xl bg-paper-50 p-5 ring-1 ring-openbook-line">
                    <div className="rounded-xl bg-white p-3 shadow-xs ring-1 ring-openbook-line">
                      <QRCodeSVG
                        value={setupData.otpauthUrl}
                        size={180}
                        level="M"
                        includeMargin
                      />
                    </div>

                    <div className="mt-4 w-full">
                      <span className="block text-[11px] font-semibold tracking-wider text-openbook-600 uppercase">
                        Or enter secret key manually
                      </span>
                      <div className="mt-1 flex items-center justify-between gap-2 rounded-lg bg-white px-3 py-2 ring-1 ring-openbook-line">
                        <code className="truncate font-mono text-xs font-semibold text-openbook-900">
                          {setupData.secret}
                        </code>
                        <button
                          type="button"
                          onClick={() =>
                            void handleCopy(setupData.secret, "secret")
                          }
                          className="inline-flex shrink-0 cursor-pointer items-center gap-1 rounded px-2 py-1 text-xs font-semibold text-openbook-700 hover:bg-paper-100"
                        >
                          {copiedField === "secret" ? (
                            <>
                              <Check className="h-3.5 w-3.5 text-emerald-600" />
                              Copied
                            </>
                          ) : (
                            <>
                              <Copy className="h-3.5 w-3.5" />
                              Copy
                            </>
                          )}
                        </button>
                      </div>
                    </div>
                  </div>
                </div>

                <div className="flex items-center justify-end gap-3 pt-2">
                  <button
                    type="button"
                    onClick={handleCloseSetupModal}
                    className="btn btn-secondary px-4 py-2 text-xs"
                  >
                    Cancel
                  </button>
                  <button
                    type="button"
                    onClick={() => {
                      setModalError("");
                      setSetupStep(2);
                    }}
                    className="btn btn-primary inline-flex items-center gap-1.5 px-5 py-2 text-xs"
                  >
                    Next: Recovery Key
                    <ArrowRight className="h-3.5 w-3.5" />
                  </button>
                </div>
              </div>
            )}

            {/* STEP 2: Save Recovery Key (Before Entering TOTP Code) */}
            {setupStep === 2 && (
              <div className="mt-5 flex flex-1 flex-col justify-between gap-5">
                <div className="space-y-5">
                  <p className="text-sm text-openbook-600">
                    Before activating TOTP, please copy and save your recovery
                    key. You will need this key to recover or disable TOTP if
                    you ever lose access to your authenticator device.
                  </p>

                  <div className="rounded-xl border border-amber-300 bg-amber-50/90 p-5">
                    <div className="flex items-center gap-2 text-xs font-bold tracking-wider text-amber-900 uppercase">
                      <KeyRound className="h-4 w-4 text-amber-700" />
                      Recovery / Disable Key
                    </div>

                    <div className="mt-3 flex items-center justify-between gap-2 rounded-lg bg-white px-3.5 py-3 ring-1 ring-amber-300">
                      <code className="font-mono text-base font-bold tracking-wider text-openbook-900">
                        {setupData.recoveryKey}
                      </code>
                      <button
                        type="button"
                        onClick={() => {
                          void handleCopy(setupData.recoveryKey, "recoveryKey");
                          setRecoveryKeySaved(true);
                        }}
                        className="inline-flex shrink-0 cursor-pointer items-center gap-1.5 rounded-md bg-paper-100 px-3 py-1.5 text-xs font-semibold text-openbook-800 transition-colors hover:bg-paper-200"
                      >
                        {copiedField === "recoveryKey" ? (
                          <>
                            <Check className="h-3.5 w-3.5 text-emerald-600" />
                            Copied
                          </>
                        ) : (
                          <>
                            <Copy className="h-3.5 w-3.5" />
                            Copy Key
                          </>
                        )}
                      </button>
                    </div>
                  </div>

                  <label className="flex cursor-pointer items-start gap-2.5 rounded-xl bg-paper-50 p-3.5 text-xs font-medium text-openbook-800 ring-1 ring-openbook-line">
                    <input
                      type="checkbox"
                      checked={recoveryKeySaved}
                      onChange={(event) =>
                        setRecoveryKeySaved(event.target.checked)
                      }
                      className="mt-0.5 h-4 w-4 rounded border-openbook-line text-openbook-700 focus:ring-openbook-500"
                    />
                    <span>
                      I have copied and saved my recovery key in a safe place.
                    </span>
                  </label>
                </div>

                <div className="flex items-center justify-between gap-3 pt-2">
                  <button
                    type="button"
                    onClick={() => {
                      setModalError("");
                      setSetupStep(1);
                    }}
                    className="btn btn-secondary inline-flex items-center gap-1.5 px-4 py-2 text-xs"
                  >
                    <ArrowLeft className="h-3.5 w-3.5" />
                    Back
                  </button>

                  <button
                    type="button"
                    disabled={!recoveryKeySaved}
                    onClick={() => {
                      setModalError("");
                      setSetupStep(3);
                    }}
                    className="btn btn-primary inline-flex items-center gap-1.5 px-5 py-2 text-xs disabled:cursor-not-allowed disabled:opacity-50"
                  >
                    Next: Verify Code
                    <ArrowRight className="h-3.5 w-3.5" />
                  </button>
                </div>
              </div>
            )}

            {/* STEP 3: Enter 6-Digit TOTP Code to Confirm & Activate */}
            {setupStep === 3 && (
              <form
                onSubmit={handleVerifySetup}
                className="mt-5 flex flex-1 flex-col justify-between gap-5"
                noValidate
              >
                <div className="space-y-5">
                  <p className="text-sm text-openbook-600">
                    Enter the 6-digit verification code from your authenticator
                    app to confirm and activate Two-Factor Authentication.
                  </p>

                  <div>
                    <label
                      htmlFor="verifyTotpCode"
                      className="field-label text-xs tracking-wider text-openbook-700"
                    >
                      6-DIGIT AUTHENTICATOR CODE
                    </label>
                    <input
                      id="verifyTotpCode"
                      type="text"
                      inputMode="numeric"
                      autoComplete="one-time-code"
                      autoFocus
                      maxLength={6}
                      value={verifyCode}
                      onChange={(event) =>
                        setVerifyCode(event.target.value.replace(/\D/g, ""))
                      }
                      placeholder="000000"
                      className="field-input py-2.5 text-center font-mono text-lg tracking-[0.35em]"
                    />
                  </div>
                </div>

                <div className="flex items-center justify-between gap-3 pt-2">
                  <button
                    type="button"
                    disabled={submitting}
                    onClick={() => {
                      setModalError("");
                      setSetupStep(2);
                    }}
                    className="btn btn-secondary inline-flex items-center gap-1.5 px-4 py-2 text-xs"
                  >
                    <ArrowLeft className="h-3.5 w-3.5" />
                    Back
                  </button>

                  <button
                    type="submit"
                    disabled={submitting}
                    className="btn btn-primary px-5 py-2 text-xs"
                  >
                    {submitting ? "Activating…" : "Verify & Activate"}
                  </button>
                </div>
              </form>
            )}
          </div>
        </div>
      )}

      {/* Disable TOTP Modal Popup */}
      {disableModalOpen && (
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="totp-disable-modal-title"
          className="fixed inset-0 z-50 flex items-center justify-center p-4"
        >
          <div
            className="fixed inset-0 bg-black/40 backdrop-blur-xs transition-opacity"
            onClick={handleCloseDisableModal}
          />

          <div className="surface-card relative z-10 flex max-h-[90vh] w-full max-w-lg flex-col overflow-y-auto rounded-2xl p-6 shadow-pop sm:p-8">
            <button
              type="button"
              onClick={handleCloseDisableModal}
              disabled={submitting}
              aria-label="Close modal"
              className="absolute top-4 right-4 inline-flex h-8 w-8 cursor-pointer items-center justify-center rounded-lg text-openbook-400 transition-colors hover:bg-paper-100 hover:text-openbook-700 disabled:opacity-50"
            >
              <X className="h-4 w-4" />
            </button>

            <div className="pr-8">
              <p className="eyebrow">Security Settings</p>
              <h2
                id="totp-disable-modal-title"
                className="mt-1 font-serif text-xl font-bold text-openbook-900"
              >
                Disable Two-Factor Authentication
              </h2>
              <p className="mt-1 text-xs text-openbook-600">
                Provide your recovery key or a current 6-digit authenticator
                code to turn off TOTP.
              </p>
            </div>

            <div className="mt-4 flex gap-2">
              <button
                type="button"
                onClick={() => {
                  setDisableMode("recovery");
                  setModalError("");
                }}
                className={`cursor-pointer rounded-lg px-3 py-1.5 text-xs font-semibold transition-colors ${
                  disableMode === "recovery"
                    ? "bg-openbook-800 text-white"
                    : "bg-paper-100 text-openbook-700 hover:bg-paper-200"
                }`}
              >
                Use Recovery Key
              </button>
              <button
                type="button"
                onClick={() => {
                  setDisableMode("code");
                  setModalError("");
                }}
                className={`cursor-pointer rounded-lg px-3 py-1.5 text-xs font-semibold transition-colors ${
                  disableMode === "code"
                    ? "bg-openbook-800 text-white"
                    : "bg-paper-100 text-openbook-700 hover:bg-paper-200"
                }`}
              >
                Use 6-Digit Code
              </button>
            </div>

            {modalError && (
              <p className="mt-4 flex items-start gap-2.5 rounded-xl border border-red-200 bg-red-50 px-4 py-3 text-sm font-medium text-red-700">
                <AlertCircle
                  className="mt-0.5 h-4 w-4 shrink-0"
                  aria-hidden="true"
                />
                <span>{modalError}</span>
              </p>
            )}

            <form
              onSubmit={handleDisableTotp}
              className="mt-5 flex flex-1 flex-col justify-between gap-5"
              noValidate
            >
              <div>
                {disableMode === "recovery" ? (
                  <div>
                    <label
                      htmlFor="disableRecoveryKey"
                      className="field-label text-xs tracking-wider text-openbook-700"
                    >
                      RECOVERY / DISABLE KEY
                    </label>
                    <input
                      id="disableRecoveryKey"
                      type="text"
                      autoFocus
                      value={disableRecoveryKey}
                      onChange={(event) =>
                        setDisableRecoveryKey(event.target.value)
                      }
                      placeholder="XXXX-XXXX-XXXX-XXXX"
                      className="field-input py-2.5 font-mono text-sm tracking-wider uppercase"
                    />
                  </div>
                ) : (
                  <div>
                    <label
                      htmlFor="disableTotpCode"
                      className="field-label text-xs tracking-wider text-openbook-700"
                    >
                      6-DIGIT AUTHENTICATOR CODE
                    </label>
                    <input
                      id="disableTotpCode"
                      type="text"
                      inputMode="numeric"
                      autoFocus
                      maxLength={6}
                      value={disableCode}
                      onChange={(event) =>
                        setDisableCode(event.target.value.replace(/\D/g, ""))
                      }
                      placeholder="000000"
                      className="field-input py-2.5 text-center font-mono text-lg tracking-[0.35em]"
                    />
                  </div>
                )}
              </div>

              <div className="flex items-center justify-end gap-3 pt-2">
                <button
                  type="button"
                  disabled={submitting}
                  onClick={handleCloseDisableModal}
                  className="btn btn-secondary px-4 py-2 text-xs"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={submitting}
                  className="btn bg-red-600 text-white hover:bg-red-700 px-5 py-2 text-xs font-semibold shadow-xs"
                >
                  {submitting ? "Disabling…" : "Disable TOTP"}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </main>
  );
}
