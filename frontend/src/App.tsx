import { Navigate, Route, Routes } from "react-router-dom";
import AdminPage from "./pages/admin/AdminPage";
import AddBookPage from "./pages/admin/AddBookPage";
import BrowsePage from "./pages/BrowsePage";
import BookViewPage from "./pages/BookViewPage";
import PriceViewPage from "./pages/PriceViewPage";
import ForgotPasswordPage from "./pages/ForgotPasswordPage";
import RegisterPage from "./pages/RegisterPage";
import ShoppingCartPage from "./pages/ShoppingCartPage";
import SignInPage from "./pages/SignInPage";

export default function App() {
  return (
    <Routes>
      <Route path="/gallery" element={<BrowsePage />} />
      <Route path="/gallery/view/:id" element={<BookViewPage />} />
      <Route path="/gallery/view/:id/prices" element={<PriceViewPage />} />
      <Route path="/shopping-cart" element={<ShoppingCartPage />} />
      <Route path="/signin" element={<SignInPage />} />
      <Route path="/register" element={<RegisterPage />} />
      <Route path="/forgot-password" element={<ForgotPasswordPage />} />

      <Route path="/admin" element={<AdminPage />} />
      <Route path="/admin/books/add" element={<AddBookPage />} />
      <Route path="*" element={<Navigate to="/gallery" replace />} />
    </Routes>
  );
}
