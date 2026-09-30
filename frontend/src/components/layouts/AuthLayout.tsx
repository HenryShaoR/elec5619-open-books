import { Outlet } from "react-router-dom";
import { Logo } from "../Logo";

export default function AuthLayout() {
  return (
    <div className="flex min-h-screen flex-col items-center bg-white px-6 py-10">
      <Logo className="justify-center" />
      <Outlet />
    </div>
  );
}
