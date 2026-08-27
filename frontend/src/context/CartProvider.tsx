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

  const value = useMemo<CartValue>(
    () => ({
      items,
      count: items.reduce((total, item) => total + item.quantity, 0),
      add,
    }),
    [items, add],
  );

  return <CartContext.Provider value={value}>{children}</CartContext.Provider>;
}
