import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { api, errorMessage } from '../api/client';
import { PO_STATUSES, SUPPLIER_STATUSES, label } from '../api/constants';
import type {
  PageResponse,
  PurchaseOrder,
  RawMaterial,
  Supplier,
  SupplierPerformance,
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

type Tab = 'suppliers' | 'materials' | 'orders';

export default function SuppliersPage() {
  const { hasRole } = useAuth();
  const canWrite = hasRole('PLATFORM_ADMIN', 'ORG_ADMIN', 'SUPPLY_CHAIN_OPERATOR');
  const [tab, setTab] = useState<Tab>('suppliers');
  const [suppliers, setSuppliers] = useState<Supplier[]>([]);
  const [materials, setMaterials] = useState<RawMaterial[]>([]);
  const [orders, setOrders] = useState<PurchaseOrder[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [modalError, setModalError] = useState<string | null>(null);

  const [supplierOpen, setSupplierOpen] = useState(false);
  const [supplierForm, setSupplierForm] = useState({
    name: '',
    contactEmail: '',
    contactPhone: '',
    materialCategory: '',
    address: '',
  });

  const [materialOpen, setMaterialOpen] = useState(false);
  const [materialForm, setMaterialForm] = useState({
    code: '',
    name: '',
    description: '',
    originCountry: '',
    originRegion: '',
    supplierId: '',
    unit: '',
    hazardClass: '',
  });

  const [orderOpen, setOrderOpen] = useState(false);
  const [orderForm, setOrderForm] = useState({
    poNumber: '',
    supplierId: '',
    materialId: '',
    orderDate: '',
    expectedDate: '',
    totalAmount: '',
    currency: 'USD',
    quantity: '',
    notes: '',
  });

  const [performance, setPerformance] = useState<SupplierPerformance | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [supplierRes, materialRes, orderRes] = await Promise.all([
        api.get<PageResponse<Supplier>>('/suppliers', { params: { size: 100 } }),
        api.get<RawMaterial[]>('/raw-materials'),
        api.get<PurchaseOrder[]>('/purchase-orders'),
      ]);
      setSuppliers(supplierRes.data.content);
      setMaterials(materialRes.data);
      setOrders(orderRes.data);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const submitSupplier = async (event: FormEvent) => {
    event.preventDefault();
    setBusy(true);
    setModalError(null);
    try {
      await api.post('/suppliers', {
        name: supplierForm.name.trim(),
        contactEmail: supplierForm.contactEmail || undefined,
        contactPhone: supplierForm.contactPhone || undefined,
        materialCategory: supplierForm.materialCategory || undefined,
        address: supplierForm.address || undefined,
      });
      setSupplierOpen(false);
      setSupplierForm({ name: '', contactEmail: '', contactPhone: '', materialCategory: '', address: '' });
      setNotice('Supplier created');
      await load();
    } catch (err) {
      setModalError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const verifySupplier = async (supplier: Supplier) => {
    setNotice(null);
    setError(null);
    try {
      await api.post(`/suppliers/${supplier.id}/verify`);
      setNotice(`${supplier.name} verified`);
      await load();
    } catch (err) {
      setError(errorMessage(err));
    }
  };

  const showPerformance = async (supplier: Supplier) => {
    setModalError(null);
    try {
      const response = await api.get<SupplierPerformance>(`/suppliers/${supplier.id}/performance`);
      setPerformance(response.data);
    } catch (err) {
      setError(errorMessage(err));
    }
  };

  const submitMaterial = async (event: FormEvent) => {
    event.preventDefault();
    setBusy(true);
    setModalError(null);
    try {
      await api.post('/raw-materials', {
        code: materialForm.code || undefined,
        name: materialForm.name.trim(),
        description: materialForm.description || undefined,
        originCountry: materialForm.originCountry || undefined,
        originRegion: materialForm.originRegion || undefined,
        supplierId: materialForm.supplierId ? Number(materialForm.supplierId) : undefined,
        unit: materialForm.unit || undefined,
        hazardClass: materialForm.hazardClass || undefined,
      });
      setMaterialOpen(false);
      setMaterialForm({ code: '', name: '', description: '', originCountry: '', originRegion: '', supplierId: '', unit: '', hazardClass: '' });
      setNotice('Raw material created');
      await load();
    } catch (err) {
      setModalError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const submitOrder = async (event: FormEvent) => {
    event.preventDefault();
    setBusy(true);
    setModalError(null);
    try {
      await api.post('/purchase-orders', {
        poNumber: orderForm.poNumber || undefined,
        supplierId: orderForm.supplierId ? Number(orderForm.supplierId) : undefined,
        materialId: orderForm.materialId ? Number(orderForm.materialId) : undefined,
        orderDate: orderForm.orderDate || undefined,
        expectedDate: orderForm.expectedDate || undefined,
        totalAmount: orderForm.totalAmount ? Number(orderForm.totalAmount) : undefined,
        currency: orderForm.currency || undefined,
        quantity: orderForm.quantity ? Number(orderForm.quantity) : undefined,
        notes: orderForm.notes || undefined,
      });
      setOrderOpen(false);
      setOrderForm({ poNumber: '', supplierId: '', materialId: '', orderDate: '', expectedDate: '', totalAmount: '', currency: 'USD', quantity: '', notes: '' });
      setNotice('Purchase order created');
      await load();
    } catch (err) {
      setModalError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const updateOrderStatus = async (order: PurchaseOrder, status: string) => {
    setNotice(null);
    setError(null);
    try {
      await api.patch(`/purchase-orders/${encodeURIComponent(order.poNumber)}/status`, { status });
      setNotice(`Purchase order ${order.poNumber} updated`);
      await load();
    } catch (err) {
      setError(errorMessage(err));
    }
  };

  return (
    <div>
      <PageHeader
        title="Suppliers & procurement"
        subtitle="Supplier registry, raw materials and purchase order lifecycle."
        actions={
          canWrite ? (
            <>
              {tab === 'suppliers' && <button className="btn btn-primary" onClick={() => setSupplierOpen(true)}>Add supplier</button>}
              {tab === 'materials' && <button className="btn btn-primary" onClick={() => setMaterialOpen(true)}>Add material</button>}
              {tab === 'orders' && <button className="btn btn-primary" onClick={() => setOrderOpen(true)}>Create order</button>}
            </>
          ) : undefined
        }
      />

      {notice && <Alert tone="success">{notice}</Alert>}
      {error && <Alert>{error}</Alert>}

      <div className="card">
        <div className="toolbar" style={{ marginBottom: 0 }}>
          <div className="filters">
            {([
              ['suppliers', `Suppliers (${suppliers.length})`],
              ['materials', `Raw materials (${materials.length})`],
              ['orders', `Purchase orders (${orders.length})`],
            ] as Array<[Tab, string]>).map(([key, text]) => (
              <button key={key} className={`btn btn-sm ${tab === key ? 'btn-primary' : 'btn-ghost'}`} onClick={() => setTab(key)}>
                {text}
              </button>
            ))}
          </div>
        </div>
        <div className="divider" />

        {loading ? <Loading label="Loading procurement data…" /> : (
          <>
            {tab === 'suppliers' && (
              suppliers.length === 0 ? <EmptyState title="No suppliers" message="Add a supplier to begin procurement." /> : (
                <div className="table-wrap">
                  <table className="table">
                    <thead><tr><th>Supplier</th><th>Category</th><th>Contact</th><th>Rating</th><th>On-time</th><th>Status</th><th /></tr></thead>
                    <tbody>
                      {suppliers.map((supplier) => (
                        <tr key={supplier.id}>
                          <td className="strong">{supplier.name}</td>
                          <td className="muted small">{supplier.materialCategory ?? '—'}</td>
                          <td className="muted small">{supplier.contactEmail ?? supplier.contactPhone ?? '—'}</td>
                          <td>{supplier.rating ?? '—'}</td>
                          <td>{supplier.onTimeDeliveryRate ? `${supplier.onTimeDeliveryRate}%` : '—'}</td>
                          <td><Badge value={supplier.status} /></td>
                          <td className="actions">
                            <button className="btn btn-ghost btn-sm" onClick={() => void showPerformance(supplier)}>Performance</button>
                            {canWrite && supplier.status !== 'VERIFIED' && (
                              <button className="btn btn-secondary btn-sm" onClick={() => void verifySupplier(supplier)}>Verify</button>
                            )}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )
            )}

            {tab === 'materials' && (
              materials.length === 0 ? <EmptyState title="No raw materials" message="Add a raw material to link procurement to supply chain events." /> : (
                <div className="table-wrap">
                  <table className="table">
                    <thead><tr><th>Code</th><th>Material</th><th>Supplier</th><th>Origin</th><th>Unit</th><th>Hazard class</th></tr></thead>
                    <tbody>
                      {materials.map((material) => (
                        <tr key={material.id}>
                          <td className="mono">{material.code}</td>
                          <td className="strong">{material.name}</td>
                          <td>{material.supplierName ?? '—'}</td>
                          <td className="muted small">{[material.originRegion, material.originCountry].filter(Boolean).join(', ') || '—'}</td>
                          <td>{material.unit ?? '—'}</td>
                          <td>{material.hazardClass ?? '—'}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )
            )}

            {tab === 'orders' && (
              orders.length === 0 ? <EmptyState title="No purchase orders" message="Create a purchase order to track material procurement." /> : (
                <div className="table-wrap">
                  <table className="table">
                    <thead><tr><th>PO number</th><th>Supplier</th><th>Material</th><th>Quantity</th><th>Amount</th><th>Expected</th><th>Status</th><th /></tr></thead>
                    <tbody>
                      {orders.map((order) => (
                        <tr key={order.id}>
                          <td className="mono strong">{order.poNumber}</td>
                          <td>{order.supplierName ?? '—'}</td>
                          <td>{order.materialName ?? '—'}</td>
                          <td>{order.quantity ?? '—'}</td>
                          <td>{order.totalAmount != null ? `${order.totalAmount} ${order.currency ?? ''}` : '—'}</td>
                          <td className="muted small">{formatDay(order.expectedDate)}</td>
                          <td><Badge value={order.status} /></td>
                          <td className="actions">
                            {canWrite && (
                              <select
                                value={order.status}
                                onChange={(event) => void updateOrderStatus(order, event.target.value)}
                              >
                                {PO_STATUSES.map((entry) => <option key={entry} value={entry}>{label(entry)}</option>)}
                              </select>
                            )}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )
            )}
          </>
        )}
      </div>

      <Modal open={supplierOpen} title="Add supplier" onClose={() => setSupplierOpen(false)}
        footer={<><button className="btn btn-ghost" onClick={() => setSupplierOpen(false)}>Cancel</button><button className="btn btn-primary" form="supplier-form" type="submit" disabled={busy}>{busy ? 'Saving…' : 'Create supplier'}</button></>}>
        {modalError && <Alert>{modalError}</Alert>}
        <form id="supplier-form" className="form" onSubmit={submitSupplier}>
          <div className="form-grid">
            <div className="field full"><label>Supplier name</label><input required value={supplierForm.name} onChange={(e) => setSupplierForm({ ...supplierForm, name: e.target.value })} /></div>
            <div className="field"><label>Contact email</label><input type="email" value={supplierForm.contactEmail} onChange={(e) => setSupplierForm({ ...supplierForm, contactEmail: e.target.value })} /></div>
            <div className="field"><label>Contact phone</label><input value={supplierForm.contactPhone} onChange={(e) => setSupplierForm({ ...supplierForm, contactPhone: e.target.value })} /></div>
            <div className="field"><label>Material category</label><input value={supplierForm.materialCategory} onChange={(e) => setSupplierForm({ ...supplierForm, materialCategory: e.target.value })} /></div>
            <div className="field"><label>Address</label><input value={supplierForm.address} onChange={(e) => setSupplierForm({ ...supplierForm, address: e.target.value })} /></div>
          </div>
        </form>
      </Modal>

      <Modal open={materialOpen} title="Add raw material" onClose={() => setMaterialOpen(false)}
        footer={<><button className="btn btn-ghost" onClick={() => setMaterialOpen(false)}>Cancel</button><button className="btn btn-primary" form="material-form" type="submit" disabled={busy}>{busy ? 'Saving…' : 'Create material'}</button></>}>
        {modalError && <Alert>{modalError}</Alert>}
        <form id="material-form" className="form" onSubmit={submitMaterial}>
          <div className="form-grid">
            <div className="field"><label>Code (optional)</label><input value={materialForm.code} onChange={(e) => setMaterialForm({ ...materialForm, code: e.target.value })} /></div>
            <div className="field"><label>Name</label><input required value={materialForm.name} onChange={(e) => setMaterialForm({ ...materialForm, name: e.target.value })} /></div>
            <div className="field">
              <label>Supplier</label>
              <select value={materialForm.supplierId} onChange={(e) => setMaterialForm({ ...materialForm, supplierId: e.target.value })}>
                <option value="">No supplier</option>
                {suppliers.map((supplier) => <option key={supplier.id} value={supplier.id}>{supplier.name}</option>)}
              </select>
            </div>
            <div className="field"><label>Unit</label><input value={materialForm.unit} onChange={(e) => setMaterialForm({ ...materialForm, unit: e.target.value })} /></div>
            <div className="field"><label>Origin country</label><input value={materialForm.originCountry} onChange={(e) => setMaterialForm({ ...materialForm, originCountry: e.target.value })} /></div>
            <div className="field"><label>Origin region</label><input value={materialForm.originRegion} onChange={(e) => setMaterialForm({ ...materialForm, originRegion: e.target.value })} /></div>
            <div className="field"><label>Hazard class</label><input value={materialForm.hazardClass} onChange={(e) => setMaterialForm({ ...materialForm, hazardClass: e.target.value })} /></div>
            <div className="field full"><label>Description</label><textarea value={materialForm.description} onChange={(e) => setMaterialForm({ ...materialForm, description: e.target.value })} /></div>
          </div>
        </form>
      </Modal>

      <Modal open={orderOpen} title="Create purchase order" onClose={() => setOrderOpen(false)}
        footer={<><button className="btn btn-ghost" onClick={() => setOrderOpen(false)}>Cancel</button><button className="btn btn-primary" form="order-form" type="submit" disabled={busy}>{busy ? 'Saving…' : 'Create order'}</button></>}>
        {modalError && <Alert>{modalError}</Alert>}
        <form id="order-form" className="form" onSubmit={submitOrder}>
          <div className="form-grid">
            <div className="field"><label>PO number (optional)</label><input value={orderForm.poNumber} onChange={(e) => setOrderForm({ ...orderForm, poNumber: e.target.value })} /></div>
            <div className="field">
              <label>Supplier</label>
              <select value={orderForm.supplierId} onChange={(e) => setOrderForm({ ...orderForm, supplierId: e.target.value })}>
                <option value="">No supplier</option>
                {suppliers.map((supplier) => <option key={supplier.id} value={supplier.id}>{supplier.name}</option>)}
              </select>
            </div>
            <div className="field">
              <label>Material</label>
              <select value={orderForm.materialId} onChange={(e) => setOrderForm({ ...orderForm, materialId: e.target.value })}>
                <option value="">No material</option>
                {materials.map((material) => <option key={material.id} value={material.id}>{material.name}</option>)}
              </select>
            </div>
            <div className="field"><label>Quantity</label><input type="number" value={orderForm.quantity} onChange={(e) => setOrderForm({ ...orderForm, quantity: e.target.value })} /></div>
            <div className="field"><label>Order date</label><input type="date" value={orderForm.orderDate} onChange={(e) => setOrderForm({ ...orderForm, orderDate: e.target.value })} /></div>
            <div className="field"><label>Expected date</label><input type="date" value={orderForm.expectedDate} onChange={(e) => setOrderForm({ ...orderForm, expectedDate: e.target.value })} /></div>
            <div className="field"><label>Total amount</label><input type="number" value={orderForm.totalAmount} onChange={(e) => setOrderForm({ ...orderForm, totalAmount: e.target.value })} /></div>
            <div className="field"><label>Currency</label><input value={orderForm.currency} onChange={(e) => setOrderForm({ ...orderForm, currency: e.target.value })} /></div>
            <div className="field full"><label>Notes</label><textarea value={orderForm.notes} onChange={(e) => setOrderForm({ ...orderForm, notes: e.target.value })} /></div>
          </div>
        </form>
      </Modal>

      <Modal open={Boolean(performance)} title="Supplier performance" onClose={() => setPerformance(null)}>
        {performance && (
          <KeyValue
            items={[
              ['Supplier', performance.supplierName],
              ['Status', <Badge value={performance.status} />],
              ['Total orders', performance.totalOrders],
              ['Received orders', performance.receivedOrders],
              ['On-time orders', performance.onTimeOrders],
              ['On-time delivery rate', `${performance.onTimeDeliveryRate.toFixed(1)}%`],
            ]}
          />
        )}
      </Modal>

      <p className="page-note mt-md">
        Demo statuses: {SUPPLIER_STATUSES.map(label).join(' · ')} · Verified {formatDate(new Date().toISOString())}
      </p>
    </div>
  );
}
