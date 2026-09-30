/** Field name -> validation message, as returned by AuthExceptionHandler. */
export type FieldErrors = Record<string, string>;

export class ApiError extends Error {
  readonly status: number;
  readonly fields: FieldErrors;

  constructor(status: number, message: string, fields: FieldErrors = {}) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.fields = fields;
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
