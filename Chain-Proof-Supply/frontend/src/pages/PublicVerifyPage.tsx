import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { api, errorMessage } from '../api/client';
import type { PublicVerification } from '../api/types';
import { Alert, Badge, KeyValue, Loading, formatDate, formatDay, labelFromStage } from '../components/ui';

export default function PublicVerifyPage() {
  const { code: routeCode } = useParams();
  const navigate = useNavigate();
  const [code, setCode] = useState(routeCode ?? '');
  const [result, setResult] = useState<PublicVerification | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const verify = useCallback(async (value: string) => {
    const trimmed = value.trim();
    if (!trimmed) {
      setError('Enter a QR code to verify');
      return;
    }
    setError(null);
    setLoading(true);
    setResult(null);
    try {
      const response = await api.get<PublicVerification>(`/public/verify/${encodeURIComponent(trimmed)}`);
      setResult(response.data);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    if (routeCode) {
      setCode(routeCode);
      void verify(routeCode);
    }
  }, [routeCode, verify]);

  const submit = (event: FormEvent) => {
    event.preventDefault();
    void verify(code);
    if (code.trim()) {
      navigate(`/verify/${encodeURIComponent(code.trim())}`, { replace: true });
    }
  };

  const tone = result?.result === 'AUTHENTIC'
    ? 'authentic'
    : result?.result === 'SUSPICIOUS'
      ? 'suspicious'
      : 'notfound';

  return (
    <div className="verify-page">
      <div className="verify-top">
        <Link className="verify-brand" to="/">
          <span className="brand-mark" aria-hidden="true" />
          ChainProof
        </Link>
        <Link className="btn btn-ghost btn-sm" to="/login">
          Organization sign in
        </Link>
      </div>

      <div className="verify-shell">
        <div className="card">
          <div className="verify-hero">
            <Badge value="PUBLIC VERIFICATION" />
            <h1 className="mt-sm">Verify a product's authenticity</h1>
            <p className="subtitle" style={{ margin: '0 auto' }}>
              Scan the QR code on a product or enter the code printed beneath it. You will see the
              recorded supply chain history and the ledger integrity result.
            </p>
            <form className="verify-form" onSubmit={submit}>
              <input
                value={code}
                onChange={(event) => setCode(event.target.value)}
                placeholder="e.g. CP-XXXXXXXXXXXX"
                aria-label="QR code"
              />
              <button className="btn btn-primary" type="submit" disabled={loading}>
                {loading ? 'Verifying…' : 'Verify'}
              </button>
            </form>
          </div>
        </div>

        {error && <Alert>{error}</Alert>}
        {loading && (
          <div className="card">
            <Loading label="Checking the ledger and supply chain history…" />
          </div>
        )}

        {result && (
          <>
            <div className={`result-banner ${tone}`}>
              <div className="result-icon">{result.authentic ? '✓' : result.suspicious ? '!' : '×'}</div>
              <div>
                <h2>
                  {result.authentic
                    ? 'Authentic product'
                    : result.suspicious
                      ? 'Verification is suspicious'
                      : 'Product not recognised'}
                </h2>
                <p>{result.message}</p>
                <div className="row gap-sm wrap mt-sm">
                  <Badge value={result.result} />
                  <span className="pill">Risk score {result.riskScore}</span>
                  <span className="pill">
                    Ledger {result.blockchain.simulated ? 'simulated' : 'Fabric'}
                  </span>
                  <span className="pill">
                    {result.blockchain.historyVerified ? 'History verified' : 'History not verified'}
                  </span>
                </div>
              </div>
            </div>

            {result.alerts.length > 0 && (
              <Alert tone={result.suspicious ? 'warning' : 'info'}>
                <strong>Verification alerts</strong>
                <ul style={{ margin: '6px 0 0', paddingLeft: 18 }}>
                  {result.alerts.map((alert) => (
                    <li key={alert}>{alert}</li>
                  ))}
                </ul>
              </Alert>
            )}

            <div className="split">
              <div className="stack">
                <div className="card">
                  <div className="card-head">
                    <div>
                      <h2 className="card-title">Product record</h2>
                      <p className="card-sub">Published details for the scanned identifier</p>
                    </div>
                    <Badge value={result.productStatus} />
                  </div>
                  <KeyValue
                    items={[
                      ['Product', result.productName ?? '—'],
                      ['Category', result.category ?? '—'],
                      ['Manufacturer', result.manufacturer ?? '—'],
                      ['SKU', result.sku ?? '—'],
                      ['Current stage', result.currentStage ? labelFromStage(result.currentStage) : '—'],
                      ['Registered', formatDate(result.registeredAt)],
                      ['Manufacturing date', result.manufacturingDate ? formatDay(result.manufacturingDate) : '—'],
                      ['Expiry date', result.expiryDate ? formatDay(result.expiryDate) : '—'],
                    ]}
                  />
                </div>

                <div className="card">
                  <div className="card-head">
                    <div>
                      <h2 className="card-title">Recorded journey</h2>
                      <p className="card-sub">{result.history.length} lifecycle events</p>
                    </div>
                  </div>
                  {result.history.length === 0 ? (
                    <p className="muted small">No lifecycle events recorded yet.</p>
                  ) : (
                    <div className="timeline">
                      {result.history.map((item, index) => (
                        <div className="timeline-item" key={`${item.stage}-${index}`}>
                          <span className="timeline-dot" />
                          <div className="timeline-body">
                            <div className="timeline-title">
                              {labelFromStage(item.stage)}
                              <span className="muted small">#{index + 1}</span>
                            </div>
                            <div className="timeline-meta">{item.location ?? 'Location not recorded'}</div>
                            <div className="timeline-meta">{formatDate(item.timestamp)}</div>
                          </div>
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              </div>

              <div className="stack">
                <div className="card">
                  <div className="card-head">
                    <div>
                      <h2 className="card-title">Blockchain evidence</h2>
                      <p className="card-sub">Independently verifiable ledger record</p>
                    </div>
                  </div>
                  <KeyValue
                    items={[
                      ['Ledger mode', result.blockchain.simulated ? 'Simulated hash chain' : 'Hyperledger Fabric'],
                      ['Network', result.blockchain.network],
                      ['Transactions', result.blockchain.transactionCount],
                      ['History intact', result.blockchain.historyVerified ? 'Yes' : 'No'],
                      ['Latest tx', result.blockchain.latestTransactionId ?? '—'],
                      ['Verified at', formatDate(result.verifiedAt)],
                    ]}
                  />
                </div>
                <div className="card">
                  <div className="card-head">
                    <div>
                      <h2 className="card-title">What this means</h2>
                    </div>
                  </div>
                  <p className="muted small">
                    ChainProof compares the scanned identifier with the recorded product and its
                    immutable event history. A green result means the identifier is active, the
                    product exists on the ledger and the event chain is internally consistent.
                  </p>
                  <div className="divider" />
                  <p className="muted small">
                    This page never exposes supplier or customer contact details. For confidential
                    supply chain data, sign in with an authorized organization account.
                  </p>
                </div>
              </div>
            </div>
          </>
        )}

        {!result && !loading && !error && (
          <p className="muted small" style={{ textAlign: 'center' }}>
            Every verification is logged for fraud analytics. No personal data is required.
          </p>
        )}
      </div>
    </div>
  );
}
