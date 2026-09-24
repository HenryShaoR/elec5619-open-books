import { useCallback, useMemo, useState, type ReactNode } from "react";
import { CartContext, type CartItem, type CartSelection, type CartValue } from "./cartContext";

function remainingStock(items: CartItem[], bookId: string, selection: CartSelection, excludeId?: string) {
  return Math.max(0, selection.stock - items.reduce((total, item) =>
    item.id !== excludeId && item.bookId === bookId &&
    item.selection?.isNew === selection.isNew && item.selection?.buyPrice === selection.buyPrice && item.selection?.rentPrice === selection.rentPrice
      ? total + item.quantity : total, 0));
}

export function CartProvider({ children }: { children: ReactNode }) {
  const [items, setItems] = useState<CartItem[]>([]);

  const add = useCallback((bookId: string, selection?: CartSelection) => {
    if (selection && (selection.mode === "borrow" ? selection.rentPrice : selection.buyPrice) == null) return;
    const id = selection ? `${bookId}|${selection.isNew}|${selection.buyPrice}|${selection.rentPrice}|${selection.mode}` : bookId;
    setItems((current) => {
      if (selection && remainingStock(current, bookId, selection) === 0) return current;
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
          item.id === itemId ? { ...item, quantity: Math.max(0, Math.min(quantity,
            item.selection ? remainingStock(current, item.bookId, item.selection, item.id) : Infinity)) } : item,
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
