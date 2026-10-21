import { Link, useNavigate } from "react-router-dom";
import { ChevronLeft } from "lucide-react";

interface BackButtonProps {
  label?: string;
  to?: string;
  className?: string;
}

export function BackButton({
  label = "Back",
  to,
  className = "cursor-pointer text-sm font-semibold text-openbook-600 underline-offset-4 hover:underline",
}: BackButtonProps) {
  const navigate = useNavigate();

  if (to) {
    return (
      <Link to={to} className={`flex items-center ${className}`}>
        <ChevronLeft className="mr-1 h-4 w-4" />
        {label}
      </Link>
    );
  }

  return (
    <button type="button" onClick={() => navigate(-1)} className={`flex items-center ${className}`}>
      <ChevronLeft className="mr-1 h-4 w-4" />
      {label}
    </button>
  );
}
