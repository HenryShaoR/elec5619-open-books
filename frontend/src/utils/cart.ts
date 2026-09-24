import type { CartItem } from "../context/cartContext";
import type { BookResponse } from "../types/book";
import { getBookPriceInfo } from "./pricing";

export function getCartItemPrice(item: CartItem, book: BookResponse): number {
  if (item.selection) {
    return (item.selection.mode === "borrow" ? item.selection.rentPrice : item.selection.buyPrice) ?? 0;
  }
  return getBookPriceInfo(book).price ?? 0;
}
