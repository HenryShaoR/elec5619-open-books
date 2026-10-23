import { ChevronDownIcon } from "lucide-react";

export interface DropDownOption {
  value: string;
  label: string;
}

interface DropDownListProps<T extends string> {
  srText?: string | undefined;
  className?: string;
  options: DropDownOption[];
  value: string;
  setValue: (value: T) => void;
}

export default function DropDownList<T extends string>({
  srText,
  className,
  options,
  value,
  setValue,
}: DropDownListProps<T>) {
  return (
    <label className="relative">
      {srText && <span className="sr-only">{srText}</span>}
      <select
        value={value}
        onChange={(event) => setValue(event.target.value as T)}
        className={`cursor-pointer rounded-full border border-openbook-line bg-white py-2 pr-10 pl-4 text-xs font-semibold text-openbook-800 shadow-card transition-colors hover:border-openbook-300 focus:border-openbook-600 focus:ring-2 focus:ring-openbook-500/20 focus:outline-none ${className}`}
      >
        {options.map((option) => (
          <option key={option.value} value={option.value}>
            {option.label}
          </option>
        ))}
      </select>
      <ChevronDownIcon className="pointer-events-none absolute top-1/2 right-3 -translate-y-1/2 h-4 w-4 stroke-openbook-600" />
    </label>
  );
}
