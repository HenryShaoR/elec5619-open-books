/**
 * The rules the API enforces, mirrored here so a form rejects exactly what the
 * server would — no round trip to be told the password is too short.
 *
 * The browser cannot import the Java, so this file is the other half of a pair:
 * its counterpart is `auth/dto/PasswordRules.java`. Change one and change the
 * other, or the form and the API start disagreeing.
 */

/** Mirrors PasswordRules.PATTERN. */
const PASSWORD_PATTERN =
  /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[!-/:-@[-`{-~])[!-~]+$/;

/** Mirrors PasswordRules.MIN_LENGTH. */
const PASSWORD_MIN_LENGTH = 8;

/** Deliberately loose — the server's @Email is the one that decides. */
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

/** Shown under the password field, so the rules are readable before they bite. */
export const PASSWORD_HINT =
  "At least 8 characters, with an uppercase letter, a lowercase letter, a number and a symbol.";

/** The field error for a new password, or undefined when it passes. */
export function validatePassword(password: string): string | undefined {
  if (!password) return "Password is required";
  if (password.length < PASSWORD_MIN_LENGTH)
    return `Use at least ${PASSWORD_MIN_LENGTH} characters`;
  if (!PASSWORD_PATTERN.test(password)) {
    return "Needs an uppercase letter, a lowercase letter, a number and a symbol";
  }
  return undefined;
}

/** The field error for an email address, or undefined when it passes. */
export function validateEmail(email: string): string | undefined {
  if (!email.trim()) return "Email is required";
  if (!isValidEmail(email)) return "Enter a valid email address";
  return undefined;
}

/** Just the shape test, for the "send code" button's own precondition. */
export function isValidEmail(email: string): boolean {
  return EMAIL_PATTERN.test(email.trim());
}
