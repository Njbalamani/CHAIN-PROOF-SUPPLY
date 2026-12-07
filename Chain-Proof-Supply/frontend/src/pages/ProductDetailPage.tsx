import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link, useParams } from 'react-router-dom';
import { api, errorMessage } from '../api/client';
import { LIFECYCLE_STAGES, label } from '../api/constants';
import type {
  Batch,
  FraudAlert,
  Organization,
  PageResponse,
  ProductDetail,
  QrCode,
  Serial,
  SupplyChainEvent,
} from '../api/types';
import { useAuth } from '../auth/AuthContext';
import {
  Alert,
  Badge,
  EmptyState,
  KeyValue,
  Loading,
  Modal,
  PageHeader,
  formatDate,
  formatDay,
  labelFromStage,
} from '../components/ui';

type Tab = 'timeline' | 'batches' | 'serials' | 'qr' | 'fraud';

export default function ProductDetailPage() {
  const { publicId = '' } = useParams();
  const { hasRole, user } = useAuth();
  const canWrite = hasRole('PLATFORM_ADMIN', 'ORG_ADMIN', 'SUPPLY_CHAIN_OPERATOR');
  const canRecall = hasRole('PLATFORM_ADMIN', 'ORG_ADMIN');
  const [detail, setDetail] = useState<ProductDetail | null>(null);
  const [alerts, setAlerts] = useState<FraudAlert[]>([]);
  const [organizations, setOrganizations] = useState<Organization[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [tab, setTab] = useState<Tab>('timeline');

  const [eventOpen, setEventOpen] = useState(false);
  const [custodyOpen, setCustodyOpen] = useState(false);
  const [batchOpen, setBatchOpen] = useState(false);
  const [serialOpen, setSerialOpen] = useState(false);
  const [qrOpen, setQrOpen] = useState(false);
  const [busy, setBusy] = useState(false);
  const [modalError, setModalError] = useState<string | null>(null);

  const [eventForm, setEventForm] = useState({
    stage: 'MANUFACTURING',
    batchId: '',
    previousLocation: '',
    newLocation: '',
    responsibleOrgId: '',
    notes: '',
  });
  const [custodyForm, setCustodyForm] = useState({ toOrganizationId: '', batchId: '', notes: '' });
  const [batchForm, setBatchForm] = useState({
    batchCode: '',
    productionDate: '',
    expiryDate: '',
    quantity: '100',
    notes: '',
  });
  const [serialForm, setSerialForm] = useState({ count: '10', prefix: '', batchId: '' });
  const [qrForm, setQrForm] = useState({ batchId: '', serialId: '' });

  const load = useCallback(async () => {
    if (!publicId) return;
    setLoading(true);
    setError(null);
    try {
      const [detailRes, alertsRes] = await Promise.all([
        api.get<ProductDetail>(`/products/${encodeURIComponent(publicId)}/detail`),
        api.get<FraudAlert[]>(`/products/${encodeURIComponent(publicId)}/fraud-alerts`).catch(() => ({ data: [] })),
      ]);
      setDetail(detailRes.data);
      setAlerts(alertsRes.data);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [publicId]);

  useEffect(() => {
    void load();
  }, [load]);

  useEffect(() => {
    if (!canWrite) return;
    api
      .get<PageResponse<Organization>>('/organizations', { params: { status: 'VERIFIED', size: 100 } })
      .then((response) => setOrganizations(response.data.content))
      .catch(() => setOrganizations([]));
  }, [canWrite]);

  const closeModals = () => {
    setEventOpen(false);
    setCustodyOpen(false);
    setBatchOpen(false);
    setSerialOpen(false);
    setQrOpen(false);
    setModalError(null);
  };

  const runAction = async (action: () => Promise<void>) => {
    setBusy(true);
    setModalError(null);
    try {
      await action();
      closeModals();
      await load();
    } catch (err) {
      setModalError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const submitEvent = async (event: FormEvent) => {
    event.preventDefault();
    await runAction(async () => {
      await api.post(`/products/${encodeURIComponent(publicId)}/events`, {
        stage: eventForm.stage,
        batchId: eventForm.batchId ? Number(eventForm.batchId) : undefined,
        previousLocation: eventForm.previousLocation || undefined,
        newLocation: eventForm.newLocation || undefined,
        responsibleOrgId: eventForm.responsibleOrgId
          ? Number(eventForm.responsibleOrgId)
          : user?.organizationId,
        notes: eventForm.notes || undefined,
      });
      setEventForm((current) => ({ ...current, previousLocation: '', newLocation: '', notes: '' }));
    });
  };

  const submitCustody = async (event: FormEvent) => {
    event.preventDefault();
    await runAction(async () => {
      await api.post(`/products/${encodeURIComponent(publicId)}/custody-transfers`, {
        toOrganizationId: Number(custodyForm.toOrganizationId),
        batchId: custodyForm.batchId ? Number(custodyForm.batchId) : undefined,
        notes: custodyForm.notes || undefined,
      });
      setCustodyForm({ toOrganizationId: '', batchId: '', notes: '' });
    });
  };

  const submitBatch = async (event: FormEvent) => {
    event.preventDefault();
    await runAction(async () => {
      await api.post(`/products/${encodeURIComponent(publicId)}/batches`, {
        batchCode: batchForm.batchCode || undefined,
        productionDate: batchForm.productionDate || undefined,
        expiryDate: batchForm.expiryDate || undefined,
        quantity: Number(batchForm.quantity),
        notes: batchForm.notes || undefined,
      });
      setBatchForm({ batchCode: '', productionDate: '', expiryDate: '', quantity: '100', notes: '' });
    });
  };

  const submitSerials = async (event: FormEvent) => {
    event.preventDefault();
    await runAction(async () => {
      await api.post(`/products/${encodeURIComponent(publicId)}/serials`, {
        count: Number(serialForm.count),
        prefix: serialForm.prefix || undefined,
        batchId: serialForm.batchId ? Number(serialForm.batchId) : undefined,
      });
      setSerialForm((current) => ({ ...current, count: '10' }));
    });
  };

  const submitQr = async (event: FormEvent) => {
    event.preventDefault();
    await runAction(async () => {
      await api.post(`/products/${encodeURIComponent(publicId)}/qr`, {
        batchId: qrForm.batchId ? Number(qrForm.batchId) : undefined,
        serialId: qrForm.serialId ? Number(qrForm.serialId) : undefined,
      });
      setQrForm({ batchId: '', serialId: '' });
    });
  };

  const recallProduct = async () => {
    const reason = window.prompt('Recall reason', 'Product recalled due to investigation');
    if (!reason) return;
    await runAction(async () => {
      await api.post(`/products/${encodeURIComponent(publicId)}/recall`, { reason });
    });
  };

  if (loading && !detail) {
    return <Loading label="Loading product record…" />;
  }
  if (error || !detail) {
    return (
      <div className="stack">
        <Link className="link-btn" to="/products">← Back to products</Link>
        <Alert>{error ?? 'Product not found'}</Alert>
      </div>
    );
  }

  const { product, timeline, batches, serials, qrCodes } = detail;
  const stageIndex = product.currentStage ? LIFECYCLE_STAGES.indexOf(product.currentStage) : -1;

  return (
    <div className="stack">
      <div>
        <Link className="link-btn" to="/products">← Back to products</Link>
      </div>
      <PageHeader
        title={product.name}
        subtitle={`${product.publicId}${product.sku ? ` · SKU ${product.sku}` : ''}`}
        actions={
          <>
            <Badge value={product.status} />
            {canWrite && (
              <>
                <button className="btn btn-secondary btn-sm" onClick={() => setEventOpen(true)}>Record event</button>
                <button className="btn btn-secondary btn-sm" onClick={() => setCustodyOpen(true)}>Transfer custody</button>
                <button className="btn btn-secondary btn-sm" onClick={() => setQrOpen(true)}>Generate QR</button>
              </>
            )}
            {canRecall && product.status !== 'RECALLED' && (
              <button className="btn btn-danger btn-sm" onClick={() => void recallProduct()}>Recall</button>
            )}
          </>
        }
      />

      {error && <Alert>{error}</Alert>}

      <div className="grid grid-4">
        <div className="stat stat-teal">
          <span className="stat-label">Current stage</span>
          <span className="stat-value" style={{ fontSize: 18 }}>
            {product.currentStage ? labelFromStage(product.currentStage) : 'Not started'}
          </span>
          <span className="stat-hint">{stageIndex >= 0 ? `Step ${stageIndex + 1} of ${LIFECYCLE_STAGES.length}` : 'No events yet'}</span>
        </div>
        <div className="stat">
          <span className="stat-label">Batches</span>
          <span className="stat-value">{batches.length}</span>
          <span className="stat-hint">{serials.length} serial numbers</span>
        </div>
        <div className="stat">
          <span className="stat-label">QR codes</span>
          <span className="stat-value">{qrCodes.length}</span>
          <span className="stat-hint">Public verification identifiers</span>
        </div>
        <div className="stat stat-amber">
          <span className="stat-label">Fraud alerts</span>
          <span className="stat-value">{alerts.filter((a) => a.status === 'OPEN').length}</span>
          <span className="stat-hint">{alerts.length} total alerts</span>
        </div>
      </div>

      <div className="card">
        <div className="card-head">
          <div>
            <h2 className="card-title">Product details</h2>
            <p className="card-sub">Core record and current custody</p>
          </div>
        </div>
        <KeyValue
          items={[
            ['Public ID', <span className="mono">{product.publicId}</span>],
            ['Category', product.categoryName ?? '—'],
            ['Manufacturer', product.manufacturerName ?? '—'],
            ['Current custodian', product.currentCustodianName ?? '—'],
            ['Origin location', product.originLocation ?? '—'],
            ['Unit of measure', product.unitOfMeasure ?? '—'],
            ['Expiration applicable', product.expirationApplicable ? 'Yes' : 'No'],
            ['Registered', formatDate(product.registeredAt)],
            ['Description', product.description ?? '—'],
          ]}
        />
      </div>

      <div className="card">
        <div className="toolbar" style={{ marginBottom: 0 }}>
          <div className="filters">
            {(['timeline', 'batches', 'serials', 'qr', 'fraud'] as Tab[]).map((item) => (
              <button
                key={item}
                className={`btn btn-sm ${tab === item ? 'btn-primary' : 'btn-ghost'}`}
                onClick={() => setTab(item)}
              >
                {item === 'qr' ? 'QR codes' : label(item)}
              </button>
            ))}
          </div>
          {canWrite && tab === 'batches' && (
            <button className="btn btn-secondary btn-sm" onClick={() => setBatchOpen(true)}>Create batch</button>
          )}
          {canWrite && tab === 'serials' && (
            <button className="btn btn-secondary btn-sm" onClick={() => setSerialOpen(true)}>Assign serials</button>
          )}
        </div>
        <div className="divider" />

        {tab === 'timeline' && (
          timeline.length === 0 ? (
            <EmptyState title="No lifecycle events yet" message="Record the first event to start the immutable product journey." />
          ) : (
            <div className="timeline">
              {timeline.map((event: SupplyChainEvent) => (
                <div className="timeline-item" key={event.id}>
                  <span className="timeline-dot" />
                  <div className="timeline-body">
                    <div className="timeline-title">
                      {labelFromStage(event.stage)}
                      <Badge value={event.blockchainStatus ?? 'RECORDED'} />
                      {event.simulated && <span className="pill">simulated</span>}
                    </div>
                    <div className="timeline-meta">
                      {event.newLocation ?? event.previousLocation ?? 'No location'} · {formatDate(event.eventTimestamp)}
                    </div>
                    <div className="timeline-meta">
                      Responsible: {event.responsibleOrgName ?? '—'} · Recorded by {event.recordedBy ?? '—'}
                    </div>
                    {event.notes && <div className="timeline-note">{event.notes}</div>}
                    {event.blockchainTxId && <div className="hash">{event.blockchainTxId}</div>}
                  </div>
                </div>
              ))}
            </div>
          )
        )}

        {tab === 'batches' && (
          batches.length === 0 ? (
            <EmptyState title="No batches" message="Create a batch for production and lot tracking." />
          ) : (
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr><th>Batch code</th><th>Production</th><th>Expiry</th><th>Quantity</th><th>Remaining</th><th>Status</th></tr>
                </thead>
                <tbody>
                  {batches.map((batch: Batch) => (
                    <tr key={batch.id}>
                      <td className="mono">{batch.batchCode}</td>
                      <td>{formatDay(batch.productionDate)}</td>
                      <td>{formatDay(batch.expiryDate)}</td>
                      <td>{batch.quantity}</td>
                      <td>{batch.remainingQuantity}</td>
                      <td><Badge value={batch.status} /></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )
        )}

        {tab === 'serials' && (
          serials.length === 0 ? (
            <EmptyState title="No serial numbers" message="Assign serial numbers for item-level traceability." />
          ) : (
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr><th>Serial number</th><th>Batch</th><th>Status</th><th>Assigned</th></tr>
                </thead>
                <tbody>
                  {serials.map((serial: Serial) => (
                    <tr key={serial.id}>
                      <td className="mono">{serial.serialNumber}</td>
                      <td className="mono">{serial.batchCode ?? '—'}</td>
                      <td><Badge value={serial.status} /></td>
                      <td className="muted small">{formatDate(serial.assignedAt)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )
        )}

        {tab === 'qr' && (
          qrCodes.length === 0 ? (
            <EmptyState title="No QR codes" message="Generate a QR code to enable public verification." />
          ) : (
            <div className="qr-grid">
              {qrCodes.map((qr: QrCode) => (
                <div className="qr-card" key={qr.id}>
                  <img className="qr-img" src={qr.imageDataUri} alt={`QR ${qr.code}`} />
                  <div className="mono small">{qr.code}</div>
                  <div className="muted small">{qr.batchCode ?? 'Product-level'}</div>
                  <a className="btn btn-ghost btn-sm" href={`/verify/${encodeURIComponent(qr.code)}`} target="_blank" rel="noreferrer">
                    Verify
                  </a>
                </div>
              ))}
            </div>
          )
        )}

        {tab === 'fraud' && (
          alerts.length === 0 ? (
            <EmptyState title="No fraud alerts" message="No risk indicators have been raised for this product." />
          ) : (
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr><th>Type</th><th>Severity</th><th>Status</th><th>Risk</th><th>Detected</th><th>Reasons</th></tr>
                </thead>
                <tbody>
                  {alerts.map((alert) => (
                    <tr key={alert.id}>
                      <td>{label(alert.type)}</td>
                      <td><Badge value={alert.severity} /></td>
                      <td><Badge value={alert.status} /></td>
                      <td>{alert.riskScore}</td>
                      <td className="muted small">{formatDate(alert.detectedAt)}</td>
                      <td className="muted small">{alert.reasons ?? '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )
        )}
      </div>

      <Modal open={eventOpen} title="Record lifecycle event" onClose={closeModals}
        footer={<><button className="btn btn-ghost" onClick={closeModals}>Cancel</button><button className="btn btn-primary" form="event-form" type="submit" disabled={busy}>{busy ? 'Saving…' : 'Record event'}</button></>}>
        {modalError && <Alert>{modalError}</Alert>}
        <form id="event-form" className="form" onSubmit={submitEvent}>
          <div className="form-grid">
            <div className="field">
              <label>Stage</label>
              <select value={eventForm.stage} onChange={(e) => setEventForm({ ...eventForm, stage: e.target.value })}>
                {LIFECYCLE_STAGES.map((stage) => <option key={stage} value={stage}>{labelFromStage(stage)}</option>)}
              </select>
            </div>
            <div className="field">
              <label>Batch (optional)</label>
              <select value={eventForm.batchId} onChange={(e) => setEventForm({ ...eventForm, batchId: e.target.value })}>
                <option value="">Product-level event</option>
                {batches.map((batch) => <option key={batch.id} value={batch.id}>{batch.batchCode}</option>)}
              </select>
            </div>
            <div className="field">
              <label>Previous location</label>
              <input value={eventForm.previousLocation} onChange={(e) => setEventForm({ ...eventForm, previousLocation: e.target.value })} />
            </div>
            <div className="field">
              <label>New location</label>
              <input value={eventForm.newLocation} onChange={(e) => setEventForm({ ...eventForm, newLocation: e.target.value })} />
            </div>
            <div className="field full">
              <label>Responsible organization</label>
              <select value={eventForm.responsibleOrgId} onChange={(e) => setEventForm({ ...eventForm, responsibleOrgId: e.target.value })}>
                <option value="">Current organization</option>
                {organizations.map((org) => <option key={org.id} value={org.id}>{org.name}</option>)}
              </select>
            </div>
            <div className="field full">
              <label>Notes</label>
              <textarea value={eventForm.notes} onChange={(e) => setEventForm({ ...eventForm, notes: e.target.value })} />
            </div>
          </div>
        </form>
      </Modal>

      <Modal open={custodyOpen} title="Transfer custody" onClose={closeModals}
        footer={<><button className="btn btn-ghost" onClick={closeModals}>Cancel</button><button className="btn btn-primary" form="custody-form" type="submit" disabled={busy}>{busy ? 'Saving…' : 'Transfer'}</button></>}>
        {modalError && <Alert>{modalError}</Alert>}
        <form id="custody-form" className="form" onSubmit={submitCustody}>
          <div className="field">
            <label>Receiving organization</label>
            <select required value={custodyForm.toOrganizationId} onChange={(e) => setCustodyForm({ ...custodyForm, toOrganizationId: e.target.value })}>
              <option value="">Select verified organization</option>
              {organizations.filter((org) => org.id !== user?.organizationId).map((org) => <option key={org.id} value={org.id}>{org.name} ({label(org.type)})</option>)}
            </select>
          </div>
          <div className="field">
            <label>Batch (optional)</label>
            <select value={custodyForm.batchId} onChange={(e) => setCustodyForm({ ...custodyForm, batchId: e.target.value })}>
              <option value="">Whole product</option>
              {batches.map((batch) => <option key={batch.id} value={batch.id}>{batch.batchCode}</option>)}
            </select>
          </div>
          <div className="field">
            <label>Notes</label>
            <textarea value={custodyForm.notes} onChange={(e) => setCustodyForm({ ...custodyForm, notes: e.target.value })} />
          </div>
        </form>
      </Modal>

      <Modal open={batchOpen} title="Create batch" onClose={closeModals}
        footer={<><button className="btn btn-ghost" onClick={closeModals}>Cancel</button><button className="btn btn-primary" form="batch-form" type="submit" disabled={busy}>{busy ? 'Saving…' : 'Create batch'}</button></>}>
        {modalError && <Alert>{modalError}</Alert>}
        <form id="batch-form" className="form" onSubmit={submitBatch}>
          <div className="form-grid">
            <div className="field"><label>Batch code (optional)</label><input value={batchForm.batchCode} onChange={(e) => setBatchForm({ ...batchForm, batchCode: e.target.value })} /></div>
            <div className="field"><label>Quantity</label><input type="number" min={1} required value={batchForm.quantity} onChange={(e) => setBatchForm({ ...batchForm, quantity: e.target.value })} /></div>
            <div className="field"><label>Production date</label><input type="date" value={batchForm.productionDate} onChange={(e) => setBatchForm({ ...batchForm, productionDate: e.target.value })} /></div>
            <div className="field"><label>Expiry date</label><input type="date" value={batchForm.expiryDate} onChange={(e) => setBatchForm({ ...batchForm, expiryDate: e.target.value })} /></div>
            <div className="field full"><label>Notes</label><textarea value={batchForm.notes} onChange={(e) => setBatchForm({ ...batchForm, notes: e.target.value })} /></div>
          </div>
        </form>
      </Modal>

      <Modal open={serialOpen} title="Assign serial numbers" onClose={closeModals}
        footer={<><button className="btn btn-ghost" onClick={closeModals}>Cancel</button><button className="btn btn-primary" form="serial-form" type="submit" disabled={busy}>{busy ? 'Saving…' : 'Assign serials'}</button></>}>
        {modalError && <Alert>{modalError}</Alert>}
        <form id="serial-form" className="form" onSubmit={submitSerials}>
          <div className="form-grid">
            <div className="field"><label>Count</label><input type="number" min={1} max={1000} required value={serialForm.count} onChange={(e) => setSerialForm({ ...serialForm, count: e.target.value })} /></div>
            <div className="field"><label>Prefix (optional)</label><input value={serialForm.prefix} onChange={(e) => setSerialForm({ ...serialForm, prefix: e.target.value })} /></div>
            <div className="field full">
              <label>Batch (optional)</label>
              <select value={serialForm.batchId} onChange={(e) => setSerialForm({ ...serialForm, batchId: e.target.value })}>
                <option value="">No batch</option>
                {batches.map((batch) => <option key={batch.id} value={batch.id}>{batch.batchCode}</option>)}
              </select>
            </div>
          </div>
        </form>
      </Modal>

      <Modal open={qrOpen} title="Generate QR code" onClose={closeModals}
        footer={<><button className="btn btn-ghost" onClick={closeModals}>Cancel</button><button className="btn btn-primary" form="qr-form" type="submit" disabled={busy}>{busy ? 'Generating…' : 'Generate'}</button></>}>
        {modalError && <Alert>{modalError}</Alert>}
        <form id="qr-form" className="form" onSubmit={submitQr}>
          <div className="field">
            <label>Batch (optional)</label>
            <select value={qrForm.batchId} onChange={(e) => setQrForm({ ...qrForm, batchId: e.target.value })}>
              <option value="">Product-level QR</option>
              {batches.map((batch) => <option key={batch.id} value={batch.id}>{batch.batchCode}</option>)}
            </select>
          </div>
          <div className="field">
            <label>Serial (optional)</label>
            <select value={qrForm.serialId} onChange={(e) => setQrForm({ ...qrForm, serialId: e.target.value })}>
              <option value="">No serial</option>
              {serials.map((serial) => <option key={serial.id} value={serial.id}>{serial.serialNumber}</option>)}
            </select>
          </div>
          <p className="small muted">The QR code will link to the public verification page for this product.</p>
        </form>
      </Modal>
    </div>
  );
}
