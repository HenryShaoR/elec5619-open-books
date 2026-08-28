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

async function post<T>(path: string, body: unknown): Promise<T> {
  let response: Response;
  try {
    response = await fetch(path, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(body),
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
