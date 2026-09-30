import { Star } from "lucide-react";

export function StarRating({
  rating = 0,
  size = 14,
  className = "",
}: {
  rating?: number | null;
  size?: number;
  className?: string;
}) {
  const currentRating = rating ?? 0;
  const rounded = Math.round(currentRating);

  return (
    <div
      className={`flex items-center gap-0.5 ${className}`}
      aria-label={`Rated ${currentRating.toFixed(1)} out of 5`}
    >
      {[1, 2, 3, 4, 5].map((star) => (
        <Star
          key={star}
          width={size}
          height={size}
          viewBox="0 0 24 24"
          aria-hidden="true"
          className={`shrink-0 ${
            star <= rounded
              ? "fill-amber-400 text-amber-400"
              : "fill-transparent text-neutral-300 stroke-[1.5]"
          }`}
        />
      ))}
    </div>
  );
}
