/** Field name -> validation message, as returned by AuthExceptionHandler. */
export type FieldErrors = Record<string, string>;

export class ApiError extends Error {
  readonly status: number;
  readonly fields: FieldErrors;
  readonly mfaTicket?: string;

  constructor(
    status: number,
    message: string,
    fields: FieldErrors = {},
    mfaTicket?: string,
  ) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.fields = fields;
    this.mfaTicket = mfaTicket;
  }
}

export interface RegisterPayload {
  username: string;
  email: string;
  code: string;
  password: string;
}

export interface LoginPayload {
  email: string;
  password: string;
  totpCode?: string;
  recoveryKey?: string;
}

export interface MfaLoginPayload {
  mfaTicket: string;
  totpCode?: string;
  recoveryKey?: string;
}

export interface TotpStatusResponse {
  enabled: boolean;
  updatedAt: string | null;
}

export interface TotpSetupResponse {
  secret: string;
  otpauthUrl: string;
  recoveryKey: string;
}

export interface TotpDisablePayload {
  recoveryKey?: string;
  code?: string;
}

export interface UserResponse {
  id: number;
  email: string;
  username: string;
  role: string;
  status: string;
  createdAt: string;
}

export async function send<T>(
  method: string,
  path: string,
  body?: unknown,
): Promise<T> {
  let response: Response;
  try {
    response = await fetch(path, {
      method,
      // The session lives in an HttpOnly cookie, so every call has to carry it.
      credentials: "include",
      headers:
        body === undefined ? undefined : { "Content-Type": "application/json" },
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch {
    // fetch only rejects when the request never got an answer.
    throw new ApiError(0, "Can't reach the server. Is the backend running?");
  }

  if (response.status === 204 || response.status === 202) {
    return undefined as T;
  }

  const payload = await response.json().catch(() => null);

  if (!response.ok) {
    throw new ApiError(
      response.status,
      payload?.message ?? "Something went wrong. Please try again.",
      payload?.fields ?? {},
      payload?.mfaTicket,
    );
  }

  return payload as T;
}

export function post<T>(path: string, body?: unknown): Promise<T> {
  return send<T>("POST", path, body);
}

/** Step 1 — ask the API to email a verification code. */
export function sendVerificationCode(email: string): Promise<void> {
  return post<void>("/api/auth/register/code", { email });
}

/** Step 2 — submit the code together with the new account's details. */
export function register(payload: RegisterPayload): Promise<UserResponse> {
  return post<UserResponse>("/api/auth/register", payload);
}

/**
 * Signs in with an email and password.
 *
 * A wrong password and an unregistered address both come back as 401 with
 * the same message — the API will not say which, so neither can the form.
 */
export function login(payload: LoginPayload): Promise<UserResponse> {
  return post<UserResponse>("/api/auth/login", payload);
}

/** Completes sign-in using an MFA ticket and 6-digit TOTP code or recovery key. */
export function loginMfa(payload: MfaLoginPayload): Promise<UserResponse> {
  return post<UserResponse>("/api/auth/login/mfa", payload);
}

/**
 * The account behind the session cookie.
 *
 * The cookie is HttpOnly, so this is the only way to find out who is signed
 * in after a reload — and the only way to learn that the hour ran out.
 * Rejects with a 401 ApiError when there is no live session.
 */
export function me(): Promise<UserResponse> {
  return send<UserResponse>("GET", "/api/auth/me");
}

export const fetchMe = me;

export interface ResetPasswordPayload {
  email: string;
  code: string;
  password: string;
}

/**
 * Step 1 of a reset — ask the API to email a code.
 *
 * Resolves the same way whether or not the address has an account: the API
 * will not say, so this cannot either.
 */
export function sendPasswordResetCode(email: string): Promise<void> {
  return post<void>("/api/auth/password/code", { email });
}

/** Step 2 — submit the code with the new password. */
export function resetPassword(payload: ResetPasswordPayload): Promise<void> {
  return post<void>("/api/auth/password/reset", payload);
}

/** Ends the session server-side; the cookie comes back cleared. */
export function logout(): Promise<void> {
  return post<void>("/api/auth/logout");
}

/** Fetches whether TOTP two-factor authentication is enabled for the current user. */
export function getTotpStatus(): Promise<TotpStatusResponse> {
  return send<TotpStatusResponse>("GET", "/api/auth/totp/status");
}

/** Generates a new TOTP secret, otpauth URL, and recovery key for the current user. */
export function setupTotp(): Promise<TotpSetupResponse> {
  return post<TotpSetupResponse>("/api/auth/totp/setup");
}

/** Verifies a 6-digit TOTP code and activates TOTP for the current user. */
export function verifyTotp(code: string): Promise<TotpStatusResponse> {
  return post<TotpStatusResponse>("/api/auth/totp/verify", { code });
}

/** Disables TOTP for the current user using either the recovery key or a current TOTP code. */
export function disableTotp(
  payload: TotpDisablePayload,
): Promise<TotpStatusResponse> {
  return post<TotpStatusResponse>("/api/auth/totp/disable", payload);
}
