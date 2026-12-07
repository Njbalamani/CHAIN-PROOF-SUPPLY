import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { api, errorMessage } from '../api/client';
import { ALERT_STATUSES, label } from '../api/constants';
import type {
  FraudAlert,
  PageResponse,
  RiskSummary,
  VerificationActivity,
  VerificationStats,
} from '../api/types';
import { useAuth } from '../auth/AuthContext';
import {
  Alert,
  Badge,
  EmptyState,
  Loading,
  Modal,
  PageHeader,
  Stat,
  formatDate,
} from '../components/ui';

export default function FraudPage() {
  const { hasRole } = useAuth();
  const canAct = hasRole('PLATFORM_ADMIN', 'ORG_ADMIN', 'AUDITOR');
  const [summary, setSummary] = useState<RiskSummary | null>(null);
  const [alerts, setAlerts] = useState<PageResponse<FraudAlert> | null>(null);
  const [stats, setStats] = useState<VerificationStats | null>(null);
  const [activity, setActivity] = useState<VerificationActivity[]>([]);
  const [status, setStatus] = useState('OPEN');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const [selected, setSelected] = useState<FraudAlert | null>(null);
  const [decision, setDecision] = useState({ status: 'ACKNOWLEDGED', notes: '' });

  const loadSummary = useCallback(async () => {
    try {
      const [summaryRes, statsRes, activityRes] = await Promise.all([
        api.get<RiskSummary>('/fraud/risk-summary'),
        api.get<VerificationStats>('/verifications/stats'),
        api.get<PageResponse<VerificationActivity>>('/verifications/activity', { params: { size: 8 } }),
      ]);
      setSummary(summaryRes.data);
      setStats(statsRes.data);
      setActivity(activityRes.data.content);
    } catch (err) {
      setError(errorMessage(err));
    }
  }, []);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const response = await api.get<PageResponse<FraudAlert>>('/fraud/alerts', {
        params: { page, size: 20, status: status || undefined },
      });
      setAlerts(response.data);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [page, status]);

  useEffect(() => {
    void load();
  }, [load]);

  useEffect(() => {
    void loadSummary();
  }, [loadSummary]);

  const scan = async () => {
    setBusy(true);
    setNotice(null);
    setError(null);
    try {
      const response = await api.post<{ productsScanned: number; alertsCreated: number; alertsExisting: number }>('/fraud/scan');
      setNotice(
        `Scanned ${response.data.productsScanned} products. ${response.data.alertsCreated} new alerts, ${response.data.alertsExisting} existing.`,
      );
      await Promise.all([load(), loadSummary()]);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const openUpdate = (alert: FraudAlert) => {
    setSelected(alert);
    setDecision({ status: alert.status === 'OPEN' ? 'ACKNOWLEDGED' : 'RESOLVED', notes: '' });
  };

  const submitUpdate = async (event: FormEvent) => {
    event.preventDefault();
    if (!selected) return;
    setBusy(true);
    setError(null);
    try {
      await api.patch(`/fraud/alerts/${selected.id}/status`, {
        status: decision.status,
        notes: decision.notes || undefined,
      });
      setSelected(null);
      setNotice('Alert updated');
      await Promise.all([load(), loadSummary()]);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div>
      <PageHeader
        title="Fraud & risk"
        subtitle="Automated risk detection, alert triage and public verification monitoring."
        actions={
          canAct ? (
            <button className="btn btn-primary" onClick={() => void scan()} disabled={busy}>
              {busy ? 'Scanning…' : 'Run fraud scan'}
            </button>
          ) : undefined
        }
      />

      {notice && <Alert tone="success">{notice}</Alert>}
      {error && <Alert>{error}</Alert>}

      {summary && (
        <div className="stats">
          <Stat label="Open alerts" value={summary.openAlerts} tone={summary.openAlerts > 0 ? 'amber' : undefined} hint={`${summary.criticalAlerts} critical · ${summary.highAlerts} high`} />
          <Stat label="Average risk score" value={summary.averageRiskScore.toFixed(1)} tone={summary.averageRiskScore >= 60 ? 'red' : 'teal'} hint="Across open alerts" />
          <Stat label="Medium / low" value={`${summary.mediumAlerts} / ${summary.lowAlerts}`} />
          <Stat label="Public verifications" value={stats?.totalVerifications ?? '—'} tone="blue" hint={stats ? `${stats.last24Hours} in the last 24h` : ''} />
          <Stat label="Suspicious verifications" value={stats?.suspicious ?? '—'} tone={(stats?.suspicious ?? 0) > 0 ? 'amber' : undefined} hint={`${stats?.notFound ?? 0} not found`} />
        </div>
      )}

      <div className="card mt-md">
        <div className="toolbar">
          <div className="filters">
            <select value={status} onChange={(e) => { setPage(0); setStatus(e.target.value); }}>
              {ALERT_STATUSES.map((entry) => <option key={entry} value={entry}>{label(entry)}</option>)}
              <option value="">All alerts</option>
            </select>
          </div>
          <span className="page-note">{alerts ? `${alerts.totalElements} alerts` : ''}</span>
        </div>

        {loading && !alerts && <Loading label="Loading fraud alerts…" />}
        {alerts && alerts.content.length === 0 && (
          <EmptyState title="No alerts" message="No fraud alerts match this filter." />
        )}

        {alerts && alerts.content.length > 0 && (
          <>
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr><th>Type</th><th>Severity</th><th>Product</th><th>Risk</th><th>Status</th><th>Detected</th><th>Reasons</th><th /></tr>
                </thead>
                <tbody>
                  {alerts.content.map((alert) => (
                    <tr key={alert.id}>
                      <td className="strong">{label(alert.type)}</td>
                      <td><Badge value={alert.severity} /></td>
                      <td>
                        {alert.productPublicId ? (
                          <Link to={`/products/${alert.productPublicId}`}>{alert.productName ?? alert.productPublicId}</Link>
                        ) : '—'}
                      </td>
                      <td className="strong">{alert.riskScore}</td>
                      <td><Badge value={alert.status} /></td>
                      <td className="muted small">{formatDate(alert.detectedAt)}</td>
                      <td className="muted small" style={{ maxWidth: 260 }}>{alert.reasons ?? '—'}</td>
                      <td className="actions">
                        {canAct && alert.status !== 'RESOLVED' && (
                          <button className="btn btn-ghost btn-sm" onClick={() => openUpdate(alert)}>Triage</button>
                        )}
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <div className="pagination">
              <button className="btn btn-ghost btn-sm" disabled={alerts.first} onClick={() => setPage((c) => Math.max(0, c - 1))}>Previous</button>
              <span>Page {alerts.page + 1} of {Math.max(alerts.totalPages, 1)}</span>
              <button className="btn btn-ghost btn-sm" disabled={alerts.last} onClick={() => setPage((c) => c + 1)}>Next</button>
            </div>
          </>
        )}
      </div>

      <div className="card mt-md">
        <div className="card-head">
          <div>
            <h2 className="card-title">Recent public verifications</h2>
            <p className="card-sub">Consumer scans and their outcomes</p>
          </div>
          {stats && (
            <div className="row gap-sm wrap">
              <span className="pill">Authentic {stats.authentic}</span>
              <span className="pill">Suspicious {stats.suspicious}</span>
              <span className="pill">Not found {stats.notFound}</span>
            </div>
          )}
        </div>
        {activity.length === 0 ? (
          <p className="muted small">No verification activity recorded yet.</p>
        ) : (
          <div className="table-wrap">
            <table className="table">
              <thead><tr><th>QR code</th><th>Product</th><th>Result</th><th>Risk</th><th>Country</th><th>When</th></tr></thead>
              <tbody>
                {activity.map((item) => (
                  <tr key={item.id}>
                    <td className="mono">{item.qrCode}</td>
                    <td>{item.productName ?? item.productPublicId ?? '—'}</td>
                    <td><Badge value={item.result} /></td>
                    <td>{item.riskScore}</td>
                    <td className="muted small">{item.country ?? '—'}</td>
                    <td className="muted small">{formatDate(item.verifiedAt)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      <Modal
        open={Boolean(selected)}
        title="Triage fraud alert"
        onClose={() => setSelected(null)}
        footer={<><button className="btn btn-ghost" onClick={() => setSelected(null)}>Cancel</button><button className="btn btn-primary" form="alert-form" type="submit" disabled={busy}>{busy ? 'Saving…' : 'Update alert'}</button></>}
      >
        {selected && (
          <div className="stack">
            <p className="muted">{selected.reasons ?? selected.details ?? 'No further details available.'}</p>
            <form id="alert-form" className="form" onSubmit={submitUpdate}>
              <div className="field">
                <label>New status</label>
                <select value={decision.status} onChange={(e) => setDecision({ ...decision, status: e.target.value })}>
                  {ALERT_STATUSES.map((entry) => <option key={entry} value={entry}>{label(entry)}</option>)}
                </select>
              </div>
              <div className="field">
                <label>Resolution notes</label>
                <textarea value={decision.notes} onChange={(e) => setDecision({ ...decision, notes: e.target.value })} />
              </div>
            </form>
          </div>
        )}
      </Modal>
    </div>
  );
}
