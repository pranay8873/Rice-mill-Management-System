import { lazy, Suspense } from 'react';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { ProtectedRoute } from './components/auth/ProtectedRoute';
import { PublicOnlyRoute } from './components/auth/PublicOnlyRoute';
import { AppLayout } from './components/layout/AppLayout';
import { ErrorBoundary } from './components/ui/ErrorBoundary';
import { FullPageLoader } from './components/ui/Feedback';
import { NAVIGATION_ITEMS } from './config/navigation';
import { AuthProvider } from './context/AuthContext';
import { ToastProvider } from './context/ToastContext';

// Route-level code splitting for faster initial load
const LoginPage = lazy(() => import('./pages/LoginPage'));
const FarmerLoginPage = lazy(() => import('./pages/FarmerLoginPage'));
const FarmerDashboardPage = lazy(() => import('./pages/FarmerDashboardPage'));
const PublicFarmerRegisterPage = lazy(() => import('./pages/PublicFarmerRegisterPage'));
const ForcePasswordChangePage = lazy(() => import('./pages/ForcePasswordChangePage'));
const DashboardPage = lazy(() => import('./pages/DashboardPage'));
const FarmersPage = lazy(() => import('./pages/FarmersPage'));
const FarmerDetailPage = lazy(() => import('./pages/FarmerDetailPage'));
const ProcurementsPage = lazy(() => import('./pages/ProcurementsPage'));
const ProcurementDetailPage = lazy(() => import('./pages/ProcurementDetailPage'));
const MillingPage = lazy(() => import('./pages/MillingPage'));
const MillingDetailPage = lazy(() => import('./pages/MillingDetailPage'));
const InventoryPage = lazy(() => import('./pages/InventoryPage'));
const InventoryDetailPage = lazy(() => import('./pages/InventoryDetailPage'));
const CustomersPage = lazy(() => import('./pages/CustomersPage'));
const CustomerDetailPage = lazy(() => import('./pages/CustomerDetailPage'));
const SalesPage = lazy(() => import('./pages/SalesPage'));
const SalesDetailPage = lazy(() => import('./pages/SalesDetailPage'));
const AccountingPage = lazy(() => import('./pages/AccountingPage'));
const AccountDetailPage = lazy(() => import('./pages/AccountDetailPage'));
const JournalEntryDetailPage = lazy(() => import('./pages/JournalEntryDetailPage'));
const ReportsPage = lazy(() => import('./pages/ReportsPage'));
const UsersPage = lazy(() => import('./pages/UsersPage'));
const ProfilePage = lazy(() => import('./pages/ProfilePage'));
const ModulePlaceholderPage = lazy(() => import('./pages/ModulePlaceholderPage'));
const UnauthorizedPage = lazy(() => import('./pages/UnauthorizedPage'));
const NotFoundPage = lazy(() => import('./pages/NotFoundPage'));

const plannedModules = NAVIGATION_ITEMS.filter((item) => item.phaseStatus === 'planned');

export default function App() {
  return (
    <ErrorBoundary>
      <BrowserRouter>
        <ToastProvider>
          <AuthProvider>
            <Suspense fallback={<FullPageLoader />}>
              <Routes>
                <Route
                  path="/login"
                  element={
                    <PublicOnlyRoute>
                      <LoginPage />
                    </PublicOnlyRoute>
                  }
                />

                <Route path="/farmer-registration" element={<PublicFarmerRegisterPage />} />

                <Route
                  path="/farmer/login"
                  element={
                    <PublicOnlyRoute>
                      <FarmerLoginPage />
                    </PublicOnlyRoute>
                  }
                />

                <Route
                  path="/farmer/dashboard"
                  element={
                    <ProtectedRoute allowedRoles={['FARMER']}>
                      <FarmerDashboardPage />
                    </ProtectedRoute>
                  }
                />

                <Route path="/force-password-change" element={<ForcePasswordChangePage />} />

                <Route
                  element={
                    <ProtectedRoute allowedRoles={['ADMIN', 'MANAGER', 'ACCOUNTANT', 'OPERATOR']}>
                      <AppLayout />
                    </ProtectedRoute>
                  }
                >
                  <Route index element={<Navigate to="/dashboard" replace />} />
                  <Route path="/dashboard" element={<DashboardPage />} />
                  <Route path="/farmers" element={<FarmersPage />} />
                  <Route path="/farmers/:id" element={<FarmerDetailPage />} />
                  <Route path="/procurements" element={<ProcurementsPage />} />
                  <Route path="/procurements/:id" element={<ProcurementDetailPage />} />
                  <Route path="/milling" element={<MillingPage />} />
                  <Route path="/milling/:id" element={<MillingDetailPage />} />
                  <Route path="/inventory" element={<InventoryPage />} />
                  <Route path="/inventory/:id" element={<InventoryDetailPage />} />
                  <Route path="/customers" element={<CustomersPage />} />
                  <Route path="/customers/:id" element={<CustomerDetailPage />} />
                  <Route path="/sales" element={<SalesPage />} />
                  <Route path="/sales/:id" element={<SalesDetailPage />} />
                  <Route
                    path="/accounting"
                    element={
                      <ProtectedRoute allowedRoles={['ADMIN', 'MANAGER', 'ACCOUNTANT']}>
                        <AccountingPage />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/accounting/accounts/:id"
                    element={
                      <ProtectedRoute allowedRoles={['ADMIN', 'MANAGER', 'ACCOUNTANT']}>
                        <AccountDetailPage />
                      </ProtectedRoute>
                    }
                  />
                  <Route
                    path="/accounting/journal-entries/:id"
                    element={
                      <ProtectedRoute allowedRoles={['ADMIN', 'MANAGER', 'ACCOUNTANT']}>
                        <JournalEntryDetailPage />
                      </ProtectedRoute>
                    }
                  />
                  <Route path="/reports" element={<ReportsPage />} />
                  <Route
                    path="/users"
                    element={
                      <ProtectedRoute allowedRoles={['ADMIN']}>
                        <UsersPage />
                      </ProtectedRoute>
                    }
                  />
                  <Route path="/profile" element={<ProfilePage />} />
                  <Route path="/unauthorized" element={<UnauthorizedPage />} />

                  {plannedModules.map((module) => (
                    <Route
                      key={module.id}
                      path={module.path}
                      element={
                        <ProtectedRoute allowedRoles={module.allowedRoles}>
                          <ModulePlaceholderPage module={module} />
                        </ProtectedRoute>
                      }
                    />
                  ))}
                </Route>

                <Route path="*" element={<NotFoundPage />} />
              </Routes>
            </Suspense>
          </AuthProvider>
        </ToastProvider>
      </BrowserRouter>
    </ErrorBoundary>
  );
}
