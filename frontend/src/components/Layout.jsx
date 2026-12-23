import { NavLink } from 'react-router-dom';
import { useSession } from '../session.jsx';

const CUSTOMER_LINKS = [
  ['/wallet', 'Passbook'],
  ['/send', 'Send money'],
];
const STAFF_LINKS = [
  ['/admin/users', 'Accounts'],
  ['/admin/transfers', 'Transfers'],
  ['/admin/audit', 'Audit log'],
];

export default function Layout({ children }) {
  const { user, logout } = useSession();
  const links = user.role === 'USER' ? CUSTOMER_LINKS : STAFF_LINKS;
  return (
    <>
      <header className="topbar">
        <span className="brand">PayLedger</span>
        <nav aria-label="Main">
          {links.map(([to, label]) => (
            <NavLink key={to} to={to}>{label}</NavLink>
          ))}
        </nav>
        <div className="who">
          <span data-testid="current-user">{user.fullName}</span>
          <button type="button" className="plain" onClick={logout} data-testid="logout">Sign out</button>
        </div>
      </header>
      <main>{children}</main>
    </>
  );
}
