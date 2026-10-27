package elec5619_lab07_group02.bookStore.model;

import java.util.Locale;
import java.util.Optional;

/**
 * Predefined genre and category tags available for catalogue book editions.
 */
public enum BookTag {
	FICTION("Fiction"),
	NON_FICTION("Non-Fiction"),
	SCIENCE_FICTION("Science Fiction"),
	FANTASY("Fantasy"),
	MYSTERY("Mystery"),
	THRILLER("Thriller"),
	ROMANCE("Romance"),
	HORROR("Horror"),
	HISTORICAL("Historical"),
	BIOGRAPHY("Biography"),
	HISTORY("History"),
	SCIENCE("Science"),
	TECHNOLOGY("Technology"),
	SELF_HELP("Self-Help"),
	BUSINESS("Business"),
	PHILOSOPHY("Philosophy"),
	POETRY("Poetry"),
	YOUNG_ADULT("Young Adult"),
	CHILDREN("Children"),
	COMICS("Comics");

	private final String displayName;

	BookTag(String displayName) {
		this.displayName = displayName;
	}

	public String getDisplayName() {
		return displayName;
	}

	/**
	 * Looks up a tag by enum name (e.g. "SCIENCE_FICTION") or display name (e.g. "Science Fiction" or "Sci-Fi"),
	 * ignoring case, underscores, spaces, and hyphens.
	 */
	public static Optional<BookTag> fromString(String raw) {
		if (raw == null || raw.isBlank()) {
			return Optional.empty();
		}
		String clean = raw.trim().toUpperCase(Locale.ROOT).replaceAll("[\\s_-]+", "");
		for (BookTag tag : values()) {
			String tagClean = tag.name().replaceAll("[\\s_-]+", "");
			String displayClean = tag.displayName.toUpperCase(Locale.ROOT).replaceAll("[\\s_-]+", "");
			if (clean.equals(tagClean) || clean.equals(displayClean)) {
				return Optional.of(tag);
			}
		}
		// Common aliases
		if ("SCIFI".equals(clean)) {
			return Optional.of(SCIENCE_FICTION);
		}
		if ("YA".equals(clean)) {
			return Optional.of(YOUNG_ADULT);
		}
		if ("NONFICT".equals(clean)) {
			return Optional.of(NON_FICTION);
		}
		return Optional.empty();
	}
}

