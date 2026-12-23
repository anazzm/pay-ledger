import { useState } from 'react';
import { api, query } from '../api.js';
import ActionPanel from '../components/ActionPanel.jsx';
import { ErrorNotice, SuccessNotice } from '../components/Notice.jsx';
import Pager from '../components/Pager.jsx';
import { formatAmount, formatDate, formatRupees, formatTime, transferType } from '../format.js';
import { useSession } from '../session.jsx';
import { useApi } from '../useApi.js';

export default function TransfersPage() {
  const { user } = useSession();
  const isAdmin = user.role === 'ADMIN';
  const [type, setType] = useState('');
  const [page, setPage] = useState(0);
  const [selected, setSelected] = useState(null);
  const [done, setDone] = useState(null);
  const { data, error, reload } = useApi(`/admin/transfers${query({ type, page, size: 15 })}`);

  async function reverse({ reason }) {
    await api(`/admin/transfers/${selected.reference}/reversal`, { method: 'POST', body: { reason } });
    setDone(`Reversed ${formatRupees(selected.amount)}. The money is back in ${selected.fromWallet}.`);
    setSelected(null);
    reload();
  }

  return (
    <section className="sheet">
      <div className="sheet-head">
        <h1>Transfers</h1>
        <label>Show
          <select value={type} onChange={(event) => { setType(event.target.value); setPage(0); }}>
            <option value="">Everything</option>
            <option value="PAYMENT">Payments</option>
            <option value="DEPOSIT">Deposits</option>
            <option value="REVERSAL">Reversals</option>
          </select>
        </label>
      </div>
      <SuccessNotice>{done}</SuccessNotice>
      {selected && (
        <ActionPanel key={selected.reference}
          title={`Reverse ${formatRupees(selected.amount)} from ${selected.fromWallet} to ${selected.toWallet}`}
          confirmLabel="Reverse transfer" onConfirm={reverse} onClose={() => setSelected(null)}
          fields={[{ name: 'reason', label: 'Reason', required: true, maxLength: 140, 'data-testid': 'reason' }]} />
      )}
      <ErrorNotice error={error} />
      {data?.items.length === 0 && <p className="empty">No transfers of this kind yet.</p>}
      {data?.items.length > 0 && (
        <div className="scroll">
          <table className="ledger wide" data-testid="transfers">
            <thead>
              <tr>
                <th scope="col">Date</th>
                <th scope="col">Kind</th>
                <th scope="col">From</th>
                <th scope="col">To</th>
                <th scope="col" className="number">Amount</th>
                {isAdmin && <th scope="col">Actions</th>}
              </tr>
            </thead>
            <tbody>
              {data.items.map((row) => (
                <tr key={row.reference} data-reference={row.reference}>
                  <td className="date">{formatDate(row.createdAt)}<small>{formatTime(row.createdAt)}</small></td>
                  <td>{transferType(row.type)}
                    {row.status === 'REVERSED' && <small className="reversed">Reversed</small>}
                    {row.note && <small>{row.note}</small>}</td>
                  <td>{row.fromWallet}</td>
                  <td>{row.toWallet}</td>
                  <td className="number">{formatAmount(row.amount)}</td>
                  {isAdmin && (
                    <td className="row-actions">
                      {row.status === 'COMPLETED' && row.type !== 'REVERSAL' && (
                        <button type="button" className="plain"
                          onClick={() => { setDone(null); setSelected(row); }}>Reverse</button>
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
