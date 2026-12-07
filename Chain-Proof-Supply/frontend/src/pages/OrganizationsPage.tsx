import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { api, errorMessage } from '../api/client';
import { ORG_TYPES, label } from '../api/constants';
import type { Organization, PageResponse } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import {
  Alert,
  Badge,
  EmptyState,
  Loading,
  Modal,
  PageHeader,
  formatDate,
} from '../components/ui';

const emptyForm = {
  name: '',
  legalName: '',
  type: 'MANUFACTURER',
  registrationNumber: '',
  taxId: '',
  email: '',
  phone: '',
  addressLine: '',
  city: '',
  country: '',
  website: '',
  contactPerson: '',
  description: '',
};

export default function OrganizationsPage() {
  const { hasRole, user } = useAuth();
  const isAdmin = hasRole('PLATFORM_ADMIN');
  const canManageOwn = hasRole('PLATFORM_ADMIN', 'ORG_ADMIN');
  const [data, setData] = useState<PageResponse<Organization> | null>(null);
  const [status, setStatus] = useState('');
  const [type, setType] = useState('');
  const [search, setSearch] = useState('');
  const [query, setQuery] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [modalError, setModalError] = useState<string | null>(null);

  const [createOpen, setCreateOpen] = useState(false);
  const [form, setForm] = useState(emptyForm);
  const [verifyOrg, setVerifyOrg] = useState<Organization | null>(null);
  const [verifyForm, setVerifyForm] = useState({ documentsReference: '', notes: '' });

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const response = await api.get<PageResponse<Organization>>('/organizations', {
        params: {
          page,
          size: 20,
          status: status || undefined,
          type: type || undefined,
          q: query || undefined,
        },
      });
      setData(response.data);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [page, status, type, query]);

  useEffect(() => {
    void load();
  }, [load]);

  const update = (key: keyof typeof form, value: string) =>
    setForm((current) => ({ ...current, [key]: value }));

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
      await api.post('/organizations', {
        ...form,
        name: form.name.trim(),
      });
      setCreateOpen(false);
      setForm(emptyForm);
      await load();
    } catch (err) {
      setModalError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const submitVerification = async (event: FormEvent) => {
    event.preventDefault();
    if (!verifyOrg) return;
    setBusy(true);
    setModalError(null);
    try {
      await api.post(`/organizations/${verifyOrg.id}/verifications`, {
        documentsReference: verifyForm.documentsReference || undefined,
        notes: verifyForm.notes || undefined,
      });
      setVerifyOrg(null);
      setVerifyForm({ documentsReference: '', notes: '' });
      await load();
    } catch (err) {
      setModalError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const changeStatus = async (org: Organization, action: 'suspend' | 'reactivate') => {
    setError(null);
    try {
      await api.post(`/organizations/${org.id}/${action}`);
      await load();
    } catch (err) {
      setError(errorMessage(err));
    }
  };

  return (
    <div>
      <PageHeader
        title="Organizations"
        subtitle="Supply chain participants and their platform verification status."
        actions={
          isAdmin ? (
            <button className="btn btn-primary" onClick={() => setCreateOpen(true)}>
              Add organization
            </button>
          ) : undefined
        }
      />

      <div className="toolbar">
        <form className="filters" onSubmit={submitSearch}>
          <input
            className="search-input"
            placeholder="Search organizations"
            value={search}
            onChange={(event) => setSearch(event.target.value)}
          />
          <button className="btn btn-secondary btn-sm" type="submit">Search</button>
          <select value={status} onChange={(event) => { setPage(0); setStatus(event.target.value); }}>
            <option value="">All statuses</option>
            {['PENDING', 'VERIFIED', 'REJECTED', 'SUSPENDED'].map((entry) => (
              <option key={entry} value={entry}>{label(entry)}</option>
            ))}
          </select>
          <select value={type} onChange={(event) => { setPage(0); setType(event.target.value); }}>
            <option value="">All types</option>
            {ORG_TYPES.map((entry) => (
              <option key={entry} value={entry}>{label(entry)}</option>
            ))}
          </select>
        </form>
        <span className="page-note">{data ? `${data.totalElements} organizations` : ''}</span>
      </div>

      {error && <Alert>{error}</Alert>}
      {loading && !data && <Loading label="Loading organizations…" />}

      {data && data.content.length === 0 && (
        <div className="card">
          <EmptyState title="No organizations found" message="Adjust the filters or add a new organization." />
        </div>
      )}

      {data && data.content.length > 0 && (
        <div className="card">
          <div className="table-wrap">
            <table className="table">
              <thead>
                <tr>
                  <th>Organization</th>
                  <th>Type</th>
                  <th>Location</th>
                  <th>Contact</th>
                  <th>Status</th>
                  <th>Verified</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {data.content.map((org) => {
                  const own = user?.organizationId === org.id;
                  return (
                    <tr key={org.id}>
                      <td>
                        <span className="strong">{org.name}</span>
                        <div className="muted small mono">{org.registrationNumber ?? `ORG-${org.id}`}</div>
                      </td>
                      <td>{label(org.type)}</td>
                      <td className="muted small">
                        {[org.city, org.country].filter(Boolean).join(', ') || '—'}
                      </td>
                      <td className="muted small">
                        {org.contactPerson ?? org.email ?? '—'}
                      </td>
                      <td><Badge value={org.status} /></td>
                      <td className="muted small">{formatDate(org.verifiedAt)}</td>
                      <td className="actions">
                        {canManageOwn && own && org.status !== 'VERIFIED' && (
                          <button
                            className="btn btn-ghost btn-sm"
                            onClick={() => { setVerifyOrg(org); setModalError(null); }}
                          >
                            Request verification
                          </button>
                        )}
                        {isAdmin && org.status !== 'SUSPENDED' && (
                          <button className="btn btn-danger btn-sm" onClick={() => void changeStatus(org, 'suspend')}>
                            Suspend
                          </button>
                        )}
                        {isAdmin && org.status === 'SUSPENDED' && (
                          <button className="btn btn-secondary btn-sm" onClick={() => void changeStatus(org, 'reactivate')}>
                            Reactivate
                          </button>
                        )}
                      </td>
                    </tr>
                  );
                })}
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
        title="Add organization"
        onClose={() => setCreateOpen(false)}
        footer={
          <>
            <button className="btn btn-ghost" onClick={() => setCreateOpen(false)}>Cancel</button>
            <button className="btn btn-primary" form="org-form" type="submit" disabled={busy}>
              {busy ? 'Saving…' : 'Create organization'}
            </button>
          </>
        }
      >
        {modalError && <Alert>{modalError}</Alert>}
        <form id="org-form" className="form" onSubmit={submitCreate}>
          <div className="form-grid">
            <div className="field"><label>Name</label><input required value={form.name} onChange={(e) => update('name', e.target.value)} /></div>
            <div className="field"><label>Legal name</label><input value={form.legalName} onChange={(e) => update('legalName', e.target.value)} /></div>
            <div className="field">
              <label>Type</label>
              <select value={form.type} onChange={(e) => update('type', e.target.value)}>
                {ORG_TYPES.map((entry) => <option key={entry} value={entry}>{label(entry)}</option>)}
              </select>
            </div>
            <div className="field"><label>Registration number</label><input value={form.registrationNumber} onChange={(e) => update('registrationNumber', e.target.value)} /></div>
            <div className="field"><label>Tax ID</label><input value={form.taxId} onChange={(e) => update('taxId', e.target.value)} /></div>
            <div className="field"><label>Email</label><input type="email" value={form.email} onChange={(e) => update('email', e.target.value)} /></div>
            <div className="field"><label>Phone</label><input value={form.phone} onChange={(e) => update('phone', e.target.value)} /></div>
            <div className="field"><label>Contact person</label><input value={form.contactPerson} onChange={(e) => update('contactPerson', e.target.value)} /></div>
            <div className="field"><label>City</label><input value={form.city} onChange={(e) => update('city', e.target.value)} /></div>
            <div className="field"><label>Country</label><input value={form.country} onChange={(e) => update('country', e.target.value)} /></div>
            <div className="field full"><label>Address</label><input value={form.addressLine} onChange={(e) => update('addressLine', e.target.value)} /></div>
            <div className="field full"><label>Description</label><textarea value={form.description} onChange={(e) => update('description', e.target.value)} /></div>
          </div>
        </form>
      </Modal>

      <Modal
        open={Boolean(verifyOrg)}
        title={`Request verification · ${verifyOrg?.name ?? ''}`}
        onClose={() => setVerifyOrg(null)}
        footer={
          <>
            <button className="btn btn-ghost" onClick={() => setVerifyOrg(null)}>Cancel</button>
            <button className="btn btn-primary" form="verify-form" type="submit" disabled={busy}>
              {busy ? 'Submitting…' : 'Submit verification'}
            </button>
          </>
        }
      >
        {modalError && <Alert>{modalError}</Alert>}
        <form id="verify-form" className="form" onSubmit={submitVerification}>
          <div className="field">
            <label>Documents reference</label>
            <input value={verifyForm.documentsReference} onChange={(e) => setVerifyForm({ ...verifyForm, documentsReference: e.target.value })} placeholder="e.g. DOC-2026-0001" />
          </div>
          <div className="field">
            <label>Notes</label>
            <textarea value={verifyForm.notes} onChange={(e) => setVerifyForm({ ...verifyForm, notes: e.target.value })} />
          </div>
          <p className="small muted">A platform administrator will review the request. Verified organizations can create products and record supply chain events.</p>
        </form>
      </Modal>
    </div>
  );
}
