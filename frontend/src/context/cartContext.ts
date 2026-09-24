import { createContext } from "react";

export interface CartItem {
  id: string;
  bookId: string;
  quantity: number;
  selection?: CartSelection;
}

export interface CartSelection {
  isNew: boolean;
  buyPrice: number | null;
  rentPrice: number | null;
  mode: "buy" | "borrow";
  stock: number;
}

export interface CartValue {
  items: CartItem[];
  count: number;
  add: (bookId: string, selection?: CartSelection) => void;
  updateQuantity: (itemId: string, quantity: number) => void;
  remove: (itemId: string) => void;
  clear: () => void;
}

export const CartContext = createContext<CartValue | null>(null);
