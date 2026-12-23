import { useState } from 'react';
import { Link } from 'react-router-dom';
import { query } from '../api.js';
import { ErrorNotice } from '../components/Notice.jsx';
import Pager from '../components/Pager.jsx';
import { formatAmount, formatDate, formatRupees, formatTime } from '../format.js';
import { useSession } from '../session.jsx';
import { useApi } from '../useApi.js';

const NO_FILTERS = { direction: '', from: '', to: '' };

export default function WalletPage() {
  const { user } = useSession();
  const [filters, setFilters] = useState(NO_FILTERS);
  const [page, setPage] = useState(0);
  const wallet = useApi('/wallets/me');
  const entries = useApi(`/wallets/me/entries${query({ ...filters, page, size: 10 })}`);
  const filtered = Object.values(filters).some(Boolean);

  function change(event) {
    setFilters({ ...filters, [event.target.name]: event.target.value });
    setPage(0);
  }

  return (
    <div className="passbook">
      <section className="cover" aria-label="Your wallet">
        <h1>Passbook</h1>
        <ErrorNotice error={wallet.error} />
        {wallet.data && (
          <>
            <p className="balance" data-testid="balance">{formatRupees(wallet.data.balance)}</p>
            <p className="cover-note">available to send</p>
            {wallet.data.status === 'FROZEN' && (
              <p className="frozen" role="status">This wallet is frozen. Contact support to use it again.</p>
            )}
            <dl>
              <dt>Holder</dt>
              <dd>{user.fullName}</dd>
              <dt>Wallet number</dt>
              <dd data-testid="wallet-number">{wallet.data.walletNumber}</dd>
              <dt>Opened</dt>
              <dd>{formatDate(wallet.data.createdAt)}</dd>
            </dl>
            {wallet.data.status === 'ACTIVE' && (
              <Link className="button marigold" to="/send">Send money</Link>
            )}
          </>
        )}
      </section>

      <section className="leaf" aria-label="Statement">
        <form className="filters" onSubmit={(event) => event.preventDefault()}>
          <label>Show
            <select name="direction" value={filters.direction} onChange={change} data-testid="direction">
              <option value="">Everything</option>
              <option value="CREDIT">Deposits</option>
              <option value="DEBIT">Withdrawals</option>
            </select>
          </label>
          <label>From <input type="date" name="from" value={filters.from} max={filters.to} onChange={change} /></label>
          <label>To <input type="date" name="to" value={filters.to} min={filters.from} onChange={change} /></label>
          {filtered && (
            <button type="button" className="plain" onClick={() => setFilters(NO_FILTERS)}>Clear</button>
          )}
        </form>
        <ErrorNotice error={entries.error} />
        {entries.data?.items.length === 0 && (
          <p className="empty">{filtered
            ? 'Nothing matches these filters.'
            : 'No entries yet. Share your wallet number to receive money.'}</p>
        )}
        {entries.data?.items.length > 0 && <Statement items={entries.data.items} />}
        <Pager data={entries.data} onPage={setPage} />
      </section>
    </div>
  );
}

function Statement({ items }) {
  return (
    <table className="ledger" data-testid="statement">
      <thead>
        <tr>
          <th scope="col">Date</th>
          <th scope="col">Particulars</th>
          <th scope="col" className="number">Withdrawals</th>
          <th scope="col" className="number">Deposits</th>
          <th scope="col" className="number">Balance</th>
        </tr>
      </thead>
      <tbody>
        {items.map((entry) => {
          const debit = entry.direction === 'DEBIT';
          return (
            <tr key={`${entry.reference}-${entry.direction}`}>
              <td className="date">{formatDate(entry.createdAt)}<small>{formatTime(entry.createdAt)}</small></td>
              <td className="particulars">
                {describe(entry, debit)}
                {entry.note && <small>{entry.note}</small>}
                {entry.status === 'REVERSED' && <small className="reversed">Later reversed</small>}
              </td>
              <td className="number withdrawal" data-label="Withdrawal">{debit && formatAmount(entry.amount)}</td>
              <td className="number deposit" data-label="Deposit">{!debit && formatAmount(entry.amount)}</td>
              <td className="number" data-label="Balance">{formatAmount(entry.balanceAfter)}</td>
            </tr>
          );
        })}
      </tbody>
    </table>
  );
}

function describe(entry, debit) {
  if (entry.type === 'DEPOSIT') return debit ? 'Deposit reversed' : 'Deposit';
  const name = entry.counterpartyName;
  if (entry.type === 'REVERSAL') return debit ? `Returned to ${name}` : `Returned by ${name}`;
  return debit ? `To ${name}` : `From ${name}`;
}
