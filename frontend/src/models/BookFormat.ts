export type FormatKey = "PAPER" | "EBOOK" | "AUDIOBOOK";
export type FormatFilterKey = "all" | "paper" | "ebook" | "audiobook";

/**
 * Base abstract class defining book format behavior and metadata.
 * Promotes OOP principles (polymorphism, encapsulation) and DRY code across storefront, cart, and reader views.
 */
export abstract class BookFormat {
  abstract readonly key: FormatKey;
  abstract readonly filterKey: Exclude<FormatFilterKey, "all">;
  abstract readonly label: string;
  abstract readonly isDigital: boolean;
  abstract readonly lengthLabel: string;
  abstract readonly badgeClass: string;
  abstract readonly consumptionVerb: string;
  abstract readonly ownedButtonText: string;

  /**
   * Returns the client-side consumption route (e.g. reader or audio player).
   */
  abstract getConsumptionRoute(editionId: number | string): string;

  /**
   * Formats a page count or audio duration into human-readable text.
   */
  formatLength(value?: number | null): string {
    if (value == null) return "—";
    return String(value);
  }
}

export class PaperFormat extends BookFormat {
  readonly key = "PAPER" as const;
  readonly filterKey = "paper" as const;
  readonly label: string = "Paperback";
  readonly isDigital = false;
  readonly lengthLabel = "Number of Pages";
  readonly badgeClass =
    "bg-stone-100 text-stone-800 border-stone-200 ring-1 ring-stone-200/70";
  readonly consumptionVerb = "Read";
  readonly ownedButtonText = "Read";

  getConsumptionRoute(): string {
    return "";
  }

  override formatLength(value?: number | null): string {
    if (value == null) return "—";
    return `${value} pages`;
  }
}

export class HardcoverFormat extends PaperFormat {
  override readonly label: string = "Hardcover";
}

export class EbookFormat extends BookFormat {
  readonly key = "EBOOK" as const;
  readonly filterKey = "ebook" as const;
  readonly label = "eBook";
  readonly isDigital = true;
  readonly lengthLabel = "Number of Pages";
  readonly badgeClass =
    "bg-sky-50 text-sky-800 ring-1 ring-sky-200/70 border-sky-300";
  readonly consumptionVerb = "Read";
  readonly ownedButtonText = "Read eBook";

  getConsumptionRoute(editionId: number | string): string {
    return `/read/${editionId}`;
  }

  override formatLength(value?: number | null): string {
    if (value == null) return "—";
    return `${value} pages`;
  }
}

export class AudiobookFormat extends BookFormat {
  readonly key = "AUDIOBOOK" as const;
  readonly filterKey = "audiobook" as const;
  readonly label = "Audiobook";
  readonly isDigital = true;
  readonly lengthLabel = "Duration";
  readonly badgeClass =
    "bg-purple-50 text-purple-800 ring-1 ring-purple-200/70 border-purple-300";
  readonly consumptionVerb = "Listen";
  readonly ownedButtonText = "Listen to Audiobook";

  /** Audiobooks play in the global floating player, not on a page. */
  getConsumptionRoute(): string {
    return "";
  }

  override formatLength(value?: number | null): string {
    if (value == null) return "—";
    if (value >= 60) {
      const hours = Math.floor(value / 60);
      const mins = value % 60;
      return mins > 0 ? `${hours}h ${mins}m` : `${hours}h`;
    }
    return `${value} mins`;
  }
}

/**
 * Registry and factory for BookFormat instances.
 */
export class BookFormats {
  private static readonly paper = new PaperFormat();
  private static readonly hardcover = new HardcoverFormat();
  private static readonly ebook = new EbookFormat();
  private static readonly audiobook = new AudiobookFormat();

  /**
   * Resolves a BookFormat instance from a raw bookType string.
   */
  static from(bookType?: string | null): BookFormat {
    if (!bookType) return BookFormats.paper;
    const normalized = bookType.trim().toUpperCase();
    if (normalized === "AUDIOBOOK") return BookFormats.audiobook;
    if (normalized === "EBOOK") return BookFormats.ebook;
    if (normalized === "HARDCOVER") return BookFormats.hardcover;
    return BookFormats.paper;
  }

  /**
   * Convenience helper to test whether a book type represents a digital asset.
   */
  static isDigital(bookType?: string | null): boolean {
    return BookFormats.from(bookType).isDigital;
  }

  /**
   * Type guard to check if a query parameter is a valid format filter.
   */
  static isValidFilter(filter?: string | null): filter is FormatFilterKey {
    return (
      filter === "all" ||
      filter === "paper" ||
      filter === "ebook" ||
      filter === "audiobook"
    );
  }

  /**
   * Returns all available filter options for the Storefront navigation bar.
   */
  static getFilterOptions(): { value: FormatFilterKey; label: string }[] {
    return [
      { value: "all", label: "All books" },
      { value: "paper", label: "Paper books" },
      { value: "ebook", label: "eBooks" },
      { value: "audiobook", label: "Audiobooks" },
    ];
  }
}
