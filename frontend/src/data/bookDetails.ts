import { BOOKS } from "./books";
import type { Book } from "../types/book";

export interface BookReview {
  id: string;
  author: string;
  rating: number;
  date: string;
  title: string;
  content: string;
  verified: boolean;
  likes: number;
}

export interface BookDetailInfo {
  synopsis: string[];
  isbn13: string;
  pages: number;
  publisher: string;
  language: string;
  dimensions: string;
  weight: string;
  quote?: {
    text: string;
    source: string;
  };
  reviews: BookReview[];
}

const COMMON_REVIEWS: BookReview[] = [
  {
    id: "rev-1",
    author: "Eleanor Vance",
    rating: 5,
    date: "August 24, 2024",
    title: "An unforgettable literary achievement",
    content:
      "Could not put this down from the first chapter. The voice is completely distinctive and the emotional resonance stayed with me for weeks after finishing.",
    verified: true,
    likes: 38,
  },
  {
    id: "rev-2",
    author: "Marcus Chen",
    rating: 5,
    date: "July 12, 2024",
    title: "Masterful storytelling and pacing",
    content:
      "The characters felt wonderfully real and complex. Every chapter felt intentional and propelling. Highly recommend to anyone looking for their next great read.",
    verified: true,
    likes: 19,
  },
  {
    id: "rev-3",
    author: "Sarah Jenkins",
    rating: 4,
    date: "June 03, 2024",
    title: "Thought-provoking and beautifully written",
    content:
      "A rich narrative with so many layered themes. A couple of moments in the middle slowed down slightly, but the climax and resolution were utterly magnificent.",
    verified: true,
    likes: 7,
  },
];

export const BOOK_DETAILS_MAP: Record<string, BookDetailInfo> = {
  james: {
    isbn13: "978-0-385-55036-9",
    pages: 320,
    publisher: "Doubleday",
    language: "English",
    dimensions: "6.2 x 1.1 x 9.3 inches",
    weight: "1.15 lbs",
    quote: {
      text: "A masterpiece that will stand alongside the very works it converses with.",
      source: "The New York Times Book Review",
    },
    synopsis: [
      "A brilliant, action-packed reimagining of Adventures of Huckleberry Finn, both harrowing and darkly humorous, told from the perspective of the enslaved Jim.",
      "When the enslaved Jim overhears that he is about to be sold to a man in New Orleans and separated from his wife and daughter forever, he decides to hide on nearby Jackson's Island until he can formulate a plan. Meanwhile, Huck Finn has faked his own death to escape his violent father.",
      "Thus begins the dangerous and now-legendary journey on the raft down the Mississippi River toward the elusive and promise-laden mouth of the Ohio River. An electric combination of subversion and tenderness, James stakes Everett's claim as one of our country's most vital writers.",
    ],
    reviews: [
      {
        id: "james-1",
        author: "Devon Reed",
        rating: 5,
        date: "September 02, 2024",
        title: "Percival Everett at the peak of his powers",
        content:
          "Jim's internal voice and mastery of language are astonishing. Reading this felt like uncovering an essential, previously silenced dimension of American literature.",
        verified: true,
        likes: 52,
      },
      ...COMMON_REVIEWS,
    ],
  },
  "atomic-habits": {
    isbn13: "978-0-7352-1129-2",
    pages: 320,
    publisher: "Avery / Penguin Random House",
    language: "English",
    dimensions: "6.3 x 1.1 x 9.2 inches",
    weight: "1.2 lbs",
    quote: {
      text: "An intensely practical book that provides a simple system to transform daily habits.",
      source: "Mark Manson, author of The Subtle Art of Not Giving a F*ck",
    },
    synopsis: [
      "No matter your goals, Atomic Habits offers a proven framework for improving—every day. James Clear, one of the world's leading experts on habit formation, reveals practical strategies that will teach you exactly how to form good habits, break bad ones, and master tiny behaviors that lead to remarkable results.",
      "If you're having trouble changing your habits, the problem isn't you. The problem is your system. Bad habits repeat themselves again and again not because you don't want to change, but because you have the wrong system for change.",
      "Here, you'll get a proven system that can take you to new heights. Clear is known for his ability to distill complex topics into simple behaviors that can be easily applied to daily life and work.",
    ],
    reviews: [
      {
        id: "ah-1",
        author: "Samantha Torres",
        rating: 5,
        date: "August 15, 2024",
        title: "Life-changing practical advice without the fluff",
        content:
          "I've read countless self-improvement books, but Atomic Habits is the only one where the 1% improvement mindset immediately stuck. Have been using the 2-minute rule daily.",
        verified: true,
        likes: 84,
      },
      ...COMMON_REVIEWS,
    ],
  },
  "lessons-in-chemistry": {
    isbn13: "978-0-385-54940-0",
    pages: 400,
    publisher: "Doubleday",
    language: "English",
    dimensions: "6.1 x 1.3 x 9.2 inches",
    weight: "1.3 lbs",
    quote: {
      text: "Original, witty, and unapologetic. Elizabeth Zott is an unforgettable heroine.",
      source: "Sunday Times",
    },
    synopsis: [
      "Chemist Elizabeth Zott is not your average woman. In fact, Elizabeth Zott would be the first to point out that there is no such thing as an average woman.",
      "It is the early 1960s and her all-male team at Hastings Research Institute takes a very unscientific view of equality. Except for one: Calvin Evans; the lonely, brilliant, Nobel–prize nominated grudge-holder who falls in love with of all things, her mind. True chemistry results.",
      "A few years later, Elizabeth Zott finds herself not only a single mother, but the reluctant star of America's most beloved cooking show Supper at Six. Elizabeth's unusual approach to cooking proves revolutionary.",
    ],
    reviews: COMMON_REVIEWS,
  },
  "the-women": {
    isbn13: "978-1-250-17863-3",
    pages: 480,
    publisher: "St. Martin's Press",
    language: "English",
    dimensions: "6.4 x 1.5 x 9.5 inches",
    weight: "1.5 lbs",
    quote: {
      text: "A tribute to the women who served, wept, and fought for recognition.",
      source: "Washington Post",
    },
    synopsis: [
      "Women can be heroes too. When twenty-year-old nursing student Frankie McGrath hears these words, it is a revelation. Raised in the sun-drenched, idyllic world of Southern California and sheltered by her conservative parents, she has always prided herself on doing the right thing.",
      "In 1965, the world is changing, and she suddenly dares to imagine a different path for her life. When her brother ships out to serve in Vietnam, she joins the Army Nurse Corps and follows his path.",
      "The Women is at once an intimate portrait of coming of age in a dangerous, divided nation and an epic tale of a country wrecked by war.",
    ],
    reviews: COMMON_REVIEWS,
  },
  "project-hail-mary": {
    isbn13: "978-0-593-13520-4",
    pages: 496,
    publisher: "Ballantine Books",
    language: "English",
    dimensions: "6.3 x 1.4 x 9.4 inches",
    weight: "1.4 lbs",
    quote: {
      text: "An unforgettable interstellar adventure filled with scientific ingenuity and heart.",
      source: "George R.R. Martin",
    },
    synopsis: [
      "Ryland Grace is the sole survivor on a desperate, last-chance mission—and if he fails, humanity and the earth itself are doomed.",
      "Except right now, he doesn't know that. He can't even remember his own name, let alone the nature of his assignment or how to complete it. All he knows is that he's been asleep for a very, very long time, and he's just been awakened to find himself millions of miles from home.",
      "Hurtling through space on this tiny ship, it's up to him to solve an extinction-level scientific mystery. And thanks to an unexpected ally, he just might have a chance.",
    ],
    reviews: COMMON_REVIEWS,
  },
};

export function getBookDetail(
  bookId: string,
): { book: Book; detail: BookDetailInfo } | null {
  const book = BOOKS.find((b) => b.id === bookId);
  if (!book) return null;

  const existingDetail = BOOK_DETAILS_MAP[bookId];
  if (existingDetail) {
    return { book, detail: existingDetail };
  }

  // Fallback realistic metadata for any book in the database
  const fallbackDetail: BookDetailInfo = {
    isbn13: `978-0-${Math.floor(100000000 + Math.random() * 900000000)}`,
    pages: 368,
    publisher: "OpenBooks Publishing House",
    language: "English",
    dimensions: "6.2 x 1.2 x 9.2 inches",
    weight: "1.25 lbs",
    synopsis: [
      `${book.title} by ${book.author} is a celebrated work in ${book.category} that has captivated readers worldwide.`,
      "With rich storytelling and thought-provoking insights, this edition showcases why both critics and readers return to this timeless volume. Every chapter delivers depth, charm, and lasting inspiration.",
      "An indispensable addition to your personal library or the perfect gift for fellow literature lovers.",
    ],
    reviews: COMMON_REVIEWS,
  };

  return { book, detail: fallbackDetail };
}
