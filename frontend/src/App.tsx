import { Navigate, Route, Routes } from "react-router-dom";
import AdminPage from "./pages/admin/AdminPage";
import AddBookPage from "./pages/admin/AddBookPage";
import AddEbookPage from "./pages/admin/AddEbookPage";
import EbookBrowsePage from "./pages/EbookBrowsePage";
import EbookDetailPage from "./pages/EbookDetailPage";
import BrowsePage from "./pages/BrowsePage";
import BookViewPage from "./pages/BookViewPage";
import PriceViewPage from "./pages/PriceViewPage";
import ForgotPasswordPage from "./pages/ForgotPasswordPage";
import RegisterPage from "./pages/RegisterPage";
import ShoppingCartPage from "./pages/ShoppingCartPage";
import CheckoutPage from "./pages/CheckoutPage";
import PaymentReturnPage from "./pages/PaymentReturnPage";
import PurchaseHistoryPage from "./pages/PurchaseHistoryPage";
import SignInPage from "./pages/SignInPage";
import SellPage from "./pages/SellPage";
import MainLayout from "./components/layouts/MainLayout";
import AuthLayout from "./components/layouts/AuthLayout";
import AdminLayout from "./components/layouts/AdminLayout";

export default function App() {
  return (
    <Routes>
      <Route element={<MainLayout />}>
        <Route path="/gallery" element={<BrowsePage />} />
        <Route path="/gallery/view/:id" element={<BookViewPage />} />
        <Route path="/gallery/view/:id/prices" element={<PriceViewPage />} />
        <Route path="/ebooks" element={<EbookBrowsePage />} />
        <Route path="/ebooks/:id" element={<EbookDetailPage />} />
        <Route path="/shopping-cart" element={<ShoppingCartPage />} />
        <Route path="/checkout" element={<CheckoutPage />} />
        <Route path="/checkout/return" element={<PaymentReturnPage />} />
        <Route path="/purchase-history" element={<PurchaseHistoryPage />} />
        <Route path="/sell" element={<SellPage />} />
        <Route path="*" element={<Navigate to="/gallery" replace />} />
      </Route>

      <Route element={<AuthLayout />}>
        <Route path="/signin" element={<SignInPage />} />
        <Route path="/register" element={<RegisterPage />} />
        <Route path="/forgot-password" element={<ForgotPasswordPage />} />
      </Route>

      <Route path="/admin" element={<AdminLayout />}>
        <Route index element={<AdminPage />} />
        <Route path="books/add" element={<AddBookPage />} />
        <Route path="books/add/ebook" element={<AddEbookPage />} />
      </Route>
    </Routes>
  );
}
