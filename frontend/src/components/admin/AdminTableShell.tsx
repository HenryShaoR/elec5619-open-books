import React from "react";

interface AdminTableShellProps {
  title: string;
  subtitle: string;
  action?: React.ReactNode;
  maxWidthClassName?: string;
  isEmpty?: boolean;
  emptyState?: React.ReactNode;
  children: React.ReactNode;
}

export function AdminTableShell({
  title,
  subtitle,
  action,
  maxWidthClassName = "",
  isEmpty = false,
  emptyState,
  children,
}: AdminTableShellProps) {
  return (
    <section className={`mt-6 ${maxWidthClassName}`}>
      <div className="flex flex-wrap items-center justify-between gap-4 pb-2">
        <div>
          <h2 className="font-serif text-2xl font-bold text-openbook-900">
            {title}
          </h2>
          <p className="mt-1 text-sm text-openbook-600">{subtitle}</p>
        </div>
        {action && <div className="flex items-center gap-3">{action}</div>}
      </div>

      {isEmpty && emptyState ? (
        emptyState
      ) : (
        <div className="mt-6 overflow-hidden rounded-2xl border border-openbook-line bg-white shadow-xs">
          <div className="overflow-x-auto">{children}</div>
        </div>
      )}
    </section>
  );
}
