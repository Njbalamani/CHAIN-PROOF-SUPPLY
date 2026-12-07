import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { api, errorMessage } from '../api/client';
import { label } from '../api/constants';
import type { OrganizationVerification } from '../api/types';
import {
  Alert,
  Badge,
  EmptyState,
  Loading,
  Modal,
  PageHeader,
  formatDate,
} from '../components/ui';

export default function ApprovalsPage() {
  const [status, setStatus] = useState('PENDING');
  const [items, setItems] = useState<OrganizationVerification[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [selected, setSelected] = useState<OrganizationVerification | null>(null);
  const [decision, setDecision] = useState({ approved: true, notes: '' });

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const response = await api.get<OrganizationVerification[]>('/organization-verifications', {
        params: { status: status || undefined },
      });
      setItems(response.data);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [status]);

  useEffect(() => {
    void load();
  }, [load]);

  const openDecision = (verification: OrganizationVerification, approved: boolean) => {
    setSelected(verification);
    setDecision({ approved, notes: '' });
    setError(null);
  };

  const submitDecision = async (event: FormEvent) => {
    event.preventDefault();
    if (!selected) return;
    setBusy(true);
    setError(null);
    try {
      await api.post(`/organization-verifications/${selected.id}/decision`, {
        approved: decision.approved,
        notes: decision.notes || undefined,
      });
      setSelected(null);
      await load();
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div>
      <PageHeader
        title="Verification approvals"
        subtitle="Review organization verification requests and decide on platform access."
      />

      <div className="toolbar">
        <div className="filters">
          <select value={status} onChange={(event) => setStatus(event.target.value)}>
            <option value="PENDING">Pending</option>
            <option value="VERIFIED">Approved</option>
            <option value="REJECTED">Rejected</option>
            <option value="">All requests</option>
          </select>
        </div>
        <span className="page-note">{items.length} request{items.length === 1 ? '' : 's'}</span>
      </div>

      {error && <Alert>{error}</Alert>}
      {loading && <Loading label="Loading verification requests…" />}

      {!loading && items.length === 0 && (
        <div className="card">
          <EmptyState title="Nothing to review" message="There are no verification requests for this filter." />
        </div>
      )}

      {!loading && items.length > 0 && (
        <div className="card">
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr>
                  <th>Organization</th>
                  <th>Status</th>
                  <th>Documents</th>
                  <th>Requested by</th>
                  <th>Submitted</th>
                  <th>Reviewer</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {items.map((item) => (
                  <tr key={item.id}>
                    <td className="strong">{item.organizationName}</td>
                    <td><Badge value={item.status} /></td>
                    <td className="muted small mono">{item.documentsReference ?? '—'}</td>
                    <td className="muted small">{item.requestedBy ?? '—'}</td>
                    <td className="muted small">{formatDate(item.submittedAt)}</td>
                    <td className="muted small">{item.reviewer ?? '—'}</td>
                    <td className="actions">
                      {item.status === 'PENDING' && (
                        <>
                          <button className="btn btn-primary btn-sm" onClick={() => openDecision(item, true)}>Approve</button>
                          <button className="btn btn-danger btn-sm" onClick={() => openDecision(item, false)}>Reject</button>
                        </>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      <Modal
        open={Boolean(selected)}
        title={decision.approved ? 'Approve organization' : 'Reject organization'}
        onClose={() => setSelected(null)}
        footer={
          <>
            <button className="btn btn-ghost" onClick={() => setSelected(null)}>Cancel</button>
            <button
              className={`btn ${decision.approved ? 'btn-primary' : 'btn-danger'}`}
              form="decision-form"
              type="submit"
              disabled={busy}
            >
              {busy ? 'Saving…' : decision.approved ? 'Approve' : 'Reject'}
            </button>
          </>
        }
      >
        {error && <Alert>{error}</Alert>}
        <form id="decision-form" className="form" onSubmit={submitDecision}>
          <p className="muted">
            {decision.approved
              ? `Approve verification for ${selected?.organizationName}? The organization will be able to operate on the platform.`
              : `Reject verification for ${selected?.organizationName}? The organization will remain unable to operate.`}
          </p>
          <div className="field">
            <label>Review notes</label>
            <textarea
              value={decision.notes}
              onChange={(event) => setDecision({ ...decision, notes: event.target.value })}
              placeholder={decision.approved ? 'Documents verified' : 'Reason for rejection'}
            />
          </div>
          <p className="small muted">{label(selected?.status ?? '')}</p>
        </form>
      </Modal>
    </div>
  );
}
