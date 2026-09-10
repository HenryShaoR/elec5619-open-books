import { useCallback, useMemo, useState, type ReactNode } from "react";
import { CartContext, type CartItem, type CartValue } from "./cartContext";

export function CartProvider({ children }: { children: ReactNode }) {
  const [items, setItems] = useState<CartItem[]>([
    { bookId: "project-hail-mary", quantity: 1 },
    { bookId: "educated", quantity: 1 },
  ]);

  const add = useCallback((bookId: string) => {
    setItems((current) => {
      const existing = current.find((item) => item.bookId === bookId);
      if (existing) {
        return current.map((item) =>
          item.bookId === bookId ? { ...item, quantity: item.quantity + 1 } : item,
        );
      }
      return [...current, { bookId, quantity: 1 }];
    });
  }, []);

  const updateQuantity = useCallback((bookId: string, quantity: number) => {
    setItems((current) =>
      current
        .map((item) =>
          item.bookId === bookId ? { ...item, quantity: Math.max(0, quantity) } : item,
        )
        .filter((item) => item.quantity > 0),
    );
  }, []);

  const remove = useCallback((bookId: string) => {
    setItems((current) => current.filter((item) => item.bookId !== bookId));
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
