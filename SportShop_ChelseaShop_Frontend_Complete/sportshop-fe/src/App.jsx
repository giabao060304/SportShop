import { Navigate, Route, Routes } from 'react-router-dom';
import { AdminLayout, RequireAuth, ShopLayout } from './components/Layout';

import Home from './pages/Home';
import Products from './pages/Products';
import ProductDetail from './pages/ProductDetail';
import Cart from './pages/Cart';
import Checkout from './pages/Checkout';
import PaymentResult from './pages/PaymentResult';
import Orders from './pages/Orders';
import OrderDetail from './pages/OrderDetail';
import Wishlist from './pages/Wishlist';
import Profile from './pages/Profile';
import { Login, Register, ForgotPassword } from './pages/AuthPages';

import StaffHome from './pages/staff/StaffHome';
import StaffOrders from './pages/staff/StaffOrders';
import StaffOrderDetail from './pages/staff/StaffOrderDetail';
import StaffReturns from './pages/staff/StaffReturns';
import StaffPayments from './pages/staff/StaffPayments';
import StaffProducts from './pages/staff/StaffProducts';
import StaffProductForm from './pages/staff/StaffProductForm';
import StaffCategories from './pages/staff/StaffCategories';
import StaffBrands from './pages/staff/StaffBrands';
import StaffInventory from './pages/staff/StaffInventory';
import AdminReports from './pages/admin/AdminReports';
import AdminCoupons from './pages/admin/AdminCoupons';
import AdminUsers from './pages/admin/AdminUsers';
import VietQrPayment from "./pages/VietQrPayment";
export default function App() {
  return (
    <Routes>
      <Route element={<ShopLayout />}>
      <Route
  path="/payment/vietqr/:id"
  element={
    <RequireAuth>
      <VietQrPayment />
    </RequireAuth>
  }
/>
        <Route path="/" element={<Home />} />
        <Route path="/products" element={<Products />} />
        <Route path="/products/:slug" element={<ProductDetail />} />
        <Route path="/cart" element={<RequireAuth><Cart /></RequireAuth>} />
        <Route path="/checkout" element={<RequireAuth><Checkout /></RequireAuth>} />
        <Route path="/payment/result" element={<PaymentResult />} />
        <Route path="/orders" element={<RequireAuth><Orders /></RequireAuth>} />
        <Route path="/orders/:id" element={<RequireAuth><OrderDetail /></RequireAuth>} />
        <Route path="/wishlist" element={<RequireAuth><Wishlist /></RequireAuth>} />
        <Route path="/profile" element={<RequireAuth><Profile /></RequireAuth>} />
        <Route path="/login" element={<Login />} />
        <Route path="/register" element={<Register />} />
        <Route path="/forgot-password" element={<ForgotPassword />} />
      </Route>

      <Route element={<RequireAuth role="STAFF"><AdminLayout /></RequireAuth>}>
        <Route path="/staff" element={<StaffHome />} />
        <Route path="/staff/orders" element={<StaffOrders />} />
        <Route path="/staff/orders/:id" element={<StaffOrderDetail />} />
        <Route path="/staff/returns" element={<StaffReturns />} />
        <Route path="/staff/payments" element={<StaffPayments />} />
        <Route path="/staff/products" element={<StaffProducts />} />
        <Route path="/staff/products/new" element={<StaffProductForm />} />
        <Route path="/staff/products/:id" element={<StaffProductForm />} />
        <Route path="/staff/categories" element={<StaffCategories />} />
        <Route path="/staff/brands" element={<StaffBrands />} />
        <Route path="/staff/inventory" element={<StaffInventory />} />
        <Route path="/admin/reports" element={<AdminReports />} />
        <Route path="/admin/coupons" element={<RequireAuth role="ADMIN"><AdminCoupons /></RequireAuth>} />
        <Route path="/admin/users" element={<RequireAuth role="ADMIN"><AdminUsers /></RequireAuth>} />
      </Route>

      <Route path="*" element={<Navigate to="/" replace />} />
    </Routes>
  );
}
