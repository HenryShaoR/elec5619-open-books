import { NavLink } from "react-router-dom";

export function BookUploadTabs() {
  return (
    <nav
      aria-label="Book format"
      className="mt-5 flex gap-2 border-b border-openbook-line pb-4"
    >
      {[
        { to: "/admin/books/add", label: "Paper Book", end: true },
        { to: "/admin/books/add/ebook", label: "eBook", end: false },
      ].map(({ to, label, end }) => (
        <NavLink
          key={to}
          to={to}
          end={end}
          className={({ isActive }) =>
            `rounded-xl px-4 py-2.5 text-sm font-semibold ${
              isActive
                ? "bg-openbook-600 text-white"
                : "border border-openbook-line bg-white text-openbook-700 hover:bg-openbook-100"
            }`
          }
        >
          {label}
        </NavLink>
      ))}
    </nav>
  );
}
