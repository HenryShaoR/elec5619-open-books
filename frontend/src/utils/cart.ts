import type { CartItem, CartSelection } from "../context/cartContext";
import type { BookResponse } from "../types/book";
import { getBookPriceInfo } from "./pricing";
import { groupAvailableCopies } from "./copies";
import { BookFormats } from "../models/BookFormat";

export function getDefaultCartSelection(
  book: Pick<BookResponse, "price" | "availableCopies"> & {
    bookType?: string | null;
  },
): CartSelection | undefined {
  if (BookFormats.isDigital(book.bookType)) {
    return book.price != null
      ? {
          isNew: false,
          buyPrice: Number(book.price),
          rentPrice: null,
          mode: "buy",
          stock: 1,
        }
      : undefined;
  }
  const price = getBookPriceInfo(book);
  const group = groupAvailableCopies(book.availableCopies).find(
    (copy) =>
      copy.isNew === !price.isUsed &&
      copy.buyPrice === price.price &&
      copy.buyPrice != null,
  );
  return group ? { ...group, stock: group.amount, mode: "buy" } : undefined;
}

export function matchesSelection(
  item: CartItem,
  bookId: string,
  selection: CartSelection,
) {
  return (
    item.bookId === bookId &&
    item.selection?.isNew === selection.isNew &&
    item.selection?.buyPrice === selection.buyPrice &&
    item.selection?.rentPrice === selection.rentPrice
  );
}

export function remainingStock(
  items: CartItem[],
  bookId: string,
  selection: CartSelection,
  excludeId?: string,
) {
  return Math.max(
    0,
    selection.stock -
      items.reduce(
        (total, item) =>
          item.id !== excludeId && matchesSelection(item, bookId, selection)
            ? total + item.quantity
            : total,
        0,
      ),
  );
}

export function getCartItemPrice(item: CartItem, book: BookResponse): number {
  if (item.selection) {
    return item.selection.buyPrice ?? 0;
  }
  return getBookPriceInfo(book).price ?? 0;
}
