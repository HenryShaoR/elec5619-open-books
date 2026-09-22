import type { AdminCopyResponse, GroupedCopy } from "../types/book";

/**
 * Groups identical physical copies by uploader, title, ISBN, condition, price, and availability.
 * This aggregates multiple single-copy records into an inventory count with all copy IDs preserved.
 */
export function groupCopies(copies: AdminCopyResponse[]): GroupedCopy[] {
  if (!copies || copies.length === 0) {
    return [];
  }

  const groups: Record<string, AdminCopyResponse[]> = {};
  for (const copy of copies) {
    const key = [
      copy.uploadedByEmail,
      copy.title,
      copy.isbn13 ?? "",
      copy.isNew,
      copy.buyPrice ?? "null",
      copy.rentPrice ?? "null",
      copy.available,
    ].join("|");

    if (!groups[key]) {
      groups[key] = [];
    }
    groups[key].push(copy);
  }

  return Object.values(groups).map((group) => ({
    ...group[0],
    amount: group.length,
    copyIds: group.map((c) => c.id),
  }));
}
