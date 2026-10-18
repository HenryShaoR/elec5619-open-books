export interface PriceableBook {
  price?: number | null;
  borrowPrice?: number | null;
  availableCopies?: {
    isNew: boolean;
    buyPrice: number | null;
    rentPrice?: number | null;
  }[];
}

export interface BookPriceInfo {
  price: number | null;
  isUsed: boolean;
  displayPrice: string;
}

/**
 * Calculates the storefront display price and condition badge for a book:
 * 1. Lowest price among brand new copies (if any).
 * 2. Fallback to lowest price among used copies (with isUsed = true).
 * 3. Fallback to book's reference price or "—".
 */
export function getBookPriceInfo(book: PriceableBook): BookPriceInfo {
  const copies = book.availableCopies ?? [];

  const brandNewWithPrice = copies
    .filter((c) => c.isNew && c.buyPrice != null)
    .map((c) => Number(c.buyPrice));

  const usedWithPrice = copies
    .filter((c) => !c.isNew && c.buyPrice != null)
    .map((c) => Number(c.buyPrice));

  if (brandNewWithPrice.length > 0) {
    const positive = brandNewWithPrice.filter((p) => p > 0);
    const minPrice =
      positive.length > 0
        ? Math.min(...positive)
        : Math.min(...brandNewWithPrice);
    return {
      price: minPrice,
      isUsed: false,
      displayPrice: `$${minPrice.toFixed(2)}`,
    };
  }

  if (usedWithPrice.length > 0) {
    const positive = usedWithPrice.filter((p) => p > 0);
    const minPrice =
      positive.length > 0 ? Math.min(...positive) : Math.min(...usedWithPrice);
    return {
      price: minPrice,
      isUsed: true,
      displayPrice: `$${minPrice.toFixed(2)}`,
    };
  }

  if (book.price != null) {
    const priceNum = Number(book.price);
    return {
      price: priceNum,
      isUsed: false,
      displayPrice: `$${priceNum.toFixed(2)}`,
    };
  }

  if (book.borrowPrice != null) {
    const priceNum = Number(book.borrowPrice);
    return { price: priceNum, isUsed: false, displayPrice: `$${priceNum.toFixed(2)}` };
  }

  return {
    price: null,
    isUsed: false,
    displayPrice: "—",
  };
}
