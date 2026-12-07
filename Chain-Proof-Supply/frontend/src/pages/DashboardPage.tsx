import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api, errorMessage } from '../api/client';
import type { DashboardMetrics } from '../api/types';
import {
  Alert,
  Bars,
  Loading,
  PageHeader,
  Stat,
  Trend,
  formatDate,
} from '../components/ui';

export default function DashboardPage() {
  const [metrics, setMetrics] = useState<DashboardMetrics | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const response = await api.get<DashboardMetrics>('/analytics/dashboard');
      setMetrics(response.data);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  return (
    <div>
      <PageHeader
        title="Operations dashboard"
        subtitle="Live supply chain, verification and ledger posture across the platform."
        actions={
          <button className="btn btn-secondary btn-sm" onClick={() => void load()}>
            Refresh
          </button>
        }
      />

      {error && <Alert>{error}</Alert>}
      {loading && !metrics && <Loading label="Aggregating platform metrics…" />}

      {metrics && (
        <div className="stack">
          <div className="stats">
            <Stat label="Products" value={metrics.totalProducts} tone="teal"
              hint={`${metrics.verifiedProducts} verified · ${metrics.suspiciousProducts} suspicious`} />
            <Stat label="Ledger transactions" value={metrics.blockchainTransactions} tone="blue"
              hint={`${metrics.simulatedTransactions} simulated · ${metrics.confirmedTransactions} confirmed`} />
            <Stat label="Active shipments" value={metrics.activeShipments} tone="amber"
              hint={`${metrics.delayedShipments} delayed · ${metrics.deliveredShipments} delivered`} />
            <Stat label="Open fraud alerts" value={metrics.openFraudAlerts} tone="red"
              hint={`Average risk ${metrics.averageRiskScore.toFixed(1)}`} />
            <Stat label="Organizations" value={metrics.totalOrganizations}
              hint={`${metrics.verifiedOrganizations} verified · ${metrics.pendingOrganizations} pending`} />
            <Stat label="Public verifications" value={metrics.totalVerifications} tone="teal"
              hint={`${metrics.suspiciousVerifications} flagged as suspicious`} />
            <Stat label="Batches" value={metrics.totalBatches} hint={`${metrics.totalSerialNumbers} serial numbers`} />
            <Stat label="Pending approvals" value={metrics.pendingApprovals} tone="amber"
              hint={`${metrics.totalUsers} users · ${metrics.totalSuppliers} suppliers`} />
          </div>

          <div className="grid grid-2">
            <div className="card">
              <div className="card-head">
                <div>
                  <h2 className="card-title">Products by lifecycle stage</h2>
                  <p className="card-sub">Where products currently sit in the journey</p>
                </div>
                <Link className="btn btn-ghost btn-sm" to="/products">View products</Link>
              </div>
              <Bars data={metrics.productsByStage} emptyLabel="No lifecycle events recorded yet" />
            </div>

            <div className="card">
              <div className="card-head">
                <div>
                  <h2 className="card-title">Shipment status</h2>
                  <p className="card-sub">Distribution and delivery pipeline</p>
                </div>
                <Link className="btn btn-ghost btn-sm" to="/shipments">View shipments</Link>
              </div>
              <Bars data={metrics.shipmentStatusBreakdown} emptyLabel="No shipments yet" />
            </div>

            <div className="card">
              <div className="card-head">
                <div>
                  <h2 className="card-title">Ledger activity by type</h2>
                  <p className="card-sub">Every mutation is anchored to the ledger</p>
                </div>
                <Link className="btn btn-ghost btn-sm" to="/blockchain">Explorer</Link>
              </div>
              <Bars data={metrics.blockchainByType} emptyLabel="No ledger transactions yet" />
            </div>

            <div className="card">
              <div className="card-head">
                <div>
                  <h2 className="card-title">Risk indicators</h2>
                  <p className="card-sub">Open fraud signals across products</p>
                </div>
                <Link className="btn btn-ghost btn-sm" to="/fraud">Investigate</Link>
              </div>
              <Bars data={metrics.riskIndicators} emptyLabel="No active risk indicators" />
            </div>
          </div>

          <div className="split">
            <div className="card">
              <div className="card-head">
                <div>
                  <h2 className="card-title">Movement trend</h2>
                  <p className="card-sub">Supply chain events recorded per day</p>
                </div>
                <span className="pill">Generated {formatDate(metrics.generatedAt)}</span>
              </div>
              <Trend points={metrics.movementTrend} />
            </div>

            <div className="card">
              <div className="card-head">
                <div>
                  <h2 className="card-title">Platform posture</h2>
                  <p className="card-sub">Trust and verification summary</p>
                </div>
              </div>
              <div className="stack" style={{ gap: 12 }}>
                <div className="row between">
                  <span className="muted small">Verified organizations</span>
                  <strong>{metrics.verifiedOrganizations} / {metrics.totalOrganizations}</strong>
                </div>
                <div className="bar-track">
                  <div
                    className="bar-fill"
                    style={{
                      width: `${metrics.totalOrganizations === 0 ? 0
                        : (metrics.verifiedOrganizations / metrics.totalOrganizations) * 100}%`,
                    }}
                  />
                </div>
                <div className="row between">
                  <span className="muted small">Products with verified history</span>
                  <strong>{metrics.verifiedProducts} / {metrics.totalProducts}</strong>
                </div>
                <div className="bar-track">
                  <div
                    className="bar-fill"
                    style={{
                      width: `${metrics.totalProducts === 0 ? 0
                        : (metrics.verifiedProducts / metrics.totalProducts) * 100}%`,
                    }}
                  />
                </div>
                <div className="row between">
                  <span className="muted small">Confirmed ledger transactions</span>
                  <strong>{metrics.confirmedTransactions} / {metrics.blockchainTransactions}</strong>
                </div>
                <div className="bar-track">
                  <div
                    className="bar-fill"
                    style={{
                      width: `${metrics.blockchainTransactions === 0 ? 0
                        : (metrics.confirmedTransactions / metrics.blockchainTransactions) * 100}%`,
                    }}
                  />
                </div>
                <div className="divider" />
                <p className="muted small">
                  Failed transactions: {metrics.failedTransactions}. Use the blockchain explorer to
                  verify individual transaction hashes and the full chain integrity.
                </p>
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
