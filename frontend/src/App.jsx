import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { ServerTimeProvider } from './context/ServerTimeContext';
import Header from './components/common/Header';
import OrderPage from './pages/order/OrderPage';
import HistoryPage from './pages/history/HistoryPage';
import InventoryPage from './pages/inventory/InventoryPage';
import DashboardPage from './pages/dashboard/DashboardPage';

export default function App() {
  return (
    <BrowserRouter>
      <ServerTimeProvider>
        <div className="app-layout">
          <Header />
          <main className="app-main">
            <Routes>
              <Route path="/" element={<OrderPage />} />
              <Route path="/history" element={<HistoryPage />} />
              <Route path="/inventory" element={<InventoryPage />} />
              <Route path="/dashboard" element={<DashboardPage />} />
              <Route path="*" element={<Navigate to="/" replace />} />
            </Routes>
          </main>
        </div>
      </ServerTimeProvider>
    </BrowserRouter>
  );
}
