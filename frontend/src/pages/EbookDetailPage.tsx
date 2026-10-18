import { useEffect, useState } from "react";
import { BookOpen } from "lucide-react";
import { Link, useParams } from "react-router-dom";
import { getEbook, type EbookResponse } from "../api/ebooks";
import { Loading } from "../components/Loading";

const money = new Intl.NumberFormat("en-AU", { style: "currency", currency: "AUD" });

export default function EbookDetailPage() {
  const { id } = useParams<{ id: string }>();
  return <EbookDetail key={id ?? "missing"} id={id} />;
}

function EbookDetail({ id }: { id?: string }) {
  const [book, setBook] = useState<EbookResponse | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  useEffect(() => {
    if (!id) {
      setLoading(false);
      return;
    }
    let active = true;
    getEbook(id)
      .then((result) => {
        if (active) {
          setBook(result);
          setError("");
        }
      })
      .catch((failure: unknown) => {
        if (active) setError(failure instanceof Error ? failure.message : "Could not load this eBook.");
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [id]);

  return (
    <main className="mx-auto min-h-screen max-w-[1200px] px-6 py-10 sm:px-10 lg:px-16">
      <Link to="/ebooks" className="text-sm font-semibold text-openbook-600 hover:underline">← Back to eBooks</Link>
      {loading ? (
        <Loading className="my-24 flex flex-col items-center justify-center gap-3 text-openbook-600" spinnerClassName="h-8 w-8 text-openbook-600" message="Loading eBook details…" />
      ) : error || !book ? (
        <p className="my-20 text-center text-openbook-600">{error || "eBook not found."}</p>
      ) : (
        <div className="mt-8 grid gap-10 md:grid-cols-[280px_1fr]">
          <div className="flex aspect-[3/4] items-center justify-center overflow-hidden rounded-2xl bg-openbook-100 shadow-sm">
            {book.coverImage ? <img src={book.coverImage} alt="" className="h-full w-full object-cover" /> : <BookOpen aria-hidden="true" className="h-20 w-20 text-openbook-500" />}
          </div>
          <div>
            <span className="text-sm font-semibold uppercase tracking-wide text-openbook-600">Digital edition · EPUB</span>
            <h1 className="mt-2 font-serif text-4xl font-bold text-openbook-900">{book.title}</h1>
            <p className="mt-3 text-openbook-600">{book.authors.join(", ") || "Unknown author"}</p>
            {book.isbn13 && <p className="mt-2 text-sm text-openbook-600">ISBN-13: {book.isbn13}</p>}
            {book.description && <p className="mt-8 whitespace-pre-line text-openbook-900">{book.description}</p>}

            <section className="mt-8 rounded-2xl border border-openbook-line bg-white p-6 shadow-xs">
              <h2 className="font-serif text-2xl font-bold text-openbook-900">eBook options</h2>
              <div className="mt-4 flex flex-wrap gap-6 text-sm text-openbook-900">
                {book.buyPrice != null && <p><span className="font-semibold">Buy:</span> {money.format(book.buyPrice)}</p>}
                {book.rentPrice != null && <p><span className="font-semibold">Borrow:</span> {money.format(book.rentPrice)}</p>}
              </div>
              <p className="mt-5 text-sm text-openbook-600">eBook checkout is coming soon.</p>
            </section>
          </div>
        </div>
      )}
    </main>
  );
}
