import { useState } from 'react';
import { query } from '../api.js';
import { ErrorNotice } from '../components/Notice.jsx';
import Pager from '../components/Pager.jsx';
import { auditAction, formatDate, formatRupees, formatTime } from '../format.js';
import { useApi } from '../useApi.js';

export default function AuditPage() {
  const [page, setPage] = useState(0);
  const { data, error } = useApi(`/admin/audit-log${query({ page, size: 15 })}`);
  const integrity = useApi('/admin/ledger/integrity');

  return (
    <section className="sheet">
      <div className="sheet-head">
        <h1>Audit log</h1>
      </div>
      <ErrorNotice error={integrity.error ?? error} />
      {integrity.data && <Integrity report={integrity.data} />}
      {data?.items.length === 0 && <p className="empty">No staff actions recorded yet.</p>}
      {data?.items.length > 0 && (
        <div className="scroll">
          <table className="ledger wide" data-testid="audit">
            <thead>
              <tr>
                <th scope="col">Date</th>
                <th scope="col">Staff member</th>
                <th scope="col">Action</th>
                <th scope="col">Details</th>
              </tr>
            </thead>
            <tbody>
              {data.items.map((row) => (
                <tr key={row.id}>
                  <td className="date">{formatDate(row.createdAt)}<small>{formatTime(row.createdAt)}</small></td>
                  <td>{row.actorEmail}</td>
                  <td>{auditAction(row.action)}<small>{row.target}</small></td>
                  <td>{row.detail}</td>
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

function Integrity({ report }) {
  return report.balanced ? (
    <p className="notice good" data-testid="integrity">
      The books balance. All {report.entries} ledger entries match the wallet balances.
    </p>
  ) : (
    <p className="notice bad" role="alert" data-testid="integrity">
      The books do not balance. {report.mismatchedWallets} wallets differ from their entries, and all balances add up
      to {formatRupees(report.sumOfAllBalances)} instead of zero.
    </p>
  );
}
