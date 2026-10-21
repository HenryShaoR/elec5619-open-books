import { useEffect } from "react";
import { Info, Trash, X } from "lucide-react";
import { Loading } from "./Loading";

interface ConfirmModalProps {
  isOpen: boolean;
  title: string;
  message: React.ReactNode;
  confirmText?: string;
  cancelText?: string;
  isDestructive?: boolean;
  isLoading?: boolean;
  loadingText?: string;
  onConfirm: () => void;
  onClose: () => void;
}

export function ConfirmModal({
  isOpen,
  title,
  message,
  confirmText = "Delete",
  cancelText = "Cancel",
  isDestructive = true,
  isLoading = false,
  loadingText = "Deleting...",
  onConfirm,
  onClose,
}: ConfirmModalProps) {
  useEffect(() => {
    if (!isOpen) return;

    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape" && !isLoading) {
        onClose();
      }
    };

    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, [isOpen, isLoading, onClose]);

  if (!isOpen) return null;

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="modal-title"
      className="fixed inset-0 z-50 flex items-center justify-center p-4"
    >
      {/* Backdrop */}
      <div
        className="fixed inset-0 bg-black/40 backdrop-blur-xs transition-opacity"
        onClick={isLoading ? undefined : onClose}
      />

      {/* Modal Dialog */}
      <div className="surface-card relative z-10 w-full max-w-md overflow-hidden p-6 sm:p-7 shadow-pop">
        {/* Close cross (x) in top right corner */}
        <button
          type="button"
          onClick={onClose}
          disabled={isLoading}
          aria-label="Close modal"
          className="absolute top-4 right-4 inline-flex h-8 w-8 items-center justify-center rounded-lg text-openbook-400 hover:bg-paper-100 hover:text-openbook-700 transition-colors cursor-pointer disabled:opacity-50"
        >
          <X className="h-4 w-4" />
        </button>

        <div className="flex items-start gap-4">
          <div
            className={`flex h-10 w-10 shrink-0 items-center justify-center rounded-xl ${
              isDestructive
                ? "bg-red-50 text-red-600 border border-red-200"
                : "bg-openbook-100 text-openbook-700"
            }`}
          >
            {isDestructive ? (
              <Trash className="h-5 w-5" />
            ) : (
              <Info className="h-5 w-5" />
            )}
          </div>

          <div className="flex-1 pr-6">
            <h3
              id="modal-title"
              className="font-serif text-lg font-bold text-openbook-900"
            >
              {title}
            </h3>
            <div className="mt-2 text-sm text-openbook-600 leading-relaxed">
              {message}
            </div>
          </div>
        </div>

        <div className="mt-6 flex items-center justify-end gap-3 pt-2">
          <button
            type="button"
            onClick={onClose}
            disabled={isLoading}
            className="btn btn-secondary px-4 py-2 text-xs"
          >
            {cancelText}
          </button>
          <button
            type="button"
            onClick={onConfirm}
            disabled={isLoading}
            className={`btn px-4 py-2 text-xs font-semibold ${
              isDestructive
                ? "bg-red-600 text-white hover:bg-red-700 shadow-xs"
                : "btn-primary"
            }`}
          >
            {isLoading ? (
              <Loading
                className="flex items-center gap-2"
                spinnerClassName="h-4 w-4 text-current"
                message={loadingText}
              />
            ) : (
              confirmText
            )}
          </button>
        </div>
      </div>
    </div>
  );
}
