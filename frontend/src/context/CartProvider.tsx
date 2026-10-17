import {
  useCallback,
  useEffect,
  useMemo,
  useState,
  type ReactNode,
} from "react";
import {
  CartContext,
  type CartItem,
  type CartSelection,
  type CartValue,
} from "./cartContext";
import { remainingStock } from "../utils/cart";

const STORAGE_KEY = "openbook.cart";

function readStoredCart(): CartItem[] {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    return raw ? (JSON.parse(raw) as CartItem[]) : [];
  } catch {
    return [];
  }
}

export function CartProvider({ children }: { children: ReactNode }) {
  const [items, setItems] = useState<CartItem[]>(readStoredCart);

  useEffect(() => {
    try {
      if (items.length > 0) {
        localStorage.setItem(STORAGE_KEY, JSON.stringify(items));
      } else {
        localStorage.removeItem(STORAGE_KEY);
      }
    } catch {
      // Ignore
    }
  }, [items]);

  const add = useCallback((bookId: string, selection?: CartSelection) => {
    if (
      selection &&
      (selection.buyPrice == null ||
        (selection.mode === "borrow" && selection.rentPrice == null))
    )
      return;
    const id = selection
      ? `${bookId}|${selection.isNew}|${selection.buyPrice}|${selection.rentPrice}|${selection.mode}`
      : bookId;
    setItems((current) => {
      if (
        selection?.mode === "borrow" &&
        current.some((item) => item.selection?.mode === "borrow")
      )
        return current;
      if (selection && remainingStock(current, bookId, selection) === 0)
        return current;
      const existing = current.find((item) => item.id === id);
      if (existing) {
        return current.map((item) =>
          item.id === id ? { ...item, quantity: item.quantity + 1 } : item,
        );
      }
      return [...current, { id, bookId, quantity: 1, selection }];
    });
  }, []);

  const updateQuantity = useCallback((itemId: string, quantity: number) => {
    setItems((current) =>
      current
        .map((item) =>
          item.id === itemId
            ? {
                ...item,
                quantity: Math.max(
                  0,
                  Math.min(
                    quantity,
                    item.selection?.mode === "borrow" ? 1 : Infinity,
                    item.selection
                      ? remainingStock(
                          current,
                          item.bookId,
                          item.selection,
                          item.id,
                        )
                      : Infinity,
                  ),
                ),
              }
            : item,
        )
        .filter((item) => item.quantity > 0),
    );
  }, []);

  const remove = useCallback((itemId: string) => {
    setItems((current) => current.filter((item) => item.id !== itemId));
  }, []);

  const clear = useCallback(() => {
    setItems([]);
  }, []);

  const value = useMemo<CartValue>(
    () => ({
      items,
      count: items.reduce((total, item) => total + item.quantity, 0),
      add,
      updateQuantity,
      remove,
      clear,
    }),
    [items, add, updateQuantity, remove, clear],
  );

  return <CartContext.Provider value={value}>{children}</CartContext.Provider>;
}
