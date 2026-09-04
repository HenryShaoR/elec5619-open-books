import { createContext } from "react";

export interface CartItem {
  bookId: string;
  quantity: number;
}

export interface CartValue {
  items: CartItem[];
  count: number;
  add: (bookId: string) => void;
  updateQuantity: (bookId: string, quantity: number) => void;
  remove: (bookId: string) => void;
  clear: () => void;
}

export const CartContext = createContext<CartValue | null>(null);
