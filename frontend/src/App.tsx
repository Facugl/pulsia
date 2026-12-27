import { Navigate, Route, Routes } from 'react-router-dom';
import { useAuth } from './auth';
import Layout from './components/Layout';
import Account from './pages/Account';
import Dashboard from './pages/Dashboard';
import Login from './pages/Login';
import Medications from './pages/Medications';
import Telegram from './pages/Telegram';
import Vitals from './pages/Vitals';
import VitalsReport from './pages/VitalsReport';
import Week from './pages/Week';

export default function App() {
  const { user, loading } = useAuth();

  if (loading) return <div className="center muted">Cargando…</div>;
  if (!user) return <Login />;

  return (
    <Routes>
      <Route element={<Layout />}>
        <Route index element={<Dashboard />} />
        <Route path="semana" element={<Week />} />
        <Route path="medicacion" element={<Medications />} />
        <Route path="signos" element={<Vitals />} />
        <Route path="signos/informe" element={<VitalsReport />} />
        <Route path="telegram" element={<Telegram />} />
        <Route path="cuenta" element={<Account />} />
        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
  );
}
