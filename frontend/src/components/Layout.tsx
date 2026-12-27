import { Link, NavLink, Outlet } from 'react-router-dom';
import { useAuth } from '../auth';

const tabs = [
  { to: '/', label: 'Hoy', icon: '🏠', end: true },
  { to: '/semana', label: 'Semana', icon: '📅', end: false },
  { to: '/medicacion', label: 'Medicación', icon: '💊', end: false },
  { to: '/signos', label: 'Signos', icon: '❤️', end: false },
  { to: '/telegram', label: 'Telegram', icon: '🔔', end: false },
];

export default function Layout() {
  const { user } = useAuth();
  return (
    <div className="app">
      <header className="topbar">
        <Link to="/" className="brand">❤️ Pulsia</Link>
        <NavLink to="/cuenta" className={({ isActive }) => (isActive ? 'account-link active' : 'account-link')}
          title={user?.email}>
          <span className="avatar" aria-hidden="true">{user?.name.trim().charAt(0).toUpperCase()}</span>
          <span>Cuenta</span>
        </NavLink>
      </header>
      <main className="content">
        <Outlet />
      </main>
      <nav className="tabbar">
        {tabs.map((t) => (
          <NavLink key={t.to} to={t.to} end={t.end} className={({ isActive }) => (isActive ? 'tab active' : 'tab')}>
            <span className="tab-icon">{t.icon}</span>
            <span>{t.label}</span>
          </NavLink>
        ))}
      </nav>
    </div>
  );
}
