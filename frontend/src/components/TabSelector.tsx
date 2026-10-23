interface TabOption {
  value: string;
  label: string;
}

interface TabSelectorProps<T extends string> {
  options: TabOption[];
  value: string;
  setValue: (value: T) => void;
}

export default function TabSelector<T extends string>({
  options,
  value,
  setValue,
}: TabSelectorProps<T>) {
  return (
    <div className="flex flex-wrap items-center justify-between gap-4">
      <div className="inline-flex flex-wrap items-center gap-2 rounded-full border border-openbook-line bg-paper-100/70 p-1 shadow-inset-line">
        {options.map((option) => {
          const active = option.value === value;
          return (
            <button
              key={option.value}
              type="button"
              aria-pressed={active}
              onClick={() => setValue(option.value as T)}
              className={`cursor-pointer rounded-full px-4 py-1.5 text-xs font-semibold transition-colors duration-150 ${
                active
                  ? "bg-openbook-600 text-white shadow-xs"
                  : "text-openbook-700 hover:bg-white/80 hover:text-openbook-900"
              }`}
            >
              {option.label}
            </button>
          );
        })}
      </div>
    </div>
  );
}
