import { Navigate, Route, Routes } from 'react-router-dom';
import Layout from './components/Layout.jsx';
import AuditPage from './pages/AuditPage.jsx';
import LoginPage from './pages/LoginPage.jsx';
import RegisterPage from './pages/RegisterPage.jsx';
import SendPage from './pages/SendPage.jsx';
import TransfersPage from './pages/TransfersPage.jsx';
import UsersPage from './pages/UsersPage.jsx';
import WalletPage from './pages/WalletPage.jsx';
import { useSession } from './session.jsx';

/** Hides pages a role cannot use. The server checks every request again; this is only for convenience. */
export default function App() {
  const { user } = useSession();
  if (user === undefined) {
    return <p className="loading" role="status">Opening PayLedger…</p>;
  }
  if (user === null) {
    return (
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route path="/register" element={<RegisterPage />} />
        <Route path="*" element={<Navigate to="/login" replace />} />
      </Routes>
    );
  }
  const staff = user.role !== 'USER';
  return (
    <Layout>
      <Routes>
        {staff ? (
          <>
            <Route path="/admin/users" element={<UsersPage />} />
            <Route path="/admin/transfers" element={<TransfersPage />} />
            <Route path="/admin/audit" element={<AuditPage />} />
          </>
        ) : (
          <>
            <Route path="/wallet" element={<WalletPage />} />
            <Route path="/send" element={<SendPage />} />
          </>
        )}
        <Route path="*" element={<Navigate to={staff ? '/admin/users' : '/wallet'} replace />} />
      </Routes>
    </Layout>
  );
}
