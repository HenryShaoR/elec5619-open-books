import { useEffect, useRef, useState } from "react";
import { Camera, CameraOff, RefreshCw, ScanBarcode, X } from "lucide-react";
import { Html5Qrcode, Html5QrcodeSupportedFormats } from "html5-qrcode";
import { cleanIsbn, isValidIsbn } from "../../utils/isbn";

export const SCAN_FPS = 10;
const QR_BOX = { width: 280, height: 160 };

interface BarcodeScannerModalProps {
  isOpen: boolean;
  onClose: () => void;
  onScan: (scannedIsbn: string) => void;
  title?: string;
  description?: string;
}

export function BarcodeScannerModal({
  isOpen,
  onClose,
  onScan,
  title = "Scan Book Barcode",
  description = "Align the ISBN barcode on the back of the book within the frame.",
}: BarcodeScannerModalProps) {
  const [cameraError, setCameraError] = useState<string | null>(null);
  const [isInitializing, setIsInitializing] = useState(true);
  const scannerRef = useRef<Html5Qrcode | null>(null);
  const hasScannedRef = useRef(false);
  const readerElementId = "isbn-barcode-scanner-view";

  useEffect(() => {
    if (!isOpen) return;

    let isCancelled = false;
    hasScannedRef.current = false;

    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === "Escape") {
        onClose();
      }
    };
    window.addEventListener("keydown", handleKeyDown);

    // Initialize scanner
    const startScanner = async () => {
      setCameraError(null);
      setIsInitializing(true);
      try {
        const html5QrCode = new Html5Qrcode(readerElementId, {
          formatsToSupport: [
            Html5QrcodeSupportedFormats.EAN_13,
            Html5QrcodeSupportedFormats.EAN_8,
            Html5QrcodeSupportedFormats.CODE_128,
            Html5QrcodeSupportedFormats.UPC_A,
            Html5QrcodeSupportedFormats.UPC_E,
          ],
          verbose: false,
        });
        scannerRef.current = html5QrCode;

        await html5QrCode.start(
          { facingMode: "environment" },
          {
            fps: SCAN_FPS,
            qrbox: QR_BOX,
          },
          (decodedText: string) => {
            if (hasScannedRef.current) return;

            const cleaned = cleanIsbn(decodedText);
            // Ignore non-ISBN barcodes completely
            if (!isValidIsbn(cleaned)) {
              return;
            }

            hasScannedRef.current = true;
            // Stop scanning and trigger success callback
            html5QrCode
              .stop()
              .catch(() => {})
              .finally(() => {
                try {
                  html5QrCode.clear();
                } catch {
                  // ignore clear error
                }
                onScan(cleaned);
                onClose();
              });
          },
          () => {
            // Frame scanned but no code found; ignore
          },
        );

        if (isCancelled) {
          if (html5QrCode.isScanning) {
            await html5QrCode.stop().catch(() => {});
          }
          html5QrCode.clear();
        } else {
          setIsInitializing(false);
        }
      } catch (err) {
        if (!isCancelled) {
          setIsInitializing(false);
          const errorMsg =
            err instanceof Error
              ? err.message
              : typeof err === "string"
                ? err
                : "Unable to access camera. Please verify camera permissions.";

          if (
            errorMsg.toLowerCase().includes("permission") ||
            errorMsg.toLowerCase().includes("notallowed")
          ) {
            setCameraError(
              "Camera access denied. Please allow camera permissions in your browser settings to scan barcodes.",
            );
          } else if (
            errorMsg.toLowerCase().includes("notfound") ||
            errorMsg.toLowerCase().includes("devices not found")
          ) {
            setCameraError(
              "No camera device was detected on your system. Please connect a webcam or use manual input.",
            );
          } else {
            setCameraError(
              "Could not start the camera scanner. Please check your camera permissions and try again.",
            );
          }
        }
      }
    };

    // Give DOM a frame to mount the target div
    const timer = setTimeout(() => {
      startScanner();
    }, 50);

    return () => {
      isCancelled = true;
      clearTimeout(timer);
      window.removeEventListener("keydown", handleKeyDown);

      const scanner = scannerRef.current;
      if (scanner) {
        if (scanner.isScanning) {
          scanner.stop().catch(() => {});
        }
        try {
          scanner.clear();
        } catch {
          // ignore clear error
        }
        scannerRef.current = null;
      }
    };
  }, [isOpen, onClose, onScan]);

  if (!isOpen) return null;

  return (
    <div
      role="dialog"
      aria-modal="true"
      aria-labelledby="scanner-modal-title"
      className="fixed inset-0 z-50 flex items-center justify-center p-4"
    >
      {/* Backdrop */}
      <div
        className="fixed inset-0 bg-black/60 backdrop-blur-xs transition-opacity"
        onClick={onClose}
      />

      {/* Modal Dialog */}
      <div className="surface-card relative z-10 w-full max-w-lg overflow-hidden p-6 sm:p-7 shadow-pop">
        {/* Header */}
        <div className="flex items-start justify-between pb-4 border-b border-openbook-line">
          <div className="flex items-center gap-3">
            <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-xl bg-openbook-100 text-openbook-700">
              <ScanBarcode className="h-5 w-5" />
            </div>
            <div>
              <h3
                id="scanner-modal-title"
                className="font-serif text-lg font-bold text-openbook-900"
              >
                {title}
              </h3>
              <p className="mt-0.5 text-xs text-openbook-500">{description}</p>
            </div>
          </div>

          <button
            type="button"
            onClick={onClose}
            aria-label="Close scanner"
            className="inline-flex h-8 w-8 items-center justify-center rounded-lg text-openbook-400 hover:bg-paper-100 hover:text-openbook-700 transition-colors cursor-pointer"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        {/* Viewfinder Body */}
        <div className="mt-5">
          {cameraError ? (
            <div className="flex flex-col items-center justify-center rounded-2xl bg-paper-100 border border-openbook-line p-8 text-center min-h-[280px]">
              <div className="flex h-12 w-12 items-center justify-center rounded-full bg-red-100 text-red-600 mb-3">
                <CameraOff className="h-6 w-6" />
              </div>
              <p className="font-semibold text-openbook-900 text-sm">
                Camera Unavailable
              </p>
              <p className="mt-2 text-xs text-openbook-600 max-w-xs leading-relaxed">
                {cameraError}
              </p>
              <button
                type="button"
                onClick={() => {
                  setCameraError(null);
                  setIsInitializing(true);
                  // Trigger re-mount by briefly updating state
                }}
                className="btn btn-secondary mt-5 text-xs px-4 py-2 inline-flex items-center gap-1.5"
              >
                <RefreshCw className="h-3.5 w-3.5" />
                Retry
              </button>
            </div>
          ) : (
            <div className="relative overflow-hidden rounded-2xl bg-black min-h-[300px] flex items-center justify-center shadow-inner">
              {/* html5-qrcode video viewport container */}
              <div
                id={readerElementId}
                className="w-full h-full [&_video]:w-full [&_video]:h-full [&_video]:object-cover"
              />

              {/* Initializing Spinner */}
              {isInitializing && (
                <div className="absolute inset-0 flex flex-col items-center justify-center bg-paper-100 text-openbook-600 gap-3">
                  <Camera className="h-8 w-8 animate-bounce text-openbook-500" />
                  <p className="text-xs font-medium">Starting camera feed…</p>
                </div>
              )}
            </div>
          )}
        </div>

        {/* Footer info & close */}
        <div className="mt-5 flex items-center justify-end pt-3 border-t border-openbook-line/60">
          <button
            type="button"
            onClick={onClose}
            className="btn btn-secondary px-4 py-1.5 text-xs"
          >
            Cancel
          </button>
        </div>
      </div>
    </div>
  );
}
