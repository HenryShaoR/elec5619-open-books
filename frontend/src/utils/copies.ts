import type {
  AdminCopyResponse,
  BookResponse,
  GroupedCopy,
} from "../types/book";

/** Combine public inventory groups by condition and both prices, regardless of uploader. */
export function groupAvailableCopies(
  copies: BookResponse["availableCopies"] = [],
) {
  const groups = new Map<
    string,
    {
      isNew: boolean;
      buyPrice: number | null;
      rentPrice: number | null;
      amount: number;
    }
  >();
  for (const copy of copies) {
    if (copy.amount <= 0) continue;
    const buyPrice = copy.buyPrice == null ? null : Number(copy.buyPrice);
    const rentPrice = copy.rentPrice == null ? null : Number(copy.rentPrice);
    const key = `${copy.isNew}|${buyPrice}|${rentPrice}`;
    const existing = groups.get(key);
    if (existing) existing.amount += copy.amount;
    else
      groups.set(key, {
        isNew: copy.isNew,
        buyPrice,
        rentPrice,
        amount: copy.amount,
      });
  }
  return [...groups.values()].sort(
    (a, b) =>
      Number(b.isNew) - Number(a.isNew) ||
      (a.buyPrice ?? Infinity) - (b.buyPrice ?? Infinity),
  );
}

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
