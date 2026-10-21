import { Outlet } from "react-router-dom";
import { Logo } from "../Logo";

export default function AuthLayout() {
  return (
    <div className="flex min-h-screen flex-col items-center justify-center bg-[radial-gradient(ellipse_at_top,_var(--color-openbook-50)_0%,_var(--color-paper-50)_65%)] px-6 py-12">
      <Logo className="justify-center" />
      <Outlet />
    </div>
  );
}
