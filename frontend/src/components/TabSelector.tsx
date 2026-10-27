interface TabOption {
  value: string;
  label: string;
}

interface TabSelectorProps<T extends string> {
  variant?: "compact" | "full";
  options: TabOption[];
  value: string;
  setValue: (value: T) => void;
}

export default function TabSelector<T extends string>({
  variant = "compact",
  options,
  value,
  setValue,
}: TabSelectorProps<T>) {
  switch (variant) {
    case "compact":
      return (
        <div className="flex flex-wrap items-center justify-between gap-4">
          <div className="inline-flex flex-wrap items-center gap-2 rounded-full border border-openbook-line bg-paper-100/70 p-1 shadow-inset-line">
            {options.map((option) => (
              <button
                key={option.value}
                type="button"
                aria-pressed={option.value === value}
                onClick={() => setValue(option.value as T)}
                className={`cursor-pointer rounded-full px-4 py-1.5 text-xs font-semibold transition-colors duration-150 ${
                  option.value === value
                    ? "bg-openbook-600 text-white shadow-xs"
                    : "text-openbook-700 hover:bg-white/80 hover:text-openbook-900"
                }`}
              >
                {option.label}
              </button>
            ))}
          </div>
        </div>
      );
    case "full":
      return (
        <div className="border-b border-openbook-line">
          <nav className="-mb-px flex gap-6 overflow-x-auto" aria-label="Tabs">
            {options.map((option) => (
              <button
                key={option.value}
                type="button"
                aria-pressed={value === option.value}
                onClick={() => setValue(option.value as T)}
                className={`whitespace-nowrap border-b-2 py-2 px-1 text-sm font-semibold transition-colors duration-200 cursor-pointer ${
                  value === option.value
                    ? "border-openbook-600 text-openbook-900"
                    : "border-transparent text-openbook-500 hover:border-openbook-300 hover:text-openbook-700"
                }`}
              >
                {option.label}
              </button>
            ))}
          </nav>
        </div>
      );
  }
}
