import { Route, Routes } from 'react-router-dom';
import { Layout } from './components/Layout';
import { ProtectedRoute, RequireRole } from './components/ProtectedRoute';
import ApprovalsPage from './pages/ApprovalsPage';
import AuditPage from './pages/AuditPage';
import BlockchainPage from './pages/BlockchainPage';
import DashboardPage from './pages/DashboardPage';
import FraudPage from './pages/FraudPage';
import LoginPage from './pages/LoginPage';
import NotFoundPage from './pages/NotFoundPage';
import OrganizationsPage from './pages/OrganizationsPage';
import ProductDetailPage from './pages/ProductDetailPage';
import ProductsPage from './pages/ProductsPage';
import PublicVerifyPage from './pages/PublicVerifyPage';
import RegisterPage from './pages/RegisterPage';
import SettingsPage from './pages/SettingsPage';
import ShipmentsPage from './pages/ShipmentsPage';
import SuppliersPage from './pages/SuppliersPage';
import UsersPage from './pages/UsersPage';

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/register" element={<RegisterPage />} />
      <Route path="/verify" element={<PublicVerifyPage />} />
      <Route path="/verify/:code" element={<PublicVerifyPage />} />

      <Route element={<ProtectedRoute />}>
        <Route element={<Layout />}>
          <Route index element={<DashboardPage />} />
          <Route path="/products" element={<ProductsPage />} />
          <Route path="/products/:publicId" element={<ProductDetailPage />} />
          <Route path="/shipments" element={<ShipmentsPage />} />
          <Route path="/suppliers" element={<SuppliersPage />} />
          <Route path="/organizations" element={<OrganizationsPage />} />
          <Route path="/blockchain" element={<BlockchainPage />} />
          <Route path="/fraud" element={<FraudPage />} />
          <Route
            path="/approvals"
            element={
              <RequireRole roles={['PLATFORM_ADMIN', 'AUDITOR']}>
                <ApprovalsPage />
              </RequireRole>
            }
          />
          <Route
            path="/users"
            element={
              <RequireRole roles={['PLATFORM_ADMIN', 'ORG_ADMIN']}>
                <UsersPage />
              </RequireRole>
            }
          />
          <Route
            path="/audit"
            element={
              <RequireRole roles={['PLATFORM_ADMIN', 'ORG_ADMIN', 'AUDITOR']}>
                <AuditPage />
              </RequireRole>
            }
          />
          <Route
            path="/settings"
            element={
              <RequireRole roles={['PLATFORM_ADMIN']}>
                <SettingsPage />
              </RequireRole>
            }
          />
        </Route>
      </Route>

      <Route path="*" element={<NotFoundPage />} />
    </Routes>
  );
}
