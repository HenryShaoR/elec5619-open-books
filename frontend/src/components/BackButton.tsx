import { useNavigate } from "react-router-dom";
import { ChevronLeft } from "lucide-react";

interface BackButtonProps {
  label?: string;
  to?: string;
  className?: string;
}

export function BackButton({
  label = "Back",
  to,
  className = "inline-flex cursor-pointer items-center gap-1.5 rounded-lg px-2.5 py-1.5 -ml-2.5 text-sm font-semibold text-openbook-700 transition-colors hover:bg-paper-100 hover:text-openbook-900",
}: BackButtonProps) {
  const navigate = useNavigate();
  return (
    <button
      type="button"
      onClick={() => (to ? navigate(to) : navigate(-1))}
      className={className}
    >
      <ChevronLeft className="h-4 w-4" />
      <span>{label}</span>
    </button>
  );
}
