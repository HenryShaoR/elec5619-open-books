import {
  useCallback,
  useEffect,
  useRef,
  useState,
  type FormEvent,
} from "react";
import { Link, Navigate, useNavigate, useSearchParams } from "react-router-dom";
import { useAuth } from "../../hooks/useAuth";
import {
  addBook,
  getBook,
  updateBook,
  searchExternalBooks,
  createPresignedUpload,
  type BookCandidate,
  type BookPayload,
} from "../../api/admin";
import { ApiError } from "../../api/auth";
import {
  BookOpen,
  Check,
  ChevronDown,
  ChevronRight,
  Lock,
  Plus,
  Search,
  Trash,
  X,
  ScanBarcode,
} from "lucide-react";
import { BarcodeScannerModal } from "../../components/common/BarcodeScannerModal";
import { Loading } from "../../components/Loading.tsx";
import { lookupEbookIsbn, uploadDigitalBook } from "../../api/digitalBooks.ts";
import { BackButton } from "../../components/BackButton.tsx";
import { isbn10ToIsbn13, normalizeToIsbn13 } from "../../utils/isbn";
import { BOOK_TAGS, formatBookTag } from "../../types/book";

interface FormCopyRow {
  isNew: boolean;
  amount: number | string;
  buyPrice: number | string | null;
  rentPrice: number | string | null;
  canBorrow?: boolean;
}

interface FormState extends Omit<BookPayload, "copies"> {
  authorNames: string;
  copies: FormCopyRow[];
  tags: string[];
}

const EMPTY_FORM: FormState = {
  title: "",
  authors: [],
  authorNames: "",
  isbn13: "",
  price: null,
  bookType: "PAPERBACK",
  pageNumber: null,
  description: "",
  coverImage: "",
  publishYear: null,
  publisher: null,
  copies: [],
  tags: [],
};

const DIGITAL_CONFIG = {
  EBOOK: {
    accept: ".epub,application/epub+zip",
    maxSizeMb: 25,
    suffixes: /\.epub$/i,
    suffixesFriendly: "EPUB",
    typeFriendly: "eBook",
  },
  AUDIOBOOK: {
    accept: ".mp3,.m4a,.m4b,audio/mpeg,audio/mp4,audio/x-m4a",
    maxSizeMb: 100,
    suffixes: /\.(mp3|m4a|m4b)$/i,
    suffixesFriendly: "MP3, M4A, or M4B",
    typeFriendly: "audiobook",
  },
};

export default function AddBookPage() {
  const { user } = useAuth();
  const navigate = useNavigate();
  const [digitalFile, setDigitalFile] = useState<File | null>(null);
  const [digitalPrice, setDigitalPrice] = useState("");
  const [extractingDuration, setExtractingDuration] = useState(false);

  // Search state
  const [searchQuery, setSearchQuery] = useState("");
  const [searching, setSearching] = useState(false);
  const [isScannerOpen, setIsScannerOpen] = useState(false);
  const [candidates, setCandidates] = useState<BookCandidate[]>([]);
  const [searchError, setSearchError] = useState("");
  const [detectedFormat, setDetectedFormat] = useState<
    "PAPER" | "EBOOK" | "AUDIOBOOK" | "UNKNOWN"
  >("UNKNOWN");
  const [formatUnknown, setFormatUnknown] = useState(false);
  const [selectedCandidate, setSelectedCandidate] =
    useState<BookCandidate | null>(null);

  // Form state
  const [form, setForm] = useState(EMPTY_FORM);
  const [submitting, setSubmitting] = useState(false);
  const [formError, setFormError] = useState("");
  const [showAdvanced, setShowAdvanced] = useState(false);
  const [successBookTitle, setSuccessBookTitle] = useState<string | null>(null);
  const [showSuccessModal, setShowSuccessModal] = useState(false);

  // Cover image upload & preview state
  const fileInputRef = useRef<HTMLInputElement>(null);
  const [coverFile, setCoverFile] = useState<File | null>(null);
  const [coverPreview, setCoverPreview] = useState<string>("");

  function handleImageFileChange(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    if (!file) return;

    const validTypes = ["image/jpeg", "image/png", "image/webp"];
    if (!validTypes.includes(file.type)) {
      setFormError("Please select a valid image file (JPEG, PNG, or WebP).");
      return;
    }

    const maxSizeBytes = 5 * 1024 * 1024;
    if (file.size > maxSizeBytes) {
      setFormError("Cover image must be 5 MB or smaller.");
      return;
    }

    setFormError("");
    setCoverFile(file);
    const objectUrl = URL.createObjectURL(file);
    setCoverPreview(objectUrl);
    setForm((prev) => ({ ...prev, coverImage: objectUrl }));
  }

  function handleRemoveCover(e: React.MouseEvent) {
    e.stopPropagation();
    setCoverFile(null);
    setCoverPreview("");
    setForm((prev) => ({ ...prev, coverImage: "" }));
    if (fileInputRef.current) {
      fileInputRef.current.value = "";
    }
  }

  const isEbook = form.bookType === "EBOOK";
  const isAudiobook = form.bookType === "AUDIOBOOK";
  const isDigital = isEbook || isAudiobook;
  const digitalConfig = isDigital
    ? DIGITAL_CONFIG[form.bookType as keyof typeof DIGITAL_CONFIG]
    : null;

  const [searchParams] = useSearchParams();
  const editId = searchParams.get("edit");
  const isEditMode = Boolean(editId);
  const isIsbnLocked = Boolean(isEditMode || selectedCandidate?.isbn13);

  useEffect(() => {
    if (!editId) return;
    const id = Number(editId);
    if (isNaN(id) || id <= 0) return;

    let active = true;
    getBook(id)
      .then((book) => {
        if (!active) return;
        const pubYear = book.publishDate
          ? String(new Date(book.publishDate).getFullYear())
          : null;
        let pubName: string | null = book.publisher || null;
        if (pubName && pubName.startsWith('"') && pubName.endsWith('"')) {
          try {
            const parsed = JSON.parse(pubName);
            pubName =
              typeof parsed === "string"
                ? parsed
                : pubName.replace(/^"|"$/g, "");
          } catch {
            pubName = pubName.replace(/^"|"$/g, "");
          }
        }

        const candidate: BookCandidate = {
          title: book.title,
          authors: book.authors,
          isbn13: book.isbn13,
          pageNumber: book.pageNumber,
          description: book.description,
          coverImage: book.coverImage,
          publishYear: pubYear,
          publisher: pubName,
          provider: "Local Database",
          tags: book.tags || [],
        };
        setSelectedCandidate(candidate);
        const fmt: "PAPER" | "EBOOK" | "AUDIOBOOK" | "UNKNOWN" =
          book.bookType === "EBOOK"
            ? "EBOOK"
            : book.bookType === "AUDIOBOOK"
              ? "AUDIOBOOK"
              : book.bookType
                ? "PAPER"
                : "UNKNOWN";
        setDetectedFormat(fmt);
        setFormatUnknown(fmt === "UNKNOWN");
        setForm({
          title: book.title || "",
          authors: book.authors || [],
          authorNames: (book.authors || []).join(", "),
          isbn13: book.isbn13 || "",
          bookType: book.bookType || "PAPERBACK",
          pageNumber: book.pageNumber || null,
          description: book.description || "",
          coverImage: book.coverImage || "",
          publishYear: pubYear,
          publisher: pubName,
          price: book.price ?? null,
          copies: [],
          tags: book.tags || [],
        });
        setCoverPreview(book.coverImage || "");
        setCoverFile(null);
        if (
          (book.bookType === "EBOOK" || book.bookType === "AUDIOBOOK") &&
          book.price != null
        ) {
          setDigitalPrice(String(book.price));
        }
        setFormError("");
      })
      .catch((err) => {
        if (active) {
          setFormError(
            err instanceof ApiError
              ? err.message
              : "Failed to load book for editing.",
          );
        }
      });

    return () => {
      active = false;
    };
  }, [editId]);

  async function handleSearch(e?: FormEvent, directQuery?: string) {
    if (e) e.preventDefault();
    const query = (directQuery ?? searchQuery).trim();
    if (!query) return;

    const cleanQuery = query.replace(/[^0-9Xx]/g, "");
    if (cleanQuery.length !== 10 && cleanQuery.length !== 13) {
      setCandidates([]);
      setSelectedCandidate(null);
      setFormatUnknown(false);
      setSearchError("Please enter a valid 10-digit or 13-digit ISBN.");
      return;
    }

    setSearching(true);
    setSearchError("");
    setFormatUnknown(false);
    setSelectedCandidate(null);

    try {
      const results = await searchExternalBooks(query, 12);
      const isbn = results[0]?.isbn13 || normalizeToIsbn13(cleanQuery);
      let fmt: "PAPER" | "EBOOK" | "AUDIOBOOK" | "UNKNOWN" = "UNKNOWN";
      if (isbn) {
        try {
          const res = await lookupEbookIsbn(isbn);
          fmt = res.format;
        } catch {
          fmt = "UNKNOWN";
        }
      }
      setDetectedFormat(fmt);
      setFormatUnknown(fmt === "UNKNOWN");
      setCandidates(results);
      if (results.length === 0) {
        setSearchError(`No books found for "${query}".`);
      }
    } catch (err) {
      setSearchError(
        err instanceof ApiError
          ? err.message
          : "Failed to retrieve book. Check connection.",
      );
    } finally {
      setSearching(false);
    }
  }

  function handleBarcodeScan(scannedIsbn: string) {
    setSearchQuery(scannedIsbn);
    handleSearch(undefined, scannedIsbn);
  }

  function handleSelect(candidate: BookCandidate) {
    if (
      candidate.provider === "Local Database" &&
      (detectedFormat === "EBOOK" || detectedFormat === "AUDIOBOOK")
    ) {
      setFormError(
        `${detectedFormat === "AUDIOBOOK" ? "Audiobooks" : "eBooks"} do not have physical copies and are already in the store.`,
      );
      return;
    }
    setSelectedCandidate(candidate);
    const initialBookType =
      detectedFormat === "AUDIOBOOK"
        ? "AUDIOBOOK"
        : detectedFormat === "EBOOK"
          ? "EBOOK"
          : "PAPERBACK";
    setForm({
      title: candidate.title || "",
      authors: candidate.authors || [],
      authorNames: (candidate.authors || []).join(", "),
      isbn13: candidate.isbn13 || "",
      bookType: initialBookType,
      pageNumber:
        initialBookType === "AUDIOBOOK" ? null : candidate.pageNumber || null,
      description: candidate.description || "",
      coverImage: candidate.coverImage || "",
      publishYear: candidate.publishYear || null,
      publisher: candidate.publisher || null,
      price:
        (candidate as BookCandidate & { price?: number | null }).price ?? null,
      copies: [],
      tags: candidate.tags || [],
    });
    setCoverPreview(candidate.coverImage || "");
    setCoverFile(null);
    setFormError("");

    // Smoothly scroll to the form section
    const formElement = document.getElementById("book-details-form");
    if (formElement) {
      formElement.scrollIntoView({ behavior: "smooth" });
    }
  }

  const handleContinueAdding = useCallback(() => {
    setShowSuccessModal(false);
    if (isEditMode) {
      navigate("/admin/books/add");
    }
    setForm(EMPTY_FORM);
    setSelectedCandidate(null);
    setCandidates([]);
    setSearchQuery("");
    setDigitalFile(null);
    setDigitalPrice("");
    setCoverFile(null);
    setCoverPreview("");
    if (fileInputRef.current) {
      fileInputRef.current.value = "";
    }
    setFormError("");
    setDetectedFormat("UNKNOWN");
    setFormatUnknown(false);
  }, [isEditMode, navigate]);

  function handleBackToConsole() {
    setShowSuccessModal(false);
    navigate("/admin");
  }

  useEffect(() => {
    if (!showSuccessModal) return;
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        handleContinueAdding();
      }
    };
    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, [showSuccessModal, handleContinueAdding]);

  const handleStartManualEntry = (rawQuery?: string) => {
    const query = (rawQuery ?? searchQuery).trim();
    const cleanQuery = query.replace(/[^0-9Xx]/g, "");
    const isbn13Val =
      cleanQuery.length === 13
        ? cleanQuery
        : cleanQuery.length === 10
          ? isbn10ToIsbn13(cleanQuery)
          : "";

    const manualCandidate: BookCandidate = {
      title: "",
      authors: [],
      isbn13: isbn13Val,
      pageNumber: null,
      description: "",
      coverImage: "",
      publishYear: null,
      publisher: null,
      provider: "Manual Entry",
      tags: [],
    };

    setSelectedCandidate(manualCandidate);
    setDetectedFormat("UNKNOWN");
    setFormatUnknown(true);
    setCoverFile(null);
    setCoverPreview("");
    if (fileInputRef.current) {
      fileInputRef.current.value = "";
    }
    setForm({
      ...EMPTY_FORM,
      isbn13: isbn13Val,
      bookType: "PAPERBACK",
    });
    setSearchError("");
    setFormError("");

    setTimeout(() => {
      const formElement = document.getElementById("book-details-form");
      if (formElement) {
        formElement.scrollIntoView({ behavior: "smooth" });
      }
    }, 50);
  };

  function addCopyRow() {
    setForm((prev) => ({
      ...prev,
      copies: [
        ...prev.copies,
        {
          isNew: true,
          amount: 1,
          buyPrice: prev.price || 0,
          rentPrice: null,
          canBorrow: false,
        },
      ],
    }));
  }

  function removeCopyRow(index: number) {
    setForm((prev) => ({
      ...prev,
      copies: prev.copies.filter((_, i) => i !== index),
    }));
  }

  function updateCopyRow<K extends keyof FormCopyRow>(
    index: number,
    field: K,
    value: FormCopyRow[K],
  ) {
    setForm((prev) => {
      const newCopies = [...prev.copies];
      newCopies[index] = { ...newCopies[index], [field]: value };
      // If turning off canBorrow, clear rentPrice
      if (field === "canBorrow" && value === false) {
        newCopies[index].rentPrice = null;
      }
      return { ...prev, copies: newCopies };
    });
  }

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    if (!selectedCandidate) {
      setFormError("Please select a book candidate or enter details manually.");
      return;
    }

    if (!form.title.trim()) {
      setFormError("Please enter a book title.");
      return;
    }

    const normalizedIsbn13 = normalizeToIsbn13(form.isbn13.trim());
    const cleanIsbn13 = normalizedIsbn13.replace(/[^0-9]/g, "");

    if (form.isbn13.trim() && cleanIsbn13.length !== 13) {
      setFormError("ISBN must be 13 digits (or leave blank).");
      return;
    }

    setSubmitting(true);
    setFormError("");

    const authorList = form.authorNames
      .split(",")
      .map((a) => a.trim())
      .filter(Boolean);

    try {
      let finalCoverImage = form.coverImage ? form.coverImage.trim() : "";
      if (coverFile) {
        try {
          const presignRes = await createPresignedUpload(
            "COVER",
            coverFile.name,
            coverFile.type || "image/jpeg",
          );

          // Fire and forget upload to S3 directly from browser
          fetch(presignRes.uploadUrl, {
            method: "PUT",
            headers: {
              "Content-Type": coverFile.type || "image/jpeg",
            },
            body: coverFile,
          }).catch((err) => {
            console.error("Background S3 cover upload error:", err);
          });

          finalCoverImage =
            presignRes.publicUrl ||
            `/api/books/covers/${presignRes.storageKey.replace(/^covers\//, "")}`;
        } catch (err) {
          throw new ApiError(
            400,
            err instanceof ApiError && err.status === 503
              ? "Private cloud storage is required to upload local images. Please configure S3 credentials."
              : "Failed to initialize image upload. " +
                  (err instanceof Error ? err.message : ""),
          );
        }
      } else if (!coverPreview) {
        finalCoverImage = "";
      }

      const payload: BookPayload = {
        title: (form.title.trim() || "Untitled Book").slice(0, 200),
        authors: authorList,
        isbn13: cleanIsbn13.length === 13 ? cleanIsbn13 : normalizedIsbn13,
        price: form.price != null ? Number(form.price) : null,
        bookType: isDigital
          ? form.bookType
          : (form.bookType.trim() || "PAPERBACK").slice(0, 20),
        pageNumber:
          form.pageNumber != null && Number(form.pageNumber) > 0
            ? Number(form.pageNumber)
            : null,
        description: form.description.trim(),
        coverImage: finalCoverImage,
        publishYear: form.publishYear,
        publisher: form.publisher,
        tags: form.tags && form.tags.length > 0 ? form.tags : [],
        copies: form.copies.map((c) => ({
          isNew: c.isNew,
          amount: Math.max(1, parseInt(String(c.amount || 1), 10) || 1),
          buyPrice:
            c.buyPrice !== "" && c.buyPrice != null ? Number(c.buyPrice) : null,
          rentPrice:
            c.canBorrow && c.rentPrice !== "" && c.rentPrice != null
              ? Number(c.rentPrice)
              : null,
        })),
      };

      if (isEditMode) {
        await updateBook(Number(editId), {
          ...payload,
          price:
            isDigital && digitalPrice.trim() !== ""
              ? Number(digitalPrice)
              : payload.price,
        });
      } else if (isDigital && digitalConfig) {
        const bookType = form.bookType as keyof typeof DIGITAL_CONFIG;
        const { maxSizeMb, suffixes, suffixesFriendly, typeFriendly } =
          digitalConfig;
        if (
          !digitalFile ||
          !suffixes.test(digitalFile.name) ||
          digitalFile.size > maxSizeMb * 1024 * 1024
        ) {
          throw new ApiError(
            400,
            `Choose an ${typeFriendly} file (${suffixesFriendly}) no larger than ${maxSizeMb} MB.`,
          );
        }
        if (
          !digitalPrice.trim() ||
          !Number.isFinite(Number(digitalPrice)) ||
          Number(digitalPrice) < 0
        ) {
          throw new ApiError(400, `Enter a valid ${typeFriendly} buy price.`);
        }
        if (cleanIsbn13.length !== 13) {
          throw new ApiError(400, `An ${typeFriendly} needs an ISBN-13.`);
        }
        await uploadDigitalBook(
          {
            title: payload.title,
            authors: payload.authors,
            isbn13: payload.isbn13,
            pageNumber: payload.pageNumber,
            description: payload.description,
            coverImage: payload.coverImage,
            publishYear: payload.publishYear,
            publisher: payload.publisher,
            buyPrice: Number(digitalPrice),
            tags: payload.tags,
          },
          digitalFile,
          bookType,
        );
      } else {
        await addBook(payload);
      }
      setSuccessBookTitle(payload.title);
      setShowSuccessModal(true);
    } catch (err) {
      setFormError(
        err instanceof ApiError
          ? err.message
          : isEditMode
            ? "Failed to update book metadata."
            : "Failed to add book.",
      );
    } finally {
      setSubmitting(false);
    }
  }

  const isLocalDb = selectedCandidate?.provider === "Local Database";
  const isManualEntry = selectedCandidate?.provider === "Manual Entry";

  if (!user) return <Navigate to="/signin" replace />;
  if (user.role !== "ADMIN") return <Navigate to="/" replace />;

  return (
    <>
      <BackButton to="/admin" />

      {/* Title */}
      <div className="mt-3">
        <h1 className="font-sans text-2xl sm:text-3xl font-bold tracking-tight text-openbook-900">
          {isEditMode ? "Edit Book Metadata" : "Add Book"}
        </h1>
        <p className="mt-1 text-sm text-openbook-500">
          {isEditMode
            ? "Update book details in the bookstore catalogue."
            : "Search for a book by ISBN to import details and list physical copies or upload an eBook."}
        </p>
      </div>

      {isEditMode ? (
        <section className="surface-card mt-8 p-6 shadow-card border-l-4 border-openbook-600">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <div>
              <span className="chip bg-openbook-100 text-openbook-800 uppercase tracking-wider text-[11px] font-bold">
                Editing Book #{editId}
              </span>
              <h2 className="mt-1 font-serif text-xl font-bold text-openbook-900">
                {form.title || "Edit Metadata"}
              </h2>
              <p className="text-xs text-openbook-500 mt-0.5">
                Update the metadata below and click "Save Changes". Format/book
                type remains locked if specified.
              </p>
            </div>
            <button
              type="button"
              onClick={() => {
                navigate("/admin/books/add");
                setForm(EMPTY_FORM);
                setSelectedCandidate(null);
                setCandidates([]);
              }}
              className="btn btn-secondary text-xs px-3.5 py-2 cursor-pointer"
            >
              Exit Edit Mode
            </button>
          </div>
        </section>
      ) : (
        /* Step 1: Search Books */
        <section className="surface-card mt-8 p-6 shadow-card">
          <div className="flex flex-wrap items-center justify-between gap-2 border-b border-openbook-line pb-4">
            <div>
              <span className="chip bg-openbook-100 text-openbook-800 uppercase tracking-wider">
                Step 1: Search and Retrieve
              </span>
            </div>
            <span className="text-xs font-medium text-openbook-500">
              Powered by{" "}
              <span className="font-semibold text-openbook-700">
                OpenLibrary
              </span>
            </span>
          </div>

          <form
            onSubmit={handleSearch}
            className="mt-5 flex flex-col gap-3 sm:flex-row"
          >
            <div className="relative flex-1">
              <input
                type="text"
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
                placeholder="Enter ISBN-10 or ISBN-13..."
                className={`field-input py-3 text-[14px] ${searchQuery ? "pr-20" : "pr-11"}`}
              />
              <div className="absolute right-2.5 top-1/2 -translate-y-1/2 flex items-center gap-1">
                {searchQuery && (
                  <button
                    type="button"
                    onClick={() => setSearchQuery("")}
                    className="text-xs font-semibold text-openbook-400 hover:text-openbook-700 cursor-pointer px-1.5 py-1"
                  >
                    Clear
                  </button>
                )}
                <button
                  type="button"
                  onClick={() => setIsScannerOpen(true)}
                  title="Scan book barcode"
                  aria-label="Scan book barcode"
                  className="flex h-7 w-7 items-center justify-center rounded-lg text-openbook-400 hover:bg-paper-100 hover:text-openbook-700 transition-colors cursor-pointer"
                >
                  <ScanBarcode className="h-4 w-4" />
                </button>
              </div>
            </div>
            <button
              type="submit"
              disabled={searching || !searchQuery.trim()}
              className="btn btn-primary px-6 py-3 shrink-0"
            >
              {searching ? (
                <Loading
                  className="flex gap-2 items-center"
                  spinnerClassName="h-4 w-4 text-current"
                  message="Searching..."
                />
              ) : (
                <>
                  <Search className="h-4 w-4" />
                  <span>Search ISBN</span>
                </>
              )}
            </button>
          </form>

          <BarcodeScannerModal
            isOpen={isScannerOpen}
            onClose={() => setIsScannerOpen(false)}
            onScan={handleBarcodeScan}
            title="Scan Book Barcode"
            description="Scan an ISBN barcode to search external book records."
          />

          {searchError && (
            <div className="mt-4 rounded-xl border border-amber-200 bg-amber-50/90 p-4">
              <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                <div>
                  <p className="text-sm font-semibold text-amber-900">
                    {searchError}
                  </p>
                  <p className="mt-1 text-xs text-amber-700">
                    This ISBN was not found in our catalogue or Open Library. As
                    an admin, you can manually enter all book fields.
                  </p>
                </div>
                <button
                  type="button"
                  onClick={() => handleStartManualEntry(searchQuery)}
                  className="btn btn-primary text-xs px-4 py-2 shrink-0 self-start sm:self-auto cursor-pointer inline-flex items-center gap-1.5"
                >
                  <Plus className="h-3.5 w-3.5" />
                  <span>Enter Details Manually</span>
                </button>
              </div>
            </div>
          )}
          {formatUnknown && candidates.length > 0 && (
            <p className="mt-3 text-sm text-amber-800">
              Open Library did not identify this edition's format. You can
              select Paperback, Hardcover, or eBook from the dropdown in Step 2.
            </p>
          )}

          {/* Search Results Grid */}
          {candidates.length > 0 && (
            <div className="mt-6">
              <div className="mb-3 flex items-center justify-between text-xs text-openbook-600">
                <span className="font-semibold uppercase tracking-wider">
                  Found {candidates.length} candidate(s)
                </span>
                <span>Select a book below to proceed</span>
              </div>

              <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-3">
                {candidates.map((book, idx) => {
                  const isSelected = selectedCandidate === book;
                  const isFromLocal = book.provider === "Local Database";

                  return (
                    <div
                      key={idx}
                      className={`flex flex-col justify-between rounded-xl border p-4 transition ${
                        isSelected
                          ? "border-openbook-600 bg-openbook-50 shadow-xs ring-2 ring-openbook-600"
                          : "border-openbook-line bg-white hover:border-openbook-300 hover:shadow-2xs"
                      }`}
                    >
                      <div className="flex gap-3.5 items-center">
                        <div className="h-28 w-20 shrink-0 overflow-hidden rounded-md border border-openbook-line/70 bg-openbook-100 shadow-2xs">
                          {book.coverImage ? (
                            <img
                              src={book.coverImage}
                              alt={book.title}
                              className="h-full w-full object-cover"
                              loading="lazy"
                              onError={(e) => {
                                (e.target as HTMLElement).style.display =
                                  "none";
                              }}
                            />
                          ) : (
                            <div className="flex h-full w-full items-center justify-center p-2 text-center text-[10px] text-openbook-400">
                              No Cover
                            </div>
                          )}
                        </div>

                        <div className="flex min-w-0 flex-1 flex-col items-center text-center">
                          <span
                            className={`inline-block self-center rounded px-2 py-0.5 text-[10px] font-bold ${
                              isFromLocal
                                ? "bg-amber-100 text-amber-900 border border-amber-300"
                                : "bg-openbook-100 text-openbook-700"
                            }`}
                          >
                            {isFromLocal ? "✓ Local Database" : book.provider}
                          </span>
                          <h4
                            className="mt-1.5 line-clamp-2 font-sans text-sm font-bold text-openbook-900 text-center"
                            title={book.title}
                          >
                            {book.title}
                          </h4>
                          <p className="mt-0.5 line-clamp-1 text-xs text-openbook-600 text-center">
                            {book.authors?.length
                              ? book.authors.join(", ")
                              : "Unknown Author"}
                          </p>

                          <div className="mt-2 text-[11px] text-openbook-500 text-center">
                            {detectedFormat === "AUDIOBOOK" ? (
                              <div className="font-semibold text-purple-700">
                                Format: Audiobook
                              </div>
                            ) : detectedFormat === "EBOOK" ? (
                              <div className="font-semibold text-sky-700">
                                Format: eBook
                              </div>
                            ) : detectedFormat === "PAPER" ? (
                              <div className="font-semibold text-emerald-700">
                                Format: Paper Book
                              </div>
                            ) : null}
                            {book.publishYear && (
                              <div>Year: {book.publishYear}</div>
                            )}
                            {book.isbn13 && (
                              <div className="font-mono text-[10px]">
                                ISBN: {book.isbn13}
                              </div>
                            )}
                            {book.pageNumber && (
                              <div>Pages: {book.pageNumber}</div>
                            )}
                          </div>
                        </div>
                      </div>

                      {isFromLocal &&
                      (detectedFormat === "EBOOK" ||
                        detectedFormat === "AUDIOBOOK") ? (
                        <div className="mt-4 rounded-lg bg-sky-50 border border-sky-200 px-3 py-2 text-center text-xs font-medium text-sky-800">
                          {detectedFormat === "AUDIOBOOK"
                            ? "Existing Audiobook"
                            : "Existing eBook"}
                        </div>
                      ) : (
                        <button
                          type="button"
                          onClick={() => handleSelect(book)}
                          className={`mt-4 inline-flex w-full cursor-pointer items-center justify-center rounded-lg px-3 py-2 text-xs font-semibold transition ${
                            isSelected
                              ? "bg-openbook-700 text-white"
                              : isFromLocal
                                ? "bg-amber-50 text-amber-900 border border-amber-300 hover:bg-amber-100"
                                : "bg-openbook-100 text-openbook-800 hover:bg-openbook-200"
                          }`}
                        >
                          {isSelected
                            ? "✓ Selected Book"
                            : isFromLocal
                              ? "Add Copies to Existing Book"
                              : "Select This Book"}
                        </button>
                      )}
                    </div>
                  );
                })}
              </div>

              <div className="mt-4 text-center">
                <button
                  type="button"
                  onClick={() => handleStartManualEntry(searchQuery)}
                  className="text-xs text-openbook-600 hover:text-openbook-900 underline cursor-pointer"
                >
                  Can't find the right edition? Enter details manually
                </button>
              </div>
            </div>
          )}
        </section>
      )}

      {/* Step 2: Book Details & Configuration (Requires selection) */}
      <section id="book-details-form" className="mt-8">
        <div className="grid grid-cols-1 gap-8 lg:grid-cols-3">
          {/* Form Column */}
          <div className="surface-card p-6 shadow-card lg:col-span-2">
            <div className="flex flex-wrap items-center justify-between gap-2 border-b border-openbook-line pb-4">
              <div className="flex items-center gap-2">
                <span className="chip bg-openbook-100 text-openbook-800 uppercase tracking-wider">
                  {isEditMode
                    ? "Step 1: Edit Book Metadata"
                    : isManualEntry
                      ? "Step 2: Manual Book Entry"
                      : "Step 2: Detail Confirmation"}
                </span>
                {isManualEntry && (
                  <span className="chip bg-amber-100 text-amber-800 uppercase tracking-wider text-[11px] font-bold">
                    Manual Entry
                  </span>
                )}
              </div>
              {isManualEntry && !isEditMode && (
                <button
                  type="button"
                  onClick={() => {
                    setSelectedCandidate(null);
                    setForm(EMPTY_FORM);
                  }}
                  className="text-xs font-semibold text-openbook-500 hover:text-openbook-800 cursor-pointer"
                >
                  Cancel Manual Entry
                </button>
              )}
            </div>

            {!selectedCandidate ? (
              /* Empty state when no book has been selected yet */
              <div className="my-12 flex flex-col items-center justify-center text-center">
                <div className="flex h-14 w-14 items-center justify-center rounded-full bg-openbook-100 text-openbook-600">
                  <BookOpen className="h-7 w-7" />
                </div>
                <h3 className="mt-4 font-sans text-lg font-bold text-openbook-900">
                  Select a Book Candidate Above
                </h3>
                <p className="mt-1.5 max-w-md text-sm text-openbook-600">
                  Select a book from the retrieved search results above, or
                  enter all book details manually if the ISBN is not found.
                </p>
                <button
                  type="button"
                  onClick={() => handleStartManualEntry(searchQuery)}
                  className="btn btn-secondary mt-4 text-xs px-4 py-2 cursor-pointer inline-flex items-center gap-1.5"
                >
                  <Plus className="h-3.5 w-3.5" />
                  <span>Enter Details Manually</span>
                </button>
              </div>
            ) : (
              /* Book Details Form with Editable Metadata for Admins */
              <div>
                {isManualEntry && (
                  <div className="mt-4 rounded-xl border border-amber-200 bg-amber-50/80 p-3.5 text-xs text-amber-900">
                    <span className="font-bold">Manual Entry:</span> Enter all
                    book details and choose the format below. For physical
                    books, configure condition and copy quantities in Step 3;
                    for eBooks, upload the EPUB file.
                  </div>
                )}
                {formError && (
                  <div className="mt-4 rounded-lg bg-red-50 p-3 text-sm text-openbook-badge">
                    {formError}
                  </div>
                )}

                <form
                  onSubmit={handleSubmit}
                  onKeyDown={(e) => {
                    if (
                      e.key === "Enter" &&
                      (e.target as HTMLElement).tagName === "INPUT"
                    ) {
                      e.preventDefault();
                      (e.target as HTMLElement).blur();
                    }
                  }}
                  className="mt-5 grid gap-4 sm:grid-cols-2"
                >
                  {/* Editable Title */}
                  <Field label="Book Title" required className="sm:col-span-2">
                    <input
                      type="text"
                      required
                      value={form.title}
                      onChange={(e) =>
                        setForm((prev) => ({ ...prev, title: e.target.value }))
                      }
                      className="field-input py-2.5 text-[14px]"
                      placeholder="e.g. Dune"
                    />
                  </Field>

                  {/* Editable Authors */}
                  <Field
                    label="Authors"
                    hint="Separate multiple authors with commas"
                    className="sm:col-span-2"
                  >
                    <input
                      type="text"
                      value={form.authorNames}
                      onChange={(e) =>
                        setForm((prev) => ({
                          ...prev,
                          authorNames: e.target.value,
                          authors: e.target.value
                            .split(",")
                            .map((a) => a.trim())
                            .filter(Boolean),
                        }))
                      }
                      className="field-input py-2.5 text-[14px]"
                      placeholder="e.g. Frank Herbert"
                    />
                  </Field>

                  {/* ISBN (Locked from admin editing) */}
                  <Field
                    label="ISBN"
                    locked={isIsbnLocked}
                    hint={
                      isIsbnLocked ? "ISBN cannot be modified" : "13 digits"
                    }
                  >
                    <input
                      type="text"
                      readOnly={isIsbnLocked}
                      value={form.isbn13}
                      onChange={(e) => {
                        if (!isIsbnLocked) {
                          setForm((prev) => ({
                            ...prev,
                            isbn13: e.target.value,
                          }));
                        }
                      }}
                      onBlur={() => {
                        if (!isIsbnLocked && form.isbn13.trim()) {
                          const normalized = normalizeToIsbn13(
                            form.isbn13.trim(),
                          );
                          setForm((prev) => ({ ...prev, isbn13: normalized }));
                        }
                      }}
                      className={
                        isIsbnLocked
                          ? `${lockedInputClass} font-mono`
                          : "field-input py-2.5 text-[14px] font-mono"
                      }
                      placeholder="e.g. 9780441172719"
                    />
                  </Field>

                  {/* Editable Reference Price */}
                  <Field label="Reference Price ($ AUD)">
                    <input
                      type="number"
                      min="0"
                      step="0.01"
                      value={form.price != null ? form.price : ""}
                      onChange={(e) =>
                        setForm((prev) => ({
                          ...prev,
                          price:
                            e.target.value === ""
                              ? null
                              : Number(e.target.value),
                        }))
                      }
                      className="field-input py-2.5 text-[14px]"
                      placeholder="e.g. 19.99"
                    />
                  </Field>

                  {/* Format / Book Type: Locked if OpenLibrary returned it, else Dropdown */}
                  <Field
                    label="Format / Book Type"
                    locked={detectedFormat !== "UNKNOWN"}
                    hint={
                      isManualEntry
                        ? "Select format"
                        : detectedFormat === "UNKNOWN"
                          ? "Not specified by Open Library"
                          : "Specified format locked"
                    }
                  >
                    {detectedFormat !== "UNKNOWN" ? (
                      <input
                        readOnly
                        type="text"
                        value={
                          isAudiobook
                            ? "Audiobook (Digital)"
                            : isEbook
                              ? "eBook (Digital)"
                              : form.bookType === "HARDCOVER"
                                ? "Hardcover (Physical)"
                                : "Paperback (Physical)"
                        }
                        className={lockedInputClass}
                      />
                    ) : (
                      <select
                        value={form.bookType}
                        onChange={(e) => {
                          const nextType = e.target.value;
                          setDigitalFile(null);
                          setForm((prev) => ({
                            ...prev,
                            bookType: nextType,
                            pageNumber:
                              nextType === "AUDIOBOOK" ? null : prev.pageNumber,
                          }));
                        }}
                        className="w-full rounded-xl border border-openbook-line bg-white px-4 py-2.5 text-[14px] text-openbook-900 focus:border-openbook-600 focus:outline-hidden focus:ring-1 focus:ring-openbook-600 cursor-pointer"
                      >
                        <option value="PAPERBACK">Paperback (Physical)</option>
                        <option value="HARDCOVER">Hardcover (Physical)</option>
                        <option value="EBOOK">eBook (Digital)</option>
                        <option value="AUDIOBOOK">Audiobook (Digital)</option>
                      </select>
                    )}
                  </Field>

                  {/* Page Count (Physical / EBook) or Auto-detected Duration (Audiobook) */}
                  {isAudiobook ? (
                    <Field
                      label="Duration"
                      locked
                      hint={
                        extractingDuration
                          ? "Detecting duration..."
                          : form.pageNumber != null
                            ? "Auto-detected from file"
                            : "Upload audio file to detect"
                      }
                    >
                      <input
                        type="text"
                        readOnly
                        disabled
                        value={
                          extractingDuration
                            ? "Detecting duration from audio..."
                            : form.pageNumber != null
                              ? `${form.pageNumber} min${form.pageNumber === 1 ? "" : "s"}`
                              : ""
                        }
                        className={lockedInputClass}
                        placeholder="Upload audio file below to auto-detect duration"
                      />
                    </Field>
                  ) : (
                    <Field label="Page Count">
                      <input
                        type="number"
                        min="1"
                        value={form.pageNumber != null ? form.pageNumber : ""}
                        onChange={(e) =>
                          setForm((prev) => ({
                            ...prev,
                            pageNumber:
                              e.target.value === ""
                                ? null
                                : parseInt(e.target.value, 10),
                          }))
                        }
                        className="field-input py-2.5 text-[14px]"
                        placeholder="e.g. 350"
                      />
                    </Field>
                  )}

                  {/* Editable Publisher */}
                  <Field label="Publisher">
                    <input
                      type="text"
                      value={form.publisher || ""}
                      onChange={(e) =>
                        setForm((prev) => ({
                          ...prev,
                          publisher: e.target.value,
                        }))
                      }
                      className="field-input py-2.5 text-[14px]"
                      placeholder="e.g. Penguin Classics"
                    />
                  </Field>

                  {/* Editable Publish Date (Year) */}
                  <Field label="Publish Date (Year)">
                    <input
                      type="text"
                      value={form.publishYear || ""}
                      onChange={(e) =>
                        setForm((prev) => ({
                          ...prev,
                          publishYear: e.target.value,
                        }))
                      }
                      className="field-input py-2.5 text-[14px]"
                      placeholder="e.g. 1965"
                    />
                  </Field>

                  {/* Advanced Collapsible Section (Description & Tags) */}
                  <div className="sm:col-span-2 mt-2 rounded-xl border border-openbook-line bg-openbook-50/60 p-4 transition-all">
                    <button
                      type="button"
                      onClick={() => setShowAdvanced((prev) => !prev)}
                      className="flex w-full items-center justify-between text-left cursor-pointer focus:outline-hidden"
                      aria-expanded={showAdvanced}
                    >
                      <div className="flex items-center gap-2">
                        {showAdvanced ? (
                          <ChevronDown className="h-4 w-4 text-openbook-600" />
                        ) : (
                          <ChevronRight className="h-4 w-4 text-openbook-600" />
                        )}
                        <span className="text-sm font-semibold text-openbook-900">
                          Advanced Options
                        </span>
                      </div>
                    </button>

                    {showAdvanced && (
                      <div className="mt-4 space-y-4 border-t border-openbook-line/60 pt-4">
                        {/* Description / Synopsis */}
                        <Field label="Description / Synopsis">
                          <textarea
                            rows={4}
                            value={form.description}
                            onChange={(e) =>
                              setForm((prev) => ({
                                ...prev,
                                description: e.target.value,
                              }))
                            }
                            className="field-input py-2.5 text-[14px]"
                            placeholder="Leave blank for AI generation, or write a custom synopsis..."
                          />
                        </Field>

                        {/* Tags Selection & Chips */}
                        <div>
                          <label className="block text-xs font-semibold uppercase tracking-wider text-openbook-600 mb-1.5">
                            Book Tags
                          </label>
                          <div className="flex flex-wrap items-center gap-2">
                            <select
                              value=""
                              onChange={(e) => {
                                const newTag = e.target.value;
                                if (newTag && !form.tags?.includes(newTag)) {
                                  setForm((prev) => ({
                                    ...prev,
                                    tags: [...(prev.tags || []), newTag],
                                  }));
                                }
                              }}
                              className="field-input py-1.5 text-xs max-w-xs"
                            >
                              <option value="">+ Add a tag...</option>
                              {BOOK_TAGS.filter(
                                (tag) => !form.tags?.includes(tag.key),
                              ).map((tag) => (
                                <option key={tag.key} value={tag.key}>
                                  {tag.label}
                                </option>
                              ))}
                            </select>
                          </div>

                          {form.tags && form.tags.length > 0 && (
                            <div className="mt-2.5 flex flex-wrap gap-1.5">
                              {form.tags.map((tag) => (
                                <span
                                  key={tag}
                                  className="inline-flex items-center gap-1 rounded-full bg-openbook-100 px-2.5 py-1 text-xs font-medium text-openbook-800 border border-openbook-200"
                                >
                                  <span>{formatBookTag(tag)}</span>
                                  <button
                                    type="button"
                                    onClick={() =>
                                      setForm((prev) => ({
                                        ...prev,
                                        tags:
                                          prev.tags?.filter((t) => t !== tag) ||
                                          [],
                                      }))
                                    }
                                    className="text-openbook-400 hover:text-openbook-700 cursor-pointer ml-0.5"
                                    aria-label={`Remove tag ${formatBookTag(tag)}`}
                                  >
                                    <X className="h-3 w-3" />
                                  </button>
                                </span>
                              ))}
                            </div>
                          )}
                          <p className="mt-1.5 text-[11px] text-openbook-400">
                            Choose tags manually or leave empty to let AI
                            classify appropriate tags automatically.
                          </p>
                        </div>
                      </div>
                    )}
                  </div>

                  {isDigital && digitalConfig ? (
                    <div className="sm:col-span-2 mt-6 border-t border-openbook-line pt-6">
                      <span className="rounded-full bg-openbook-200 px-2.5 py-0.5 text-xs font-bold text-openbook-800 uppercase tracking-wider">
                        Step 3: {digitalConfig.typeFriendly} Asset
                      </span>
                      <div className="mt-4 grid gap-4 sm:grid-cols-2">
                        <Field label="Buy Price ($ AUD)" required>
                          <input
                            type="number"
                            min="0"
                            step="0.01"
                            required
                            value={digitalPrice}
                            onChange={(event) =>
                              setDigitalPrice(event.target.value)
                            }
                            className="w-full rounded-xl border border-openbook-line bg-white px-4 py-2.5 text-sm"
                          />
                        </Field>
                        <Field
                          label={`${digitalConfig.typeFriendly} Files (${digitalConfig.suffixesFriendly})`}
                          required={!isEditMode}
                        >
                          <input
                            key={form.bookType}
                            type="file"
                            accept={digitalConfig.accept}
                            required={!isEditMode}
                            onChange={(event) => {
                              const file = event.target.files?.[0] ?? null;
                              setDigitalFile(file);
                              if (isAudiobook && file) {
                                setExtractingDuration(true);
                                const objectUrl = URL.createObjectURL(file);
                                const audio = new Audio();
                                audio.preload = "metadata";

                                const cleanup = () => {
                                  URL.revokeObjectURL(objectUrl);
                                  audio.removeAttribute("src");
                                  audio.load();
                                };

                                audio.onloadedmetadata = () => {
                                  const durationSeconds = audio.duration;
                                  if (
                                    Number.isFinite(durationSeconds) &&
                                    durationSeconds > 0
                                  ) {
                                    const durationMins = Math.max(
                                      1,
                                      Math.round(durationSeconds / 60),
                                    );
                                    setForm((prev) => ({
                                      ...prev,
                                      pageNumber: durationMins,
                                    }));
                                  }
                                  setExtractingDuration(false);
                                  cleanup();
                                };

                                audio.onerror = () => {
                                  setExtractingDuration(false);
                                  cleanup();
                                };

                                audio.src = objectUrl;
                              } else if (isAudiobook && !file && !isEditMode) {
                                setForm((prev) => ({
                                  ...prev,
                                  pageNumber: null,
                                }));
                              }
                            }}
                            className="w-full rounded-xl border border-openbook-line bg-white px-4 py-2.5 text-sm"
                          />
                        </Field>
                      </div>
                    </div>
                  ) : (
                    <div className="sm:col-span-2 mt-6 border-t border-openbook-line pt-6">
                      <div className="flex items-center justify-between">
                        <span className="rounded-full bg-openbook-200 px-2.5 py-0.5 text-xs font-bold text-openbook-800 uppercase tracking-wider">
                          Step 3: Physical Copies
                        </span>
                        <button
                          type="button"
                          onClick={addCopyRow}
                          className="text-xs font-semibold text-openbook-600 hover:text-openbook-800 cursor-pointer"
                        >
                          + Add Row
                        </button>
                      </div>
                      <p className="mt-1 mb-4 text-xs text-openbook-500">
                        Add physical copies of this book to inventory.
                      </p>

                      <div className="space-y-3">
                        {form.copies.length === 0 && (
                          <div className="text-center text-sm text-openbook-400 py-4 border border-dashed border-openbook-300 rounded-lg">
                            No copies added yet. Click "+ Add Row" if you want
                            to add inventory now, or leave empty.
                          </div>
                        )}
                        {form.copies.map((copy, idx) => (
                          <div
                            key={idx}
                            className="flex flex-wrap gap-3 items-end justify-center p-3.5 bg-openbook-50 border border-openbook-line rounded-xl"
                          >
                            <div className="flex-1 min-w-[120px] text-center">
                              <label className="block text-[10px] font-semibold text-openbook-600 mb-1 text-center">
                                Condition
                              </label>
                              <select
                                value={copy.isNew ? "true" : "false"}
                                onChange={(e) =>
                                  updateCopyRow(
                                    idx,
                                    "isNew",
                                    e.target.value === "true",
                                  )
                                }
                                className="w-full rounded-md border border-openbook-line bg-white px-3 py-1.5 text-sm text-center focus:border-openbook-500 focus:outline-hidden"
                              >
                                <option value="true">Brand New</option>
                                <option value="false">Pre-Owned</option>
                              </select>
                            </div>
                            <div className="w-24 text-center">
                              <label className="block text-[10px] font-semibold text-openbook-600 mb-1 text-center">
                                Amount
                              </label>
                              <input
                                type="number"
                                min="1"
                                value={copy.amount ?? ""}
                                onChange={(e) => {
                                  const val = e.target.value;
                                  if (val === "") {
                                    updateCopyRow(idx, "amount", "");
                                  } else {
                                    const num = parseInt(val, 10);
                                    updateCopyRow(
                                      idx,
                                      "amount",
                                      isNaN(num) ? "" : num,
                                    );
                                  }
                                }}
                                onBlur={() => {
                                  if (!copy.amount || Number(copy.amount) < 1) {
                                    updateCopyRow(idx, "amount", 1);
                                  }
                                }}
                                className="w-full rounded-md border border-openbook-line bg-white px-3 py-1.5 text-sm text-center focus:border-openbook-500 focus:outline-hidden"
                              />
                            </div>
                            <div className="w-28 text-center">
                              <label className="block text-[10px] font-semibold text-openbook-600 mb-1 text-center">
                                Buy Price ($)
                              </label>
                              <input
                                type="number"
                                min="0"
                                step="0.01"
                                value={copy.buyPrice ?? ""}
                                onChange={(e) =>
                                  updateCopyRow(idx, "buyPrice", e.target.value)
                                }
                                className="w-full rounded-md border border-openbook-line bg-white px-3 py-1.5 text-sm text-center focus:border-openbook-500 focus:outline-hidden"
                              />
                            </div>
                            <div className="flex flex-col items-center justify-end w-20 text-center">
                              <label className="block text-[10px] font-semibold text-openbook-600 mb-2 text-center">
                                Can Borrow?
                              </label>
                              <div className="flex justify-center">
                                <input
                                  type="checkbox"
                                  checked={!!copy.canBorrow}
                                  onChange={(e) =>
                                    updateCopyRow(
                                      idx,
                                      "canBorrow",
                                      e.target.checked,
                                    )
                                  }
                                  className="h-4 w-4 rounded border-openbook-line text-openbook-600 focus:ring-openbook-500 cursor-pointer"
                                />
                              </div>
                            </div>
                            {copy.canBorrow && (
                              <div className="w-28 text-center">
                                <label className="block text-[10px] font-semibold text-openbook-600 mb-1 text-center">
                                  Rent Price ($)/Week
                                </label>
                                <input
                                  type="number"
                                  min="0"
                                  step="0.01"
                                  value={copy.rentPrice ?? ""}
                                  onChange={(e) =>
                                    updateCopyRow(
                                      idx,
                                      "rentPrice",
                                      e.target.value,
                                    )
                                  }
                                  className="w-full rounded-md border border-openbook-line bg-white px-3 py-1.5 text-sm text-center focus:border-openbook-500 focus:outline-hidden"
                                />
                              </div>
                            )}
                            <div className="flex items-center justify-center p-1.5 mb-0.5">
                              <button
                                type="button"
                                onClick={() => removeCopyRow(idx)}
                                className="text-red-500 hover:text-red-700 cursor-pointer"
                                title="Remove Row"
                              >
                                <Trash className="h-5 w-5" />
                              </button>
                            </div>
                          </div>
                        ))}
                      </div>
                    </div>
                  )}

                  <div className="mt-4 flex items-center justify-end gap-3 sm:col-span-2">
                    <Link
                      to="/admin"
                      className="cursor-pointer rounded-xl border border-openbook-line px-5 py-2.5 text-sm font-semibold text-openbook-700 transition hover:bg-openbook-50"
                    >
                      Cancel
                    </Link>
                    <button
                      type="submit"
                      disabled={submitting}
                      className="inline-flex cursor-pointer items-center gap-2 rounded-xl bg-openbook-600 px-6 py-2.5 text-sm font-semibold text-white shadow-xs transition hover:bg-openbook-700 disabled:bg-openbook-300"
                    >
                      {submitting ? (
                        <Loading
                          className="flex gap-2 items-center"
                          spinnerClassName="h-4 w-4 text-current"
                          message={
                            isEditMode ? "Saving Changes..." : "Adding Book..."
                          }
                        />
                      ) : isEditMode ? (
                        <span>Save Changes</span>
                      ) : isAudiobook ? (
                        <span>Add Audiobook</span>
                      ) : isEbook ? (
                        <span>Add eBook</span>
                      ) : isLocalDb ? (
                        <span>Add Copies</span>
                      ) : (
                        <span>Add Book</span>
                      )}
                    </button>
                  </div>
                </form>
              </div>
            )}
          </div>

          {/* Live Preview Card */}
          <div className="flex flex-col gap-4">
            <div className="surface-card sticky top-6 p-6 shadow-card">
              <h3 className="border-b border-openbook-line pb-3 font-serif text-lg font-bold text-openbook-900">
                Storefront Preview
              </h3>
              <p className="mt-1 text-xs text-openbook-500">
                How this book will appear to bookstore customers.
              </p>

              <div className="mt-5 overflow-hidden rounded-xl border border-openbook-line bg-openbook-50 p-4">
                {/* Hidden file input for cover image upload */}
                <input
                  ref={fileInputRef}
                  type="file"
                  accept="image/jpeg,image/png,image/webp"
                  className="hidden"
                  onChange={handleImageFileChange}
                />

                <div className="mx-auto flex h-48 w-32 items-center justify-center overflow-hidden rounded-md">
                  {coverPreview ? (
                    <div
                      className="group relative h-full w-full overflow-hidden rounded-md border border-openbook-line bg-white shadow-md cursor-pointer"
                      onClick={() => fileInputRef.current?.click()}
                      title="Click to replace image"
                    >
                      <img
                        src={coverPreview}
                        alt="Preview"
                        className="h-full w-full object-cover transition-opacity group-hover:opacity-90"
                      />
                      {/* Top right X button to remove image */}
                      <button
                        type="button"
                        onClick={handleRemoveCover}
                        aria-label="Remove cover image"
                        className="absolute top-1.5 right-1.5 z-10 flex h-6 w-6 items-center justify-center rounded-full bg-black/60 text-white hover:bg-black/80 transition-colors shadow-sm cursor-pointer"
                      >
                        <X className="h-3.5 w-3.5" />
                      </button>
                      <div className="absolute inset-x-0 bottom-0 bg-black/50 py-1 text-center text-[10px] font-medium text-white opacity-0 transition-opacity group-hover:opacity-100">
                        Click to change
                      </div>
                    </div>
                  ) : (
                    <button
                      type="button"
                      onClick={() => fileInputRef.current?.click()}
                      className="flex h-full w-full flex-col items-center justify-center rounded-md border-2 border-dashed border-openbook-300 bg-openbook-50/50 p-3 text-center transition-colors hover:border-openbook-500 hover:bg-openbook-100/60 cursor-pointer select-none"
                      title="Click to select cover image"
                    >
                      <Plus className="h-6 w-6 text-openbook-400" />
                      <span className="mt-1 text-xs font-semibold text-openbook-600">
                        Add Cover
                      </span>
                      <span className="mt-0.5 text-[10px] text-openbook-400">
                        JPG, PNG, WebP
                      </span>
                    </button>
                  )}
                </div>

                <div className="mt-4 text-center">
                  <span className="inline-block rounded-full bg-openbook-200 px-2.5 py-0.5 text-[11px] font-bold text-openbook-800">
                    {isAudiobook
                      ? "AUDIOBOOK"
                      : isEbook
                        ? "EBOOK"
                        : form.bookType || "BOOK"}
                  </span>
                  <h4 className="mt-2 font-sans text-base font-bold text-openbook-900 line-clamp-2">
                    {form.title ||
                      (isManualEntry
                        ? "Untitled Book"
                        : "Select a book to preview")}
                  </h4>
                  <p className="mt-1 text-xs text-openbook-600 line-clamp-1">
                    {form.authorNames ||
                      (isManualEntry ? "Unknown Author" : "Author(s)")}
                  </p>

                  <div className="mt-3 flex items-center justify-center gap-2">
                    <span className="font-sans text-lg font-bold text-openbook-900">
                      {(isDigital ? digitalPrice !== "" : form.price != null)
                        ? `$${Number(isDigital ? digitalPrice : form.price).toFixed(2)}`
                        : "—"}
                    </span>
                  </div>

                  {form.isbn13 && (
                    <div className="mt-2 font-mono text-[11px] text-openbook-500">
                      ISBN-13: {form.isbn13}
                    </div>
                  )}

                  {form.tags && form.tags.length > 0 && (
                    <div className="mt-3 flex flex-wrap justify-center gap-1">
                      {form.tags.map((tag) => (
                        <span
                          key={tag}
                          className="inline-block rounded-full bg-openbook-200/80 px-2 py-0.5 text-[10px] font-medium text-openbook-800"
                        >
                          {formatBookTag(tag)}
                        </span>
                      ))}
                    </div>
                  )}
                </div>
              </div>
            </div>
          </div>
        </div>
      </section>

      {/* Confirmation Pop-up Window */}
      {showSuccessModal && (
        <div
          role="dialog"
          aria-modal="true"
          aria-labelledby="success-modal-title"
          className="fixed inset-0 z-50 flex items-center justify-center p-4"
        >
          {/* Backdrop */}
          <div
            className="fixed inset-0 bg-black/40 backdrop-blur-xs transition-opacity"
            onClick={handleContinueAdding}
          />

          {/* Dialog Card */}
          <div className="surface-card relative z-10 w-full max-w-md overflow-hidden p-6 shadow-pop">
            {/* Top right close button */}
            <button
              type="button"
              onClick={handleContinueAdding}
              aria-label="Close"
              className="absolute top-4 right-4 inline-flex h-8 w-8 items-center justify-center rounded-lg text-openbook-400 hover:bg-openbook-100 hover:text-openbook-700 transition-colors cursor-pointer"
            >
              <X className="h-4 w-4" />
            </button>

            <div className="flex items-start gap-4">
              <div className="flex h-11 w-11 shrink-0 items-center justify-center rounded-xl bg-green-100 text-green-700">
                <Check className="h-6 w-6" />
              </div>

              <div className="flex-1 pr-4">
                <h3
                  id="success-modal-title"
                  className="text-lg font-bold text-openbook-900"
                >
                  {isEditMode
                    ? "Book Successfully Updated!"
                    : "Book Successfully Added!"}
                </h3>
                <p className="mt-2 text-sm text-openbook-700 leading-relaxed">
                  <span className="font-semibold text-openbook-900">
                    {successBookTitle}
                  </span>{" "}
                  has been {isEditMode ? "updated in" : "saved to"} the
                  bookstore inventory.
                </p>
                <p className="mt-1 text-xs text-openbook-500">
                  Select{" "}
                  <span className="font-medium text-openbook-700">
                    {isEditMode ? "Done" : "Continue Adding"}
                  </span>{" "}
                  to {isEditMode ? "return to add book" : "add another book"},
                  or{" "}
                  <span className="font-medium text-openbook-700">
                    Back to Console
                  </span>{" "}
                  to return to the admin panel.
                </p>
              </div>
            </div>

            <div className="mt-6 flex flex-col-reverse gap-2 sm:flex-row sm:justify-end sm:gap-3 pt-3 border-t border-openbook-line/70">
              <button
                type="button"
                onClick={handleContinueAdding}
                className="cursor-pointer rounded-xl border border-openbook-line bg-white px-5 py-2.5 text-sm font-semibold text-openbook-700 transition hover:bg-openbook-50 text-center"
              >
                {isEditMode ? "Done" : "Continue Adding"}
              </button>
              <button
                type="button"
                onClick={handleBackToConsole}
                className="cursor-pointer rounded-xl bg-openbook-600 px-5 py-2.5 text-sm font-semibold text-white shadow-xs transition hover:bg-openbook-700 text-center"
              >
                Back to Console
              </button>
            </div>
          </div>
        </div>
      )}
    </>
  );
}

const lockedInputClass =
  "w-full rounded-xl border border-openbook-line bg-paper-100/70 px-4 py-2.5 text-sm text-openbook-800 cursor-not-allowed select-text focus:outline-hidden";

function Field({
  label,
  hint,
  required,
  locked,
  className = "",
  children,
}: {
  label: string;
  hint?: string;
  required?: boolean;
  locked?: boolean;
  className?: string;
  children: React.ReactNode;
}) {
  return (
    <div className={className}>
      <div className="flex items-center justify-between">
        <label className="block text-xs font-semibold tracking-wider text-openbook-700">
          {label}
          {required && <span className="text-openbook-badge"> *</span>}
          {hint && (
            <span className="ml-2 font-normal text-openbook-500">({hint})</span>
          )}
        </label>
        {locked && (
          <span className="flex items-center gap-1 text-[10px] font-semibold text-openbook-500">
            <Lock className="h-3 w-3" />
            <span>Locked</span>
          </span>
        )}
      </div>
      <div className="mt-1.5">{children}</div>
    </div>
  );
}
