import { useEffect, useMemo, useState } from "react";
import { BookOpen, Search } from "lucide-react";
import { Link } from "react-router-dom";
import { listEbooks, type EbookResponse } from "../api/ebooks";
import { Loading } from "../components/Loading";

const money = new Intl.NumberFormat("en-AU", { style: "currency", currency: "AUD" });

export default function EbookBrowsePage() {
  const [ebooks, setEbooks] = useState<EbookResponse[]>([]);
  const [query, setQuery] = useState("");
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let active = true;
    listEbooks()
      .then((result) => {
        if (active) {
          setEbooks(result);
          setError("");
        }
      })
      .catch((failure: unknown) => {
        if (active) setError(failure instanceof Error ? failure.message : "Could not load eBooks.");
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [attempt]);

  const matches = useMemo(() => {
    const term = query.trim().toLocaleLowerCase();
    if (!term) return ebooks;
    return ebooks.filter((book) =>
      [book.title, book.isbn13 ?? "", ...book.authors]
        .some((value) => value.toLocaleLowerCase().includes(term)),
    );
  }, [ebooks, query]);

  return (
    <main className="mx-auto min-h-screen max-w-[1800px] px-6 py-10 sm:px-10 lg:px-16">
      <div className="flex flex-wrap items-end justify-between gap-5">
        <div>
          <nav aria-label="Book format" className="mb-5 flex gap-2 text-sm font-semibold">
            <Link to="/gallery" className="rounded-full border border-openbook-line px-4 py-2 text-openbook-600 hover:bg-openbook-100">
              Paper books
            </Link>
            <span aria-current="page" className="rounded-full bg-openbook-600 px-4 py-2 text-white">eBooks</span>
          </nav>
          <h1 className="font-serif text-3xl font-bold text-openbook-900">Browse eBooks</h1>
          <p className="mt-2 text-sm text-openbook-600">Explore digital editions and their available prices.</p>
        </div>
        <label className="relative w-full sm:max-w-sm">
          <span className="sr-only">Search eBooks</span>
          <Search aria-hidden="true" className="absolute left-3 top-1/2 h-5 w-5 -translate-y-1/2 text-openbook-500" />
          <input
            type="search"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            placeholder="Search title, author, or ISBN"
            className="w-full rounded-full border border-openbook-300 bg-white py-3 pl-11 pr-4 text-sm text-openbook-900 focus:border-openbook-600 focus:outline-none"
          />
        </label>
      </div>

      {loading ? (
        <Loading className="my-24 flex flex-col items-center justify-center gap-3 text-openbook-600" spinnerClassName="h-8 w-8 text-openbook-600" message="Loading eBooks…" />
      ) : error ? (
        <div className="my-16 rounded-2xl border border-red-200 bg-red-50 p-6 text-center">
          <p className="text-sm text-openbook-900">{error}</p>
          <button type="button" onClick={() => { setLoading(true); setAttempt((value) => value + 1); }} className="mt-4 rounded-lg bg-openbook-600 px-4 py-2 text-sm font-semibold text-white">
            Retry
          </button>
        </div>
      ) : matches.length === 0 ? (
        <p className="my-20 text-center text-openbook-600">
          {ebooks.length === 0 ? "No eBooks are available yet." : "No eBooks match your search."}
        </p>
      ) : (
        <div className="mt-10 grid grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-5 xl:grid-cols-6">
          {matches.map((book) => (
            <Link key={book.id} to={`/ebooks/${book.id}`} className="group overflow-hidden rounded-2xl border border-openbook-line bg-white shadow-xs transition hover:shadow-md">
              <div className="flex aspect-[3/4] items-center justify-center bg-openbook-100">
                {book.coverImage ? (
                  <img src={book.coverImage} alt="" className="h-full w-full object-cover" />
                ) : (
                  <BookOpen aria-hidden="true" className="h-14 w-14 text-openbook-500" />
                )}
              </div>
              <div className="p-4">
                <span className="text-xs font-semibold uppercase tracking-wide text-openbook-600">eBook</span>
                <h2 className="mt-1 line-clamp-2 font-serif text-lg font-bold text-openbook-900 group-hover:text-openbook-600">{book.title}</h2>
                <p className="mt-1 truncate text-sm text-openbook-600">{book.authors.join(", ") || "Unknown author"}</p>
                <p className="mt-3 text-sm font-semibold text-openbook-900">
                  {book.buyPrice != null
                    ? `Buy ${money.format(book.buyPrice)}`
                    : book.rentPrice != null
                      ? `Borrow ${money.format(book.rentPrice)}`
                      : "Price unavailable"}
                </p>
              </div>
            </Link>
          ))}
        </div>
      )}
    </main>
  );
}
