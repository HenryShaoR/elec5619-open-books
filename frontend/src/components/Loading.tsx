export function Loading({
  className = "",
  spinnerClassName = "",
  message,
  fullPage = false,
  size = "md",
}: {
  className?: string;
  spinnerClassName?: string;
  message?: string;
  fullPage?: boolean;
  size?: "sm" | "md" | "lg" | "xl";
}) {
  const sizeClasses = {
    sm: "h-4 w-4",
    md: "h-8 w-8",
    lg: "h-11 w-11",
    xl: "h-14 w-14",
  };

  const defaultSpinnerSize = fullPage ? sizeClasses.xl : sizeClasses[size];
  const hasCustomSize =
    spinnerClassName.includes("h-") && spinnerClassName.includes("w-");
  const spinnerSize = hasCustomSize ? "" : defaultSpinnerSize;

  const containerClasses = fullPage
    ? `flex min-h-[60vh] w-full flex-col items-center justify-center gap-4 text-openbook-600 ${className}`.trim()
    : className ||
      "flex flex-col items-center justify-center gap-3 text-openbook-600";

  return (
    <div className={containerClasses} role="status" aria-live="polite">
      <svg
        className={`animate-spin ${spinnerSize} ${spinnerClassName}`.trim()}
        viewBox="0 0 24 24"
        fill="none"
        aria-hidden="true"
      >
        <circle
          className="opacity-20"
          cx="12"
          cy="12"
          r="10"
          stroke="currentColor"
          strokeWidth="3.5"
        />
        <path
          className="opacity-80"
          fill="currentColor"
          d="M4 12a8 8 0 018-8V0C5.373 0 0 5.373 0 12h4zm2 5.291A7.962 7.962 0 014 12H0c0 3.042 1.135 5.824 3 7.938l3-2.647z"
        />
      </svg>
      {message && (
        <p
          className={
            fullPage
              ? "font-serif text-base sm:text-lg font-medium text-openbook-700 tracking-wide text-balance text-center"
              : "text-sm font-medium"
          }
        >
          {message}
        </p>
      )}
      <span className="sr-only">{message || "Loading..."}</span>
    </div>
  );
}
