/**
 * ISBN validation and conversion utilities.
 */

export function cleanIsbn(raw: string | null | undefined): string {
  if (!raw) return "";
  return raw.replace(/[-\s]/g, "").toUpperCase();
}

export function isValidIsbn10(raw: string | null | undefined): boolean {
  const cleaned = cleanIsbn(raw);
  if (!/^\d{9}[\dX]$/.test(cleaned)) return false;

  let sum = 0;
  for (let i = 0; i < 9; i++) {
    sum += parseInt(cleaned[i], 10) * (10 - i);
  }
  const lastChar = cleaned[9];
  sum += lastChar === "X" ? 10 : parseInt(lastChar, 10);
  return sum % 11 === 0;
}

export function isValidIsbn13(raw: string | null | undefined): boolean {
  const cleaned = cleanIsbn(raw);
  if (!/^\d{13}$/.test(cleaned)) return false;

  let sum = 0;
  for (let i = 0; i < 12; i++) {
    const digit = parseInt(cleaned[i], 10);
    sum += i % 2 === 0 ? digit : digit * 3;
  }
  const checkDigit = (10 - (sum % 10)) % 10;
  return checkDigit === parseInt(cleaned[12], 10);
}

/**
 * Checks whether an input string is a valid ISBN-10 or ISBN-13.
 */
export function isValidIsbn(raw: string | null | undefined): boolean {
  return isValidIsbn13(raw) || isValidIsbn10(raw);
}

/**
 * Converts a 10-digit ISBN into a 13-digit ISBN with "978" prefix and recalculated checksum.
 */
export function isbn10ToIsbn13(rawIsbn10: string): string {
  const cleaned = cleanIsbn(rawIsbn10);
  if (cleaned.length < 9) return cleaned;

  const core = cleaned.slice(0, 9);
  // ISBN-13 prefix "978": 9*1 + 7*3 + 8*1 = 38
  let sum = 38;
  for (let i = 0; i < 9; i++) {
    const digit = parseInt(core[i], 10);
    // At index i (0-based) in core, it corresponds to index 3+i in ISBN-13.
    // Index 3 is odd (weight 3), index 4 is even (weight 1), etc.
    const weight = i % 2 === 0 ? 3 : 1;
    sum += digit * weight;
  }
  const checkDigit = (10 - (sum % 10)) % 10;
  return `978${core}${checkDigit}`;
}

/**
 * Normalizes an ISBN: cleans it and converts ISBN-10 to ISBN-13.
 */
export function normalizeToIsbn13(raw: string | null | undefined): string {
  const cleaned = cleanIsbn(raw);
  if (isValidIsbn10(cleaned) || /^\d{9}[\dX]$/.test(cleaned)) {
    return isbn10ToIsbn13(cleaned);
  }
  return cleaned;
}
