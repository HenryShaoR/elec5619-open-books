import { Navigate, Route, Routes } from "react-router-dom";
import AdminPage from "./pages/admin/AdminPage";
import AddBookPage from "./pages/admin/AddBookPage";
import BookCopiesPage from "./pages/admin/BookCopiesPage";
import BrowsePage from "./pages/BrowsePage";
import BookViewPage from "./pages/BookViewPage";
import PriceViewPage from "./pages/PriceViewPage";
import ForgotPasswordPage from "./pages/ForgotPasswordPage";
import RegisterPage from "./pages/RegisterPage";
import ShoppingCartPage from "./pages/ShoppingCartPage";
import OrderDetailPage from "./pages/OrderDetailPage";
import PurchaseHistoryPage from "./pages/PurchaseHistoryPage";
import BookshelfPage from "./pages/BookshelfPage";
import PersonalInfoPage from "./pages/PersonalInfoPage";
import SignInPage from "./pages/SignInPage";
import SellPage from "./pages/SellPage";
import TicketsPage from "./pages/TicketsPage";
import EbookReaderPage from "./pages/EbookReaderPage";
import { AudioPlayerProvider } from "./context/AudioPlayerProvider";
import MainLayout from "./components/layouts/MainLayout";
import AuthLayout from "./components/layouts/AuthLayout";
import AdminLayout from "./components/layouts/AdminLayout";

export default function App() {
  return (
    <AudioPlayerProvider>
      <Routes>
        <Route element={<MainLayout />}>
          <Route path="/gallery" element={<BrowsePage />} />
          <Route path="/gallery/view/:id" element={<BookViewPage />} />
          <Route path="/gallery/view/:id/prices" element={<PriceViewPage />} />
          <Route path="/shopping-cart" element={<ShoppingCartPage />} />
          <Route path="/order-detail" element={<OrderDetailPage />} />
          <Route path="/purchase-history" element={<PurchaseHistoryPage />} />
          <Route path="/bookshelf" element={<BookshelfPage />} />
          <Route path="/profile" element={<PersonalInfoPage />} />
          <Route path="/sell" element={<SellPage />} />
          <Route path="/tickets" element={<TicketsPage />} />
          <Route path="/tickets/:id" element={<TicketsPage />} />
          <Route path="*" element={<Navigate to="/gallery" replace />} />
        </Route>

        <Route path="/read/:id" element={<EbookReaderPage />} />

        <Route element={<AuthLayout />}>
          <Route path="/signin" element={<SignInPage />} />
          <Route path="/register" element={<RegisterPage />} />
          <Route path="/forgot-password" element={<ForgotPasswordPage />} />
        </Route>

        <Route path="/admin" element={<AdminLayout />}>
          <Route index element={<AdminPage />} />
          <Route path="profile" element={<PersonalInfoPage />} />
          <Route path="books/add" element={<AddBookPage />} />
          <Route
            path="books/add/ebook"
            element={<Navigate to="/admin/books/add" replace />}
          />
          <Route path="books/:id/copies" element={<BookCopiesPage />} />
          <Route path="*" element={<Navigate to="/admin" replace />} />
        </Route>
      </Routes>
    </AudioPlayerProvider>
  );
}
