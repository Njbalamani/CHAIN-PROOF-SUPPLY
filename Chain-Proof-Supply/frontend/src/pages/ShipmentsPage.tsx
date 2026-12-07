import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { api, errorMessage } from '../api/client';
import { SHIPMENT_STATUSES, label } from '../api/constants';
import type {
  Organization,
  PageResponse,
  Product,
  Shipment,
  ShipmentDetail,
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
} from '../components/ui';

export default function ShipmentsPage() {
  const { hasRole, user } = useAuth();
  const canWrite = hasRole('PLATFORM_ADMIN', 'ORG_ADMIN', 'SUPPLY_CHAIN_OPERATOR');
  const canDetect = hasRole('PLATFORM_ADMIN', 'ORG_ADMIN', 'AUDITOR');
  const [data, setData] = useState<PageResponse<Shipment> | null>(null);
  const [products, setProducts] = useState<Product[]>([]);
  const [organizations, setOrganizations] = useState<Organization[]>([]);
  const [status, setStatus] = useState('');
  const [search, setSearch] = useState('');
  const [query, setQuery] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const [createOpen, setCreateOpen] = useState(false);
  const [form, setForm] = useState({
    productPublicId: '',
    originOrgId: user?.organizationId ? String(user.organizationId) : '',
    destinationOrgId: '',
    carrierName: '',
    carrierReference: '',
    originLocation: '',
    destinationLocation: '',
    expectedDeliveryDate: '',
    quantity: '',
    trackingNumber: '',
    notes: '',
  });
  const [busy, setBusy] = useState(false);
  const [modalError, setModalError] = useState<string | null>(null);

  const [detail, setDetail] = useState<ShipmentDetail | null>(null);
  const [detailOpen, setDetailOpen] = useState(false);
  const [statusForm, setStatusForm] = useState({
    status: 'DISPATCHED',
    location: '',
    description: '',
    delayReason: '',
  });
  const [eventForm, setEventForm] = useState({ eventType: 'CHECKPOINT', location: '', description: '' });

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const response = await api.get<PageResponse<Shipment>>('/shipments', {
        params: { page, size: 20, status: status || undefined, q: query || undefined },
      });
      setData(response.data);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [page, status, query]);

  useEffect(() => {
    void load();
  }, [load]);

  useEffect(() => {
    api.get<PageResponse<Product>>('/products', { params: { size: 200 } })
      .then((response) => setProducts(response.data.content))
      .catch(() => setProducts([]));
    api.get<PageResponse<Organization>>('/organizations', { params: { size: 200 } })
      .then((response) => setOrganizations(response.data.content))
      .catch(() => setOrganizations([]));
  }, []);

  const submitSearch = (event: FormEvent) => {
    event.preventDefault();
    setPage(0);
    setQuery(search.trim());
  };

  const submitCreate = async (event: FormEvent) => {
    event.preventDefault();
    setBusy(true);
    setModalError(null);
    try {
      await api.post('/shipments', {
        productPublicId: form.productPublicId || undefined,
        originOrgId: form.originOrgId ? Number(form.originOrgId) : undefined,
        destinationOrgId: form.destinationOrgId ? Number(form.destinationOrgId) : undefined,
        carrierName: form.carrierName || undefined,
        carrierReference: form.carrierReference || undefined,
        originLocation: form.originLocation || undefined,
        destinationLocation: form.destinationLocation || undefined,
        expectedDeliveryDate: form.expectedDeliveryDate || undefined,
        quantity: form.quantity ? Number(form.quantity) : undefined,
        trackingNumber: form.trackingNumber || undefined,
        notes: form.notes || undefined,
      });
      setCreateOpen(false);
      setNotice('Shipment created');
      setPage(0);
      await load();
    } catch (err) {
      setModalError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const openDetail = async (shipment: Shipment) => {
    setDetailOpen(true);
    setDetail(null);
    setModalError(null);
    try {
      const response = await api.get<ShipmentDetail>(`/shipments/${encodeURIComponent(shipment.trackingNumber)}`);
      setDetail(response.data);
    } catch (err) {
      setModalError(errorMessage(err));
    }
  };

  const refreshDetail = async (trackingNumber: string) => {
    const response = await api.get<ShipmentDetail>(`/shipments/${encodeURIComponent(trackingNumber)}`);
    setDetail(response.data);
  };

  const updateStatus = async (event: FormEvent) => {
    event.preventDefault();
    if (!detail) return;
    setBusy(true);
    setModalError(null);
    try {
      await api.patch(`/shipments/${encodeURIComponent(detail.shipment.trackingNumber)}/status`, {
        status: statusForm.status,
        location: statusForm.location || undefined,
        description: statusForm.description || undefined,
        delayReason: statusForm.delayReason || undefined,
      });
      await refreshDetail(detail.shipment.trackingNumber);
      await load();
    } catch (err) {
      setModalError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const addEvent = async (event: FormEvent) => {
    event.preventDefault();
    if (!detail) return;
    setBusy(true);
    setModalError(null);
    try {
      await api.post(`/shipments/${encodeURIComponent(detail.shipment.trackingNumber)}/events`, {
        eventType: eventForm.eventType,
        location: eventForm.location || undefined,
        description: eventForm.description || undefined,
      });
      setEventForm({ eventType: 'CHECKPOINT', location: '', description: '' });
      await refreshDetail(detail.shipment.trackingNumber);
    } catch (err) {
      setModalError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const detectDelays = async () => {
    setNotice(null);
    setError(null);
    try {
      await api.post('/shipments/detect-delays');
      setNotice('Delay detection started. Refresh in a moment to see updated statuses.');
      await load();
    } catch (err) {
      setError(errorMessage(err));
    }
  };

  return (
    <div>
      <PageHeader
        title="Shipments"
        subtitle="Dispatch, transit, delivery tracking and carrier information."
        actions={
          canWrite ? (
            <>
              {canDetect && <button className="btn btn-secondary btn-sm" onClick={() => void detectDelays()}>Detect delays</button>}
              <button className="btn btn-primary" onClick={() => setCreateOpen(true)}>Create shipment</button>
            </>
          ) : undefined
        }
      />

      {notice && <Alert tone="success">{notice}</Alert>}
      {error && <Alert>{error}</Alert>}

      <div className="toolbar">
        <form className="filters" onSubmit={submitSearch}>
          <input className="search-input" placeholder="Search tracking number or carrier" value={search} onChange={(e) => setSearch(e.target.value)} />
          <button className="btn btn-secondary btn-sm" type="submit">Search</button>
          <select value={status} onChange={(e) => { setPage(0); setStatus(e.target.value); }}>
            <option value="">All statuses</option>
            {SHIPMENT_STATUSES.map((entry) => <option key={entry} value={entry}>{label(entry)}</option>)}
          </select>
        </form>
        <span className="page-note">{data ? `${data.totalElements} shipments` : ''}</span>
      </div>

      {loading && !data && <Loading label="Loading shipments…" />}

      {data && data.content.length === 0 && (
        <div className="card">
          <EmptyState title="No shipments" message="Create a shipment to start tracking distribution." />
        </div>
      )}

      {data && data.content.length > 0 && (
        <div className="card">
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr>
                  <th>Tracking</th>
                  <th>Product</th>
                  <th>Route</th>
                  <th>Carrier</th>
                  <th>Expected</th>
                  <th>Status</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {data.content.map((shipment) => (
                  <tr key={shipment.id}>
                    <td className="mono strong">{shipment.trackingNumber}</td>
                    <td>{shipment.productName ?? '—'}</td>
                    <td className="muted small">
                      {shipment.originLocation ?? shipment.originOrgName ?? '—'} → {shipment.destinationLocation ?? shipment.destinationOrgName ?? '—'}
                    </td>
                    <td className="muted small">{shipment.carrierName ?? '—'}</td>
                    <td className="muted small">{formatDay(shipment.expectedDeliveryDate)}</td>
                    <td><Badge value={shipment.status} /></td>
                    <td className="actions">
                      <button className="btn btn-ghost btn-sm" onClick={() => void openDetail(shipment)}>Track</button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <div className="pagination">
            <button className="btn btn-ghost btn-sm" disabled={data.first} onClick={() => setPage((c) => Math.max(0, c - 1))}>Previous</button>
            <span>Page {data.page + 1} of {Math.max(data.totalPages, 1)}</span>
            <button className="btn btn-ghost btn-sm" disabled={data.last} onClick={() => setPage((c) => c + 1)}>Next</button>
          </div>
        </div>
      )}

      <Modal
        open={createOpen}
        title="Create shipment"
        onClose={() => setCreateOpen(false)}
        footer={<><button className="btn btn-ghost" onClick={() => setCreateOpen(false)}>Cancel</button><button className="btn btn-primary" form="shipment-form" type="submit" disabled={busy}>{busy ? 'Creating…' : 'Create shipment'}</button></>}
      >
        {modalError && <Alert>{modalError}</Alert>}
        <form id="shipment-form" className="form" onSubmit={submitCreate}>
          <div className="form-grid">
            <div className="field">
              <label>Product</label>
              <select value={form.productPublicId} onChange={(e) => setForm({ ...form, productPublicId: e.target.value })}>
                <option value="">No product</option>
                {products.map((product) => <option key={product.publicId} value={product.publicId}>{product.name} ({product.publicId})</option>)}
              </select>
            </div>
            <div className="field">
              <label>Destination organization</label>
              <select value={form.destinationOrgId} onChange={(e) => setForm({ ...form, destinationOrgId: e.target.value })}>
                <option value="">No destination</option>
                {organizations.filter((org) => org.id !== Number(form.originOrgId)).map((org) => <option key={org.id} value={org.id}>{org.name}</option>)}
              </select>
            </div>
            <div className="field"><label>Carrier name</label><input value={form.carrierName} onChange={(e) => setForm({ ...form, carrierName: e.target.value })} /></div>
            <div className="field"><label>Carrier reference</label><input value={form.carrierReference} onChange={(e) => setForm({ ...form, carrierReference: e.target.value })} /></div>
            <div className="field"><label>Origin location</label><input value={form.originLocation} onChange={(e) => setForm({ ...form, originLocation: e.target.value })} /></div>
            <div className="field"><label>Destination location</label><input value={form.destinationLocation} onChange={(e) => setForm({ ...form, destinationLocation: e.target.value })} /></div>
            <div className="field"><label>Expected delivery</label><input type="date" value={form.expectedDeliveryDate} onChange={(e) => setForm({ ...form, expectedDeliveryDate: e.target.value })} /></div>
            <div className="field"><label>Quantity</label><input type="number" min={1} value={form.quantity} onChange={(e) => setForm({ ...form, quantity: e.target.value })} /></div>
            <div className="field full"><label>Tracking number (optional)</label><input value={form.trackingNumber} onChange={(e) => setForm({ ...form, trackingNumber: e.target.value })} placeholder="Auto-generated if left blank" /></div>
            <div className="field full"><label>Notes</label><textarea value={form.notes} onChange={(e) => setForm({ ...form, notes: e.target.value })} /></div>
          </div>
        </form>
      </Modal>

      <Modal
        open={detailOpen}
        title={detail ? `Shipment ${detail.shipment.trackingNumber}` : 'Shipment'}
        onClose={() => { setDetailOpen(false); setDetail(null); }}
      >
        {modalError && <Alert>{modalError}</Alert>}
        {!detail && !modalError && <Loading label="Loading shipment…" />}
        {detail && (
          <div className="stack">
            <KeyValue
              items={[
                ['Status', <Badge value={detail.shipment.status} />],
                ['Product', detail.shipment.productName ?? '—'],
                ['Origin', detail.shipment.originOrgName ?? '—'],
                ['Destination', detail.shipment.destinationOrgName ?? '—'],
                ['Carrier', detail.shipment.carrierName ?? '—'],
                ['Expected delivery', formatDay(detail.shipment.expectedDeliveryDate)],
                ['Delivered', formatDate(detail.shipment.actualDeliveryDate)],
                ['Delay reason', detail.shipment.delayReason ?? '—'],
              ]}
            />

            <div className="divider" />
            <h3 className="card-title">Tracking events</h3>
            {detail.events.length === 0 ? (
              <p className="muted small">No tracking events.</p>
            ) : (
              <div className="timeline">
                {detail.events.map((event) => (
                  <div className="timeline-item" key={event.id}>
                    <span className="timeline-dot" />
                    <div className="timeline-body">
                      <div className="timeline-title">{label(event.eventType)}</div>
                      <div className="timeline-meta">{event.location ?? '—'} · {formatDate(event.eventTimestamp)}</div>
                      {event.description && <div className="timeline-note">{event.description}</div>}
                    </div>
                  </div>
                ))}
              </div>
            )}

            {canWrite && (
              <>
                <div className="divider" />
                <form className="form" onSubmit={updateStatus}>
                  <h3 className="card-title">Update status</h3>
                  <div className="form-grid">
                    <div className="field">
                      <label>New status</label>
                      <select value={statusForm.status} onChange={(e) => setStatusForm({ ...statusForm, status: e.target.value })}>
                        {SHIPMENT_STATUSES.map((entry) => <option key={entry} value={entry}>{label(entry)}</option>)}
                      </select>
                    </div>
                    <div className="field"><label>Location</label><input value={statusForm.location} onChange={(e) => setStatusForm({ ...statusForm, location: e.target.value })} /></div>
                    <div className="field full"><label>Description</label><input value={statusForm.description} onChange={(e) => setStatusForm({ ...statusForm, description: e.target.value })} /></div>
                    <div className="field full"><label>Delay reason (if delayed)</label><input value={statusForm.delayReason} onChange={(e) => setStatusForm({ ...statusForm, delayReason: e.target.value })} /></div>
                  </div>
                  <div className="row right">
                    <button className="btn btn-primary btn-sm" type="submit" disabled={busy}>Update status</button>
                  </div>
                </form>

                <div className="divider" />
                <form className="form" onSubmit={addEvent}>
                  <h3 className="card-title">Add tracking event</h3>
                  <div className="form-grid">
                    <div className="field"><label>Event type</label><input value={eventForm.eventType} onChange={(e) => setEventForm({ ...eventForm, eventType: e.target.value })} required /></div>
                    <div className="field"><label>Location</label><input value={eventForm.location} onChange={(e) => setEventForm({ ...eventForm, location: e.target.value })} /></div>
                    <div className="field full"><label>Description</label><input value={eventForm.description} onChange={(e) => setEventForm({ ...eventForm, description: e.target.value })} /></div>
                  </div>
                  <div className="row right">
                    <button className="btn btn-secondary btn-sm" type="submit" disabled={busy}>Add event</button>
                  </div>
                </form>
              </>
            )}
          </div>
        )}
      </Modal>
    </div>
  );
}
