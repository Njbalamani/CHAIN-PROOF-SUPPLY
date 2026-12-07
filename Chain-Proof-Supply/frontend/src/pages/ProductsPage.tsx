import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { api, errorMessage } from '../api/client';
import { PRODUCT_STATUSES, label } from '../api/constants';
import type { Category, PageResponse, Product } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import {
  Alert,
  Badge,
  EmptyState,
  Loading,
  Modal,
  PageHeader,
  formatDate,
  labelFromStage,
} from '../components/ui';

const emptyForm = {
  name: '',
  sku: '',
  categoryId: '',
  description: '',
  unitOfMeasure: 'UNIT',
  originLocation: '',
  specifications: '',
  expirationApplicable: false,
  defaultShelfLifeDays: '',
};

export default function ProductsPage() {
  const { hasRole, user } = useAuth();
  const canWrite = hasRole('PLATFORM_ADMIN', 'ORG_ADMIN', 'SUPPLY_CHAIN_OPERATOR');
  const [data, setData] = useState<PageResponse<Product> | null>(null);
  const [categories, setCategories] = useState<Category[]>([]);
  const [status, setStatus] = useState('');
  const [search, setSearch] = useState('');
  const [query, setQuery] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [modalOpen, setModalOpen] = useState(false);
  const [form, setForm] = useState(emptyForm);
  const [saving, setSaving] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const response = await api.get<PageResponse<Product>>('/products', {
        params: {
          page,
          size: 20,
          status: status || undefined,
          q: query || undefined,
        },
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
    api
      .get<Category[]>('/categories')
      .then((response) => setCategories(response.data))
      .catch(() => setCategories([]));
  }, []);

  const update = (key: keyof typeof form, value: string | boolean) =>
    setForm((current) => ({ ...current, [key]: value }));

  const submitSearch = (event: FormEvent) => {
    event.preventDefault();
    setPage(0);
    setQuery(search.trim());
  };

  const submitCreate = async (event: FormEvent) => {
    event.preventDefault();
    setSaving(true);
    setFormError(null);
    try {
      await api.post('/products', {
        name: form.name.trim(),
        sku: form.sku.trim() || undefined,
        categoryId: form.categoryId ? Number(form.categoryId) : undefined,
        description: form.description || undefined,
        unitOfMeasure: form.unitOfMeasure || undefined,
        originLocation: form.originLocation || undefined,
        specifications: form.specifications || undefined,
        expirationApplicable: form.expirationApplicable,
        defaultShelfLifeDays: form.defaultShelfLifeDays
          ? Number(form.defaultShelfLifeDays)
          : undefined,
        manufacturerId: user?.organizationId,
      });
      setModalOpen(false);
      setForm(emptyForm);
      setPage(0);
      await load();
    } catch (err) {
      setFormError(errorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  return (
    <div>
      <PageHeader
        title="Products"
        subtitle="Registered products, their current lifecycle stage and custody."
        actions={
          canWrite ? (
            <button className="btn btn-primary" onClick={() => setModalOpen(true)}>
              Register product
            </button>
          ) : undefined
        }
      />

      <div className="toolbar">
        <form className="filters" onSubmit={submitSearch}>
          <input
            className="search-input"
            placeholder="Search by name, SKU or public ID"
            value={search}
            onChange={(event) => setSearch(event.target.value)}
          />
          <button className="btn btn-secondary btn-sm" type="submit">
            Search
          </button>
          <select
            value={status}
            onChange={(event) => {
              setPage(0);
              setStatus(event.target.value);
            }}
          >
            <option value="">All statuses</option>
            {PRODUCT_STATUSES.map((entry) => (
              <option key={entry} value={entry}>
                {label(entry)}
              </option>
            ))}
          </select>
        </form>
        <span className="page-note">
          {data ? `${data.totalElements} product${data.totalElements === 1 ? '' : 's'}` : ''}
        </span>
      </div>

      {error && <Alert>{error}</Alert>}
      {loading && !data && <Loading label="Loading products…" />}

      {data && data.content.length === 0 && (
        <div className="card">
          <EmptyState
            title="No products found"
            message="Register a product to start recording its supply chain journey."
          />
        </div>
      )}

      {data && data.content.length > 0 && (
        <div className="card">
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr>
                  <th>Product</th>
                  <th>Category</th>
                  <th>Manufacturer</th>
                  <th>Stage</th>
                  <th>Custodian</th>
                  <th>Status</th>
                  <th>Registered</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {data.content.map((product) => (
                  <tr key={product.id}>
                    <td>
                      <Link to={`/products/${product.publicId}`} className="strong">
                        {product.name}
                      </Link>
                      <div className="muted small mono">{product.publicId}</div>
                    </td>
                    <td>{product.categoryName ?? '—'}</td>
                    <td>{product.manufacturerName ?? '—'}</td>
                    <td>{product.currentStage ? labelFromStage(product.currentStage) : '—'}</td>
                    <td>{product.currentCustodianName ?? '—'}</td>
                    <td>
                      <Badge value={product.status} />
                    </td>
                    <td className="muted small">{formatDate(product.registeredAt)}</td>
                    <td className="actions">
                      <Link className="btn btn-ghost btn-sm" to={`/products/${product.publicId}`}>
                        View
                      </Link>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          <div className="pagination">
            <button
              className="btn btn-ghost btn-sm"
              disabled={data.first}
              onClick={() => setPage((current) => Math.max(0, current - 1))}
            >
              Previous
            </button>
            <span>
              Page {data.page + 1} of {Math.max(data.totalPages, 1)}
            </span>
            <button
              className="btn btn-ghost btn-sm"
              disabled={data.last}
              onClick={() => setPage((current) => current + 1)}
            >
              Next
            </button>
          </div>
        </div>
      )}

      <Modal
        open={modalOpen}
        title="Register product"
        onClose={() => setModalOpen(false)}
        footer={
          <>
            <button className="btn btn-ghost" onClick={() => setModalOpen(false)}>
              Cancel
            </button>
            <button className="btn btn-primary" form="create-product-form" type="submit" disabled={saving}>
              {saving ? 'Registering…' : 'Register product'}
            </button>
          </>
        }
      >
        {formError && <Alert>{formError}</Alert>}
        <form id="create-product-form" className="form" onSubmit={submitCreate}>
          <div className="form-grid">
            <div className="field">
              <label htmlFor="name">Product name</label>
              <input
                id="name"
                value={form.name}
                onChange={(event) => update('name', event.target.value)}
                required
              />
            </div>
            <div className="field">
              <label htmlFor="sku">SKU</label>
              <input
                id="sku"
                value={form.sku}
                onChange={(event) => update('sku', event.target.value)}
              />
            </div>
            <div className="field">
              <label htmlFor="categoryId">Category</label>
              <select
                id="categoryId"
                value={form.categoryId}
                onChange={(event) => update('categoryId', event.target.value)}
              >
                <option value="">No category</option>
                {categories.map((category) => (
                  <option key={category.id} value={category.id}>
                    {category.name}
                  </option>
                ))}
              </select>
            </div>
            <div className="field">
              <label htmlFor="unitOfMeasure">Unit of measure</label>
              <input
                id="unitOfMeasure"
                value={form.unitOfMeasure}
                onChange={(event) => update('unitOfMeasure', event.target.value)}
              />
            </div>
            <div className="field">
              <label htmlFor="originLocation">Origin location</label>
              <input
                id="originLocation"
                value={form.originLocation}
                onChange={(event) => update('originLocation', event.target.value)}
              />
            </div>
            <div className="field">
              <label htmlFor="defaultShelfLifeDays">Default shelf life (days)</label>
              <input
                id="defaultShelfLifeDays"
                type="number"
                min={1}
                value={form.defaultShelfLifeDays}
                onChange={(event) => update('defaultShelfLifeDays', event.target.value)}
              />
            </div>
            <div className="field full">
              <label htmlFor="description">Description</label>
              <textarea
                id="description"
                value={form.description}
                onChange={(event) => update('description', event.target.value)}
              />
            </div>
            <div className="field full">
              <label htmlFor="specifications">Specifications</label>
              <textarea
                id="specifications"
                value={form.specifications}
                onChange={(event) => update('specifications', event.target.value)}
              />
            </div>
          </div>
          <label className="checkbox">
            <input
              type="checkbox"
              checked={form.expirationApplicable}
              onChange={(event) => update('expirationApplicable', event.target.checked)}
            />
            Expiration applies to this product
          </label>
        </form>
      </Modal>
    </div>
  );
}
