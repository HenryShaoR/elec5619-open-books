import { useEffect, useMemo, useState } from "react";
import { useNavigate, useParams } from "react-router-dom";
import { BackButton } from "../../components/BackButton";
import { Pagination } from "../../components/Pagination";
import { Loading } from "../../components/Loading";
import { ConfirmModal } from "../../components/ConfirmModal";
import {
  getBook,
  listEditionCopies,
  addEditionCopies,
  updateCopies,
  deleteCopies,
} from "../../api/admin";
import type {
  AdminCopyResponse,
  BookResponse,
  CopyRequest,
  UpdateCopiesPayload,
} from "../../types/book";
import {
  BookOpen,
  CheckSquare,
  CircleAlert,
  Layers,
  Plus,
  Search,
  Square,
  Trash2,
  X,
  Edit,
} from "lucide-react";

const PAGE_SIZE = 50;

export default function BookCopiesPage() {
  const navigate = useNavigate();
  const { id } = useParams<{ id: string }>();
  const editionId = Number(id);

  const [book, setBook] = useState<BookResponse | null>(null);
  const [copies, setCopies] = useState<AdminCopyResponse[]>([]);
  const [page, setPage] = useState(0);
  const [totalElements, setTotalElements] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");

  // Search by Copy ID
  const [copyIdInput, setCopyIdInput] = useState("");
  const [copyIdFilter, setCopyIdFilter] = useState<number | undefined>(
    undefined,
  );

  // Selection
  const [selectedIds, setSelectedIds] = useState<number[]>([]);

  // Modals
  const [showAddModal, setShowAddModal] = useState(false);
  const [showUpdateModal, setShowUpdateModal] = useState(false);
  const [showDeleteModal, setShowDeleteModal] = useState(false);
  const [actionLoading, setActionLoading] = useState(false);
  const [modalError, setModalError] = useState("");

  // Add Copy Form State
  const [addCondition, setAddCondition] = useState<boolean>(true);
  const [addBuyPrice, setAddBuyPrice] = useState<string>("");
  const [addCanBorrow, setAddCanBorrow] = useState<boolean>(false);
  const [addRentPrice, setAddRentPrice] = useState<string>("");
  const [addAmount, setAddAmount] = useState<number>(1);

  // Batch Update Form State
  const [updateStatus, setUpdateStatus] = useState<
    "keep" | "AVAILABLE" | "REMOVED"
  >("keep");
  const [updateCondition, setUpdateCondition] = useState<
    "keep" | "new" | "used"
  >("keep");
  const [updateBuyPrice, setUpdateBuyPrice] = useState<string>("");
  const [updateBorrowing, setUpdateBorrowing] = useState<
    "keep" | "enable" | "disable"
  >("keep");
  const [updateRentPrice, setUpdateRentPrice] = useState<string>("");
  const [refreshTrigger, setRefreshTrigger] = useState(0);

  // Fetch book details
  useEffect(() => {
    if (!editionId || isNaN(editionId)) return;
    let cancelled = false;

    getBook(editionId)
      .then((res) => {
        if (cancelled) return;
        setBook(res);
        if (res.bookType === "EBOOK" || res.bookType === "AUDIOBOOK") {
          setLoading(false);
        }
      })
      .catch((err: unknown) => {
        if (cancelled) return;
        setError(
          err instanceof Error ? err.message : "Failed to load book details.",
        );
        setLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [editionId]);

  // Fetch copies (only for physical books)
  useEffect(() => {
    if (!editionId || isNaN(editionId) || !book || book.bookType === "EBOOK") {
      return;
    }
    let cancelled = false;

    listEditionCopies(editionId, copyIdFilter, page, PAGE_SIZE)
      .then((res) => {
        if (cancelled) return;
        setCopies(res.content);
        setTotalElements(res.totalElements);
        setTotalPages(res.totalPages);
        setError("");
        setLoading(false);
      })
      .catch((err: unknown) => {
        if (cancelled) return;
        setError(
          err instanceof Error ? err.message : "Failed to load book copies.",
        );
        setLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [editionId, page, copyIdFilter, refreshTrigger, book]);

  // Copies on current page that can be selected (AVAILABLE or REMOVED)
  const isCopySelectable = (c: AdminCopyResponse) =>
    c.status === "AVAILABLE" || c.status === "REMOVED";

  const selectableCopiesOnPage = useMemo(
    () => copies.filter(isCopySelectable),
    [copies],
  );

  const isAllSelected =
    selectableCopiesOnPage.length > 0 &&
    selectableCopiesOnPage.every((c) => selectedIds.includes(c.id));

  const isSomeSelected =
    selectableCopiesOnPage.some((c) => selectedIds.includes(c.id)) &&
    !isAllSelected;

  const handleSelectAll = () => {
    if (isAllSelected) {
      // Unselect current page's copies
      setSelectedIds((prev) =>
        prev.filter((id) => !selectableCopiesOnPage.some((c) => c.id === id)),
      );
    } else {
      // Add all selectable on current page
      const currentIds = new Set(selectedIds);
      selectableCopiesOnPage.forEach((c) => currentIds.add(c.id));
      setSelectedIds(Array.from(currentIds));
    }
  };

  const handleToggleRow = (copyId: number, selectable: boolean) => {
    if (!selectable) return;
    setSelectedIds((prev) =>
      prev.includes(copyId)
        ? prev.filter((id) => id !== copyId)
        : [...prev, copyId],
    );
  };

  const handleSearchSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    setLoading(true);
    setPage(0);
    const parsed = parseInt(copyIdInput.trim().replace(/^#/, ""), 10);
    setCopyIdFilter(!isNaN(parsed) && parsed > 0 ? parsed : undefined);
  };

  const handleClearSearch = () => {
    setLoading(true);
    setCopyIdInput("");
    setCopyIdFilter(undefined);
    setPage(0);
  };

  // Add copies action
  const handleAddSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setModalError("");
    const buyPriceNum = parseFloat(addBuyPrice);
    if (isNaN(buyPriceNum) || buyPriceNum < 0) {
      setModalError("Please enter a valid buy price.");
      return;
    }

    let rentPriceNum: number | null = null;
    if (addCanBorrow) {
      rentPriceNum = parseFloat(addRentPrice);
      if (isNaN(rentPriceNum) || rentPriceNum < 0) {
        setModalError("Please enter a valid rent price for borrowing.");
        return;
      }
    }

    const payload: CopyRequest[] = [
      {
        isNew: addCondition,
        buyPrice: buyPriceNum,
        rentPrice: rentPriceNum,
        amount: addAmount > 0 ? addAmount : 1,
      },
    ];

    setActionLoading(true);
    try {
      await addEditionCopies(editionId, payload);
      setShowAddModal(false);
      // Reset form
      setAddBuyPrice("");
      setAddRentPrice("");
      setAddCanBorrow(false);
      setAddAmount(1);
      setLoading(true);
      setRefreshTrigger((prev) => prev + 1);
    } catch (err: unknown) {
      setModalError(
        err instanceof Error ? err.message : "Failed to add copies.",
      );
    } finally {
      setActionLoading(false);
    }
  };

  // Batch update action
  const handleUpdateSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setModalError("");

    const payload: UpdateCopiesPayload = {
      copyIds: selectedIds,
    };

    if (updateStatus !== "keep") {
      payload.status = updateStatus;
    }

    if (updateCondition !== "keep") {
      payload.isNew = updateCondition === "new";
    }

    if (updateBuyPrice.trim()) {
      const parsedBuy = parseFloat(updateBuyPrice);
      if (isNaN(parsedBuy) || parsedBuy < 0) {
        setModalError("Please enter a valid buy price.");
        return;
      }
      payload.buyPrice = parsedBuy;
    }

    if (updateBorrowing === "disable") {
      payload.canBorrow = false;
      payload.rentPrice = null;
    } else if (updateBorrowing === "enable") {
      const parsedRent = parseFloat(updateRentPrice);
      if (isNaN(parsedRent) || parsedRent < 0) {
        setModalError(
          "Please enter a valid rent price when enabling borrowing.",
        );
        return;
      }
      payload.canBorrow = true;
      payload.rentPrice = parsedRent;
    }

    setActionLoading(true);
    try {
      await updateCopies(editionId, payload);
      setShowUpdateModal(false);
      setSelectedIds([]);
      // Reset update fields
      setUpdateStatus("keep");
      setUpdateCondition("keep");
      setUpdateBuyPrice("");
      setUpdateBorrowing("keep");
      setUpdateRentPrice("");
      setLoading(true);
      setRefreshTrigger((prev) => prev + 1);
    } catch (err: unknown) {
      setModalError(
        err instanceof Error ? err.message : "Failed to update copies.",
      );
    } finally {
      setActionLoading(false);
    }
  };

  // Batch delete action
  const handleDeleteConfirm = async () => {
    setActionLoading(true);
    try {
      await deleteCopies(editionId, selectedIds);
      setShowDeleteModal(false);
      setSelectedIds([]);
      // If deleted items might have emptied current page, adjust page if needed
      const remainingTotal = totalElements - selectedIds.length;
      const maxPages = Math.max(1, Math.ceil(remainingTotal / PAGE_SIZE));
      const nextPage = page >= maxPages ? Math.max(0, maxPages - 1) : page;
      setPage(nextPage);
      setLoading(true);
      setRefreshTrigger((prev) => prev + 1);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : "Failed to delete copies.");
      setShowDeleteModal(false);
    } finally {
      setActionLoading(false);
    }
  };

  if (!editionId || isNaN(editionId)) {
    return (
      <div className="space-y-6">
        <div>
          <BackButton to="/admin" label="Back to Books" />
        </div>
        <div className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm font-medium text-red-700">
          Invalid Book ID.
        </div>
      </div>
    );
  }

  return (
    <div className="space-y-6 max-w-8xl">
      {/* Top Navigation & Header */}
      <BackButton />

      {/* Book Summary Card */}
      {book ? (
        <div className="surface-card p-6 shadow-card">
          <div className="flex flex-col gap-6 sm:flex-row sm:items-center sm:justify-between">
            <div className="flex items-center gap-5">
              {book.coverImage ? (
                <img
                  src={book.coverImage}
                  alt={book.title}
                  className="h-24 w-18 shrink-0 rounded-lg object-cover shadow-xs border border-openbook-line"
                />
              ) : (
                <div className="flex h-24 w-18 shrink-0 items-center justify-center rounded-lg bg-paper-100 border border-openbook-line text-paper-300">
                  <BookOpen className="h-8 w-8" />
                </div>
              )}
              <div className="space-y-1">
                <div className="flex flex-wrap items-center gap-2">
                  <h1 className="font-serif text-xl font-bold text-openbook-900 leading-tight">
                    {book.title}
                  </h1>
                  {book.bookType && (
                    <span className="chip bg-paper-100 text-openbook-700 ring-1 ring-openbook-line">
                      {book.bookType}
                    </span>
                  )}
                </div>
                <p className="text-sm font-medium text-openbook-600">
                  {book.authors && book.authors.length > 0
                    ? book.authors.join(", ")
                    : "Unknown Author"}
                </p>
                <div className="flex flex-wrap items-center gap-4 text-xs text-openbook-500 font-mono pt-1">
                  {book.isbn13 && <span>ISBN: {book.isbn13}</span>}
                  {book.price != null && (
                    <span className="font-sans font-semibold text-openbook-800 tabular-nums">
                      List: ${Number(book.price).toFixed(2)}
                    </span>
                  )}
                </div>
              </div>
            </div>

            {/* Standalone Add Copies Button (physical books only) */}
            {book.bookType !== "EBOOK" && book.bookType !== "AUDIOBOOK" && (
              <div className="flex shrink-0 items-center gap-3">
                <button
                  type="button"
                  onClick={() => {
                    setModalError("");
                    setShowAddModal(true);
                  }}
                  className="btn btn-primary px-4 py-2 text-xs font-semibold"
                >
                  <Plus className="h-4 w-4" />
                  <span>Add Copies</span>
                </button>
              </div>
            )}
          </div>
        </div>
      ) : loading ? (
        <Loading
          className="flex justify-center py-6 text-openbook-500"
          spinnerClassName="h-6 w-6 text-openbook-600"
          message="Loading book details…"
        />
      ) : null}

      {/* Error alert */}
      {error && (
        <div className="flex items-center justify-between rounded-xl border border-red-200 bg-red-50 p-4 text-sm font-medium text-red-700 shadow-xs">
          <div className="flex items-center gap-2">
            <CircleAlert className="h-4 w-4 shrink-0" />
            <span>{error}</span>
          </div>
          <button
            type="button"
            onClick={() => setError("")}
            className="text-red-500 hover:text-red-700 p-1 cursor-pointer"
          >
            ✕
          </button>
        </div>
      )}

      {book?.bookType === "EBOOK" || book?.bookType === "AUDIOBOOK" ? (
        <div className="surface-card p-10 text-center shadow-card space-y-4">
          <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-2xl bg-sky-50 text-sky-700 ring-1 ring-sky-200/70">
            <BookOpen className="h-7 w-7" />
          </div>
          <div className="max-w-md mx-auto space-y-2">
            <h2 className="font-serif text-lg font-bold text-openbook-900">
              {book.bookType === "AUDIOBOOK"
                ? "Digital Audiobook — No Physical Copies"
                : "Digital eBook — No Physical Copies"}
            </h2>
            <p className="text-sm text-openbook-600 leading-relaxed">
              {book.bookType === "AUDIOBOOK"
                ? "This title is delivered electronically to listeners upon purchase. Digital audiobooks do not have physical copies in warehouse inventory."
                : "This title is delivered electronically to readers upon purchase. Digital eBooks do not have physical copies in warehouse inventory."}
            </p>
          </div>
          <div className="pt-2">
            <button
              type="button"
              onClick={() => navigate("/admin")}
              className="btn btn-secondary px-4 py-2 text-xs font-semibold"
            >
              Return to Books
            </button>
          </div>
        </div>
      ) : (
        /* Copies Table Container */
        <div className="surface-card overflow-hidden shadow-card">
          {/* Table Header Controls */}
          <div className="flex flex-col gap-3 border-b border-openbook-line bg-paper-50 p-4 sm:flex-row sm:items-center sm:justify-between">
            <div>
              <h2 className="font-serif text-base font-bold text-openbook-900">
                Copies Inventory ({totalElements} total)
              </h2>
              <p className="text-xs text-openbook-500">
                Individual physical copies available or previously listed in
                stock.
              </p>
            </div>

            {/* Search by Copy ID */}
            <form
              onSubmit={handleSearchSubmit}
              className="flex items-center gap-2"
            >
              <div className="relative">
                <Search className="pointer-events-none absolute left-3 top-1/2 h-3.5 w-3.5 -translate-y-1/2 text-openbook-400" />
                <input
                  type="text"
                  value={copyIdInput}
                  onChange={(e) => setCopyIdInput(e.target.value)}
                  placeholder="Search Copy ID (e.g. 104)..."
                  className="w-80 rounded-xl border border-openbook-line bg-white py-1.5 pl-8 pr-7 text-xs text-openbook-900 placeholder:text-openbook-400 focus:border-openbook-600 focus:outline-hidden focus:ring-1 focus:ring-openbook-600"
                />
                {copyIdInput && (
                  <button
                    type="button"
                    onClick={handleClearSearch}
                    className="absolute right-2 top-1/2 -translate-y-1/2 text-openbook-400 hover:text-openbook-700"
                  >
                    <X className="h-3 w-3" />
                  </button>
                )}
              </div>
              <button
                type="submit"
                className="btn btn-primary px-3 py-1.5 text-xs font-semibold"
              >
                Filter
              </button>
            </form>
          </div>

          {/* Batch Action Toolbar (Visible when rows selected) */}
          {selectedIds.length > 0 && (
            <div className="flex flex-wrap items-center justify-between gap-3 border-b border-openbook-200 bg-openbook-100/70 px-4 py-2.5">
              <div className="flex items-center gap-2 text-xs font-semibold text-openbook-900">
                <span className="flex h-5 w-5 items-center justify-center rounded-full bg-openbook-600 text-[10px] font-bold text-white">
                  {selectedIds.length}
                </span>
                <span>copies selected</span>
              </div>
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => {
                    setModalError("");
                    setShowUpdateModal(true);
                  }}
                  className="inline-flex cursor-pointer items-center gap-1.5 rounded-lg bg-openbook-600 px-3 py-1.5 text-xs font-semibold text-white shadow-2xs transition hover:bg-openbook-700"
                >
                  <Edit className="h-3.5 w-3.5" />
                  <span>Update Selected</span>
                </button>
                <button
                  type="button"
                  onClick={() => setShowDeleteModal(true)}
                  className="inline-flex cursor-pointer items-center gap-1.5 rounded-lg bg-red-600 px-3 py-1.5 text-xs font-semibold text-white shadow-2xs transition hover:bg-red-700"
                >
                  <Trash2 className="h-3.5 w-3.5" />
                  <span>Delete Selected</span>
                </button>
                <button
                  type="button"
                  onClick={() => setSelectedIds([])}
                  className="cursor-pointer rounded-lg border border-openbook-line bg-white px-2.5 py-1.5 text-xs font-medium text-openbook-700 hover:bg-openbook-50"
                >
                  Clear
                </button>
              </div>
            </div>
          )}

          {/* Table Content */}
          {loading ? (
            <Loading
              className="flex flex-col items-center justify-center gap-3 py-16 text-openbook-500"
              spinnerClassName="h-7 w-7 text-openbook-600"
              message="Loading copies…"
            />
          ) : copies.length === 0 ? (
            <div className="p-12 text-center">
              <Layers className="mx-auto h-12 w-12 text-openbook-300" />
              <p className="mt-3 text-base font-semibold text-openbook-800">
                {copyIdFilter
                  ? `No copy found with ID #${copyIdFilter}`
                  : "No copies in stock"}
              </p>
              <p className="mt-1 text-sm text-openbook-500">
                {copyIdFilter
                  ? "Check the copy ID or clear the filter."
                  : 'Use the "Add Copies" button above to add inventory for this book.'}
              </p>
              {copyIdFilter && (
                <button
                  type="button"
                  onClick={handleClearSearch}
                  className="mt-4 inline-flex items-center gap-1.5 rounded-lg border border-openbook-line bg-white px-3.5 py-1.5 text-xs font-semibold text-openbook-700 hover:bg-openbook-50"
                >
                  Clear Filter
                </button>
              )}
            </div>
          ) : (
            <div className="overflow-x-auto">
              <table className="w-full text-left border-collapse text-[14px]">
                <thead className="border-b border-openbook-line bg-paper-100/80 text-[11px] font-bold uppercase tracking-wider text-openbook-600">
                  <tr>
                    <th className="w-12 px-4 py-3.5 text-center">
                      <button
                        type="button"
                        onClick={handleSelectAll}
                        className="cursor-pointer text-openbook-600 hover:text-openbook-900"
                        title={
                          isAllSelected
                            ? "Deselect all"
                            : "Select all available on page"
                        }
                      >
                        {isAllSelected ? (
                          <CheckSquare className="h-4 w-4 text-openbook-600" />
                        ) : isSomeSelected ? (
                          <div className="flex h-4 w-4 items-center justify-center rounded border border-openbook-600 bg-openbook-100 text-openbook-600 font-bold text-[10px]">
                            -
                          </div>
                        ) : (
                          <Square className="h-4 w-4 text-openbook-400" />
                        )}
                      </button>
                    </th>
                    <th className="w-24 px-3 py-3.5 font-semibold">Copy ID</th>
                    <th className="w-32 px-3 py-3.5 text-center font-semibold">
                      Condition
                    </th>
                    <th className="w-32 px-3 py-3.5 text-center font-semibold">
                      Buy Price
                    </th>
                    <th className="w-32 px-3 py-3.5 text-center font-semibold">
                      Rent Price
                    </th>
                    <th className="w-32 px-3 py-3.5 text-center font-semibold">
                      Status
                    </th>
                    <th className="px-4 py-3.5 text-left font-semibold">
                      Uploader
                    </th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-openbook-line/50">
                  {copies.map((copy) => {
                    const isSelected = selectedIds.includes(copy.id);
                    const selectable = isCopySelectable(copy);
                    return (
                      <tr
                        key={copy.id}
                        onClick={() => handleToggleRow(copy.id, selectable)}
                        className={`transition-colors ${
                          selectable
                            ? isSelected
                              ? "bg-openbook-50/80 cursor-pointer"
                              : "hover:bg-openbook-50/40 cursor-pointer"
                            : "bg-gray-50/60 opacity-75 cursor-not-allowed"
                        }`}
                      >
                        {/* Checkbox */}
                        <td
                          className="px-4 py-3.5 text-center"
                          onClick={(e) => e.stopPropagation()}
                        >
                          <input
                            type="checkbox"
                            checked={isSelected}
                            disabled={!selectable}
                            onChange={() =>
                              handleToggleRow(copy.id, selectable)
                            }
                            title={
                              !selectable
                                ? "Sold or rented copies cannot be selected"
                                : ""
                            }
                            className="h-4 w-4 rounded border-openbook-300 text-openbook-600 focus:ring-openbook-500 disabled:opacity-40 cursor-pointer disabled:cursor-not-allowed"
                          />
                        </td>

                        {/* Copy ID */}
                        <td className="px-3 py-3.5 font-mono text-xs font-semibold text-openbook-900">
                          #{copy.id}
                        </td>

                        {/* Condition */}
                        <td className="px-3 py-3.5 text-center">
                          {copy.isNew ? (
                            <span className="chip bg-emerald-50 border border-emerald-200 text-emerald-800">
                              Brand New
                            </span>
                          ) : (
                            <span className="chip bg-gold-100 text-gold-600">
                              Pre-Owned
                            </span>
                          )}
                        </td>

                        {/* Buy Price */}
                        <td className="px-3 py-3.5 text-center font-medium tabular-nums text-openbook-800">
                          {copy.buyPrice == null
                            ? "—"
                            : `$${Number(copy.buyPrice).toFixed(2)}`}
                        </td>

                        {/* Rent Price */}
                        <td className="px-3 py-3.5 text-center font-medium tabular-nums text-openbook-800">
                          {copy.rentPrice == null ? (
                            <span className="text-paper-300 text-xs">
                              Not rentable
                            </span>
                          ) : (
                            `$${Number(copy.rentPrice).toFixed(2)}`
                          )}
                        </td>

                        {/* Status */}
                        <td className="px-3 py-3.5 text-center">
                          {copy.status === "AVAILABLE" ? (
                            <span className="chip bg-emerald-50 border border-emerald-200 text-emerald-800 gap-1">
                              <span className="h-1.5 w-1.5 rounded-full bg-emerald-600" />
                              Available
                            </span>
                          ) : copy.status === "REMOVED" ? (
                            <span className="chip bg-red-50 border border-red-200 text-red-700 gap-1">
                              <span className="h-1.5 w-1.5 rounded-full bg-red-500" />
                              Removed
                            </span>
                          ) : copy.status === "RENTED" ? (
                            <span className="chip bg-sky-50 border border-sky-200 text-sky-800 gap-1">
                              <span className="h-1.5 w-1.5 rounded-full bg-sky-600" />
                              Rented
                            </span>
                          ) : (
                            <span className="chip bg-paper-100 border border-openbook-line text-openbook-600 gap-1">
                              <span className="h-1.5 w-1.5 rounded-full bg-openbook-400" />
                              Sold
                            </span>
                          )}
                        </td>

                        {/* Uploader */}
                        <td className="px-4 py-3.5 text-left font-mono text-xs text-openbook-600 truncate max-w-[200px]">
                          {copy.uploadedByEmail || "—"}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}

          {/* Pagination Navigator - Always Visible */}
          <div className="border-t border-openbook-line/60 bg-white px-4 py-3">
            <Pagination
              currentPage={page + 1}
              totalPages={totalPages}
              totalItems={totalElements}
              pageSize={PAGE_SIZE}
              onPageChange={(p) => setPage(p - 1)}
              className="flex flex-col items-center justify-between gap-4 sm:flex-row"
              itemLabel="copies"
            />
          </div>
        </div>
      )}

      {/* Modal: Add Copies */}
      {book?.bookType !== "EBOOK" && showAddModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/40 backdrop-blur-xs">
          <div className="surface-card w-full max-w-md p-6 shadow-pop space-y-4">
            <div className="flex items-center justify-between border-b border-openbook-line pb-3">
              <h3 className="text-base font-bold text-openbook-900">
                Add Copies
              </h3>
              <button
                type="button"
                onClick={() => setShowAddModal(false)}
                className="text-openbook-400 hover:text-openbook-700"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            {modalError && (
              <div className="rounded-xl border border-red-200 bg-red-50 p-3 text-xs text-red-700">
                {modalError}
              </div>
            )}

            <form onSubmit={handleAddSubmit} className="space-y-4">
              {/* Condition */}
              <div>
                <label className="block text-xs font-semibold text-openbook-700 mb-1">
                  Condition
                </label>
                <div className="grid grid-cols-2 gap-2">
                  <button
                    type="button"
                    onClick={() => setAddCondition(true)}
                    className={`cursor-pointer rounded-xl border py-2 text-xs font-semibold transition ${
                      addCondition
                        ? "border-openbook-600 bg-openbook-50 text-openbook-900"
                        : "border-openbook-line bg-white text-openbook-600 hover:bg-openbook-50/50"
                    }`}
                  >
                    Brand New
                  </button>
                  <button
                    type="button"
                    onClick={() => setAddCondition(false)}
                    className={`cursor-pointer rounded-xl border py-2 text-xs font-semibold transition ${
                      !addCondition
                        ? "border-openbook-600 bg-openbook-50 text-openbook-900"
                        : "border-openbook-line bg-white text-openbook-600 hover:bg-openbook-50/50"
                    }`}
                  >
                    Pre-Owned
                  </button>
                </div>
              </div>

              {/* Buy Price */}
              <div>
                <label className="block text-xs font-semibold text-openbook-700 mb-1">
                  Buy Price ($)
                </label>
                <input
                  type="number"
                  step="0.01"
                  min="0"
                  required
                  value={addBuyPrice}
                  onChange={(e) => setAddBuyPrice(e.target.value)}
                  placeholder="e.g. 19.99"
                  className="w-full rounded-xl border border-openbook-line px-3 py-2 text-xs text-openbook-900 focus:border-openbook-600 focus:outline-hidden"
                />
              </div>

              {/* Borrowing */}
              <div className="space-y-2 rounded-xl border border-openbook-line/80 bg-openbook-50/40 p-3">
                <label className="flex items-center gap-2 text-xs font-semibold text-openbook-800 cursor-pointer">
                  <input
                    type="checkbox"
                    checked={addCanBorrow}
                    onChange={(e) => setAddCanBorrow(e.target.checked)}
                    className="h-4 w-4 rounded border-openbook-300 text-openbook-600 focus:ring-openbook-500"
                  />
                  <span>Allow Borrowing / Renting</span>
                </label>

                {addCanBorrow && (
                  <div className="pt-1">
                    <label className="block text-[11px] font-semibold text-openbook-700 mb-1">
                      Rent Price ($)
                    </label>
                    <input
                      type="number"
                      step="0.01"
                      min="0"
                      required={addCanBorrow}
                      value={addRentPrice}
                      onChange={(e) => setAddRentPrice(e.target.value)}
                      placeholder="e.g. 4.99"
                      className="w-full rounded-xl border border-openbook-line bg-white px-3 py-2 text-xs text-openbook-900 focus:border-openbook-600 focus:outline-hidden"
                    />
                  </div>
                )}
              </div>

              {/* Quantity */}
              <div>
                <label className="block text-xs font-semibold text-openbook-700 mb-1">
                  Number of Copies to Add
                </label>
                <input
                  type="number"
                  min="1"
                  max="100"
                  required
                  value={addAmount}
                  onChange={(e) =>
                    setAddAmount(parseInt(e.target.value, 10) || 1)
                  }
                  className="w-full rounded-xl border border-openbook-line px-3 py-2 text-xs text-openbook-900 focus:border-openbook-600 focus:outline-hidden"
                />
              </div>

              {/* Actions */}
              <div className="flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setShowAddModal(false)}
                  disabled={actionLoading}
                  className="cursor-pointer rounded-xl border border-openbook-line px-4 py-2 text-xs font-semibold text-openbook-700 hover:bg-openbook-50"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={actionLoading}
                  className="cursor-pointer rounded-xl bg-openbook-600 px-4 py-2 text-xs font-semibold text-white hover:bg-openbook-700 shadow-xs disabled:opacity-50"
                >
                  {actionLoading ? "Adding..." : "Add Copies"}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Modal: Batch Update Selected Copies */}
      {showUpdateModal && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/40 backdrop-blur-xs">
          <div className="surface-card w-full max-w-md p-6 shadow-pop space-y-4">
            <div className="flex items-center justify-between border-b border-openbook-line pb-3">
              <div>
                <h3 className="text-base font-bold text-openbook-900">
                  Update {selectedIds.length} Copies
                </h3>
                <p className="text-xs text-openbook-500">
                  Select fields to batch update across selected copies.
                </p>
              </div>
              <button
                type="button"
                onClick={() => setShowUpdateModal(false)}
                className="text-openbook-400 hover:text-openbook-700"
              >
                <X className="h-5 w-5" />
              </button>
            </div>

            {modalError && (
              <div className="rounded-xl border border-red-200 bg-red-50 p-3 text-xs text-red-700">
                {modalError}
              </div>
            )}

            <form onSubmit={handleUpdateSubmit} className="space-y-4">
              {/* Status */}
              <div>
                <label className="block text-xs font-semibold text-openbook-700 mb-1">
                  Status
                </label>
                <div className="grid grid-cols-3 gap-2">
                  <button
                    type="button"
                    onClick={() => setUpdateStatus("keep")}
                    className={`cursor-pointer rounded-xl border py-2 text-xs font-semibold transition ${
                      updateStatus === "keep"
                        ? "border-openbook-600 bg-openbook-50 text-openbook-900"
                        : "border-openbook-line bg-white text-openbook-600 hover:bg-openbook-50/50"
                    }`}
                  >
                    Keep Current
                  </button>
                  <button
                    type="button"
                    onClick={() => setUpdateStatus("AVAILABLE")}
                    className={`cursor-pointer rounded-xl border py-2 text-xs font-semibold transition ${
                      updateStatus === "AVAILABLE"
                        ? "border-emerald-600 bg-emerald-50 text-emerald-900"
                        : "border-openbook-line bg-white text-openbook-600 hover:bg-openbook-50/50"
                    }`}
                  >
                    Available
                  </button>
                  <button
                    type="button"
                    onClick={() => setUpdateStatus("REMOVED")}
                    className={`cursor-pointer rounded-xl border py-2 text-xs font-semibold transition ${
                      updateStatus === "REMOVED"
                        ? "border-red-500 bg-red-50 text-red-800"
                        : "border-openbook-line bg-white text-openbook-600 hover:bg-openbook-50/50"
                    }`}
                  >
                    Removed
                  </button>
                </div>
              </div>

              {/* Condition */}
              <div>
                <label className="block text-xs font-semibold text-openbook-700 mb-1">
                  Condition
                </label>
                <div className="grid grid-cols-3 gap-2">
                  <button
                    type="button"
                    onClick={() => setUpdateCondition("keep")}
                    className={`cursor-pointer rounded-xl border py-2 text-xs font-semibold transition ${
                      updateCondition === "keep"
                        ? "border-openbook-600 bg-openbook-50 text-openbook-900"
                        : "border-openbook-line bg-white text-openbook-600 hover:bg-openbook-50/50"
                    }`}
                  >
                    Keep Current
                  </button>
                  <button
                    type="button"
                    onClick={() => setUpdateCondition("new")}
                    className={`cursor-pointer rounded-xl border py-2 text-xs font-semibold transition ${
                      updateCondition === "new"
                        ? "border-openbook-600 bg-openbook-50 text-openbook-900"
                        : "border-openbook-line bg-white text-openbook-600 hover:bg-openbook-50/50"
                    }`}
                  >
                    Brand New
                  </button>
                  <button
                    type="button"
                    onClick={() => setUpdateCondition("used")}
                    className={`cursor-pointer rounded-xl border py-2 text-xs font-semibold transition ${
                      updateCondition === "used"
                        ? "border-openbook-600 bg-openbook-50 text-openbook-900"
                        : "border-openbook-line bg-white text-openbook-600 hover:bg-openbook-50/50"
                    }`}
                  >
                    Pre-Owned
                  </button>
                </div>
              </div>

              {/* Buy Price */}
              <div>
                <label className="block text-xs font-semibold text-openbook-700 mb-1">
                  New Buy Price ($)
                </label>
                <input
                  type="number"
                  step="0.01"
                  min="0"
                  value={updateBuyPrice}
                  onChange={(e) => setUpdateBuyPrice(e.target.value)}
                  placeholder="Leave blank to keep existing prices"
                  className="w-full rounded-xl border border-openbook-line px-3 py-2 text-xs text-openbook-900 focus:border-openbook-600 focus:outline-hidden"
                />
              </div>

              {/* Borrowing / Rent Price */}
              <div className="space-y-2 rounded-xl border border-openbook-line/80 bg-openbook-50/40 p-3">
                <label className="block text-xs font-semibold text-openbook-800">
                  Borrowing / Renting
                </label>
                <div className="grid grid-cols-3 gap-2">
                  <button
                    type="button"
                    onClick={() => setUpdateBorrowing("keep")}
                    className={`cursor-pointer rounded-xl border py-2 text-xs font-semibold transition ${
                      updateBorrowing === "keep"
                        ? "border-openbook-600 bg-white text-openbook-900 font-bold"
                        : "border-openbook-line bg-white/70 text-openbook-600 hover:bg-white"
                    }`}
                  >
                    Keep Current
                  </button>
                  <button
                    type="button"
                    onClick={() => setUpdateBorrowing("enable")}
                    className={`cursor-pointer rounded-xl border py-2 text-xs font-semibold transition ${
                      updateBorrowing === "enable"
                        ? "border-openbook-600 bg-white text-openbook-900 font-bold"
                        : "border-openbook-line bg-white/70 text-openbook-600 hover:bg-white"
                    }`}
                  >
                    Enable
                  </button>
                  <button
                    type="button"
                    onClick={() => setUpdateBorrowing("disable")}
                    className={`cursor-pointer rounded-xl border py-2 text-xs font-semibold transition ${
                      updateBorrowing === "disable"
                        ? "border-openbook-600 bg-white text-openbook-900 font-bold"
                        : "border-openbook-line bg-white/70 text-openbook-600 hover:bg-white"
                    }`}
                  >
                    Disable
                  </button>
                </div>

                {updateBorrowing === "enable" && (
                  <div className="pt-2">
                    <label className="block text-[11px] font-semibold text-openbook-700 mb-1">
                      New Rent Price ($)
                    </label>
                    <input
                      type="number"
                      step="0.01"
                      min="0"
                      required
                      value={updateRentPrice}
                      onChange={(e) => setUpdateRentPrice(e.target.value)}
                      placeholder="e.g. 5.00"
                      className="w-full rounded-xl border border-openbook-line bg-white px-3 py-2 text-xs text-openbook-900 focus:border-openbook-600 focus:outline-hidden"
                    />
                  </div>
                )}
              </div>

              {/* Actions */}
              <div className="flex justify-end gap-2 pt-2">
                <button
                  type="button"
                  onClick={() => setShowUpdateModal(false)}
                  disabled={actionLoading}
                  className="cursor-pointer rounded-xl border border-openbook-line px-4 py-2 text-xs font-semibold text-openbook-700 hover:bg-openbook-50"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={actionLoading}
                  className="cursor-pointer rounded-xl bg-openbook-600 px-4 py-2 text-xs font-semibold text-white hover:bg-openbook-700 shadow-xs disabled:opacity-50"
                >
                  {actionLoading ? "Updating..." : "Apply Updates"}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* Confirmation Modal: Batch Delete */}
      <ConfirmModal
        isOpen={showDeleteModal}
        title="Confirm Batch Deletion"
        isLoading={actionLoading}
        confirmText={`Delete ${selectedIds.length} Copies`}
        cancelText="Cancel"
        onConfirm={handleDeleteConfirm}
        onClose={() => {
          if (!actionLoading) setShowDeleteModal(false);
        }}
        message={
          <div className="space-y-3">
            <p>
              Are you sure you want to permanently delete{" "}
              <span className="font-semibold text-openbook-900">
                {selectedIds.length}
              </span>{" "}
              selected copies of{" "}
              <span className="font-semibold text-openbook-900">
                {book?.title}
              </span>
              ?
            </p>
            <p className="text-xs text-openbook-500">
              Only available physical copies will be deleted. Any copies with
              associated orders or rentals are protected. This action cannot be
              undone.
            </p>
          </div>
        }
      />
    </div>
  );
}
