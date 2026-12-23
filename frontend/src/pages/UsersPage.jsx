import { useState } from 'react';
import { api, query } from '../api.js';
import ActionPanel from '../components/ActionPanel.jsx';
import { ErrorNotice, SuccessNotice } from '../components/Notice.jsx';
import Pager from '../components/Pager.jsx';
import { formatAmount, formatRupees } from '../format.js';
import { useSession } from '../session.jsx';
import { useApi } from '../useApi.js';

const REASON = { name: 'reason', label: 'Reason', required: true, maxLength: 140, 'data-testid': 'reason' };

export default function UsersPage() {
  const { user } = useSession();
  const isAdmin = user.role === 'ADMIN';
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [action, setAction] = useState(null);
  const [done, setDone] = useState(null);
  const { data, error, reload } = useApi(`/admin/users${query({ query: search, page, size: 15 })}`);

  function open(next) {
    setDone(null);
    setAction(next);
  }

  function finish(message) {
    setAction(null);
    setDone(message);
    reload();
  }

  const depositTo = (target) => {
    // Made when the panel opens, so retrying the same deposit cannot add the money twice.
    const key = crypto.randomUUID();
    open({
      id: `deposit-${target.id}`,
      title: `Deposit to ${target.fullName}`,
      confirmLabel: 'Deposit',
      fields: [
        { name: 'amount', label: 'Amount in rupees', type: 'number', min: 1, max: 100000, step: '0.01', required: true,
          'data-testid': 'amount' },
        { name: 'note', label: 'Note (optional)', maxLength: 140 },
      ],
      run: async ({ amount, note }) => {
        await api('/admin/deposits', {
          method: 'POST',
          headers: { 'Idempotency-Key': key },
          body: { toWallet: target.walletNumber, amount: Number(amount), note: note || null },
        });
        finish(`Deposited ${formatRupees(amount)} to ${target.fullName}.`);
      },
    });
  };

  const changeStatus = (target) => {
    const freezing = target.walletStatus === 'ACTIVE';
    open({
      id: `status-${target.id}`,
      title: `${freezing ? 'Freeze' : 'Unfreeze'} ${target.fullName}'s wallet`,
      confirmLabel: freezing ? 'Freeze' : 'Unfreeze',
      fields: [REASON],
      run: async ({ reason }) => {
        await api(`/admin/wallets/${target.walletNumber}/status`, {
          method: 'PATCH',
          body: { status: freezing ? 'FROZEN' : 'ACTIVE', reason },
        });
        finish(`${freezing ? 'Froze' : 'Unfroze'} ${target.fullName}'s wallet.`);
      },
    });
  };

  return (
    <section className="sheet">
      <div className="sheet-head">
        <h1>Accounts</h1>
        <input type="search" aria-label="Search by name, email or wallet number"
          placeholder="Name, email or wallet number" value={search} data-testid="search"
          onChange={(event) => { setSearch(event.target.value); setPage(0); }} />
      </div>
      <SuccessNotice>{done}</SuccessNotice>
      {action && (
        <ActionPanel key={action.id} title={action.title} confirmLabel={action.confirmLabel} fields={action.fields}
          onConfirm={action.run} onClose={() => setAction(null)} />
      )}
      <ErrorNotice error={error} />
      {data?.items.length === 0 && <p className="empty">Nobody matches this search.</p>}
      {data?.items.length > 0 && (
        <div className="scroll">
          <table className="ledger wide" data-testid="users">
            <thead>
              <tr>
                <th scope="col">Name</th>
                <th scope="col">Role</th>
                <th scope="col">Wallet</th>
                <th scope="col" className="number">Balance</th>
                {isAdmin && <th scope="col">Actions</th>}
              </tr>
            </thead>
            <tbody>
              {data.items.map((row) => (
                <tr key={row.id}>
                  <td>{row.fullName}<small>{row.email}</small></td>
                  <td>{row.role.charAt(0) + row.role.slice(1).toLowerCase()}</td>
                  <td>{row.walletNumber ?? 'None'}
                    {row.walletStatus === 'FROZEN' && <small className="reversed">Frozen</small>}</td>
                  <td className="number">{row.balance == null ? '' : formatAmount(row.balance)}</td>
                  {isAdmin && (
                    <td className="row-actions">
                      {row.walletNumber && (
                        <>
                          <button type="button" className="plain" onClick={() => depositTo(row)}>Deposit</button>
                          <button type="button" className="plain" onClick={() => changeStatus(row)}>
                            {row.walletStatus === 'ACTIVE' ? 'Freeze' : 'Unfreeze'}
                          </button>
                        </>
                      )}
                    </td>
                  )}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      <Pager data={data} onPage={setPage} />
    </section>
  );
}
