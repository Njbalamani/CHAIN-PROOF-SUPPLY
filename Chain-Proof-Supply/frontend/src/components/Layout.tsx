import { useState } from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';

interface NavItem {
  to: string;
  label: string;
  end?: boolean;
  roles?: string[];
}

const navItems: NavItem[] = [
  { to: '/', label: 'Dashboard', end: true },
  { to: '/products', label: 'Products' },
  { to: '/shipments', label: 'Shipments' },
  { to: '/suppliers', label: 'Suppliers' },
  { to: '/organizations', label: 'Organizations' },
  { to: '/approvals', label: 'Approvals', roles: ['PLATFORM_ADMIN', 'AUDITOR'] },
  { to: '/blockchain', label: 'Blockchain' },
  { to: '/fraud', label: 'Fraud & Risk' },
  { to: '/users', label: 'Users', roles: ['PLATFORM_ADMIN', 'ORG_ADMIN'] },
  { to: '/audit', label: 'Audit Logs', roles: ['PLATFORM_ADMIN', 'ORG_ADMIN', 'AUDITOR'] },
  { to: '/settings', label: 'System', roles: ['PLATFORM_ADMIN'] },
];

export function Layout() {
  const { user, logout, hasRole } = useAuth();
  const navigate = useNavigate();
  const [sidebarOpen, setSidebarOpen] = useState(false);

  const visible = navItems.filter((item) => !item.roles || hasRole(...item.roles));

  const handleLogout = () => {
    logout();
    navigate('/login', { replace: true });
  };

  return (
    <div className={`app-shell ${sidebarOpen ? 'sidebar-open' : ''}`}>
      <aside className="sidebar">
        <div className="brand">
          <span className="brand-mark" aria-hidden="true" />
          <span>
            <strong>ChainProof</strong>
            <small>Traceability platform</small>
          </span>
        </div>
        <nav className="nav">
          {visible.map((item) => (
            <NavLink
              key={item.to}
              to={item.to}
              end={item.end}
              className={({ isActive }) => `nav-link ${isActive ? 'active' : ''}`}
              onClick={() => setSidebarOpen(false)}
            >
              <span className="nav-dot" aria-hidden="true" />
              {item.label}
            </NavLink>
          ))}
        </nav>
        <div className="sidebar-foot">
          <a className="nav-link external" href="/verify" target="_blank" rel="noreferrer">
            <span className="nav-dot" aria-hidden="true" />
            Public verification
          </a>
          <div className="sidebar-note">
            <span className="muted small">Ledger mode</span>
            <strong className="small">Hash-chained · verifiable</strong>
          </div>
        </div>
      </aside>

      <div className="main">
        <header className="topbar">
          <button
            type="button"
            className="menu-btn"
            onClick={() => setSidebarOpen((value) => !value)}
            aria-label="Toggle navigation"
          >
            ☰
          </button>
          <div className="topbar-context">
            <span className="muted small">{user?.organizationName ?? 'ChainProof'}</span>
            <span className="topbar-user">{user?.fullName ?? 'Signed in'}</span>
          </div>
          <div className="row gap-sm">
            <div className="role-chips">
              {user?.roles.map((role) => (
                <span className="chip" key={role}>
                  {role.replaceAll('_', ' ')}
                </span>
              ))}
            </div>
            <button type="button" className="btn btn-ghost" onClick={handleLogout}>
              Sign out
            </button>
          </div>
        </header>
        <main className="content">
          <Outlet />
        </main>
      </div>
      {sidebarOpen && <div className="scrim" onClick={() => setSidebarOpen(false)} />}
    </div>
  );
}
