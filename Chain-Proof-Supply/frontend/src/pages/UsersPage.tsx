import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { api, errorMessage } from '../api/client';
import { ROLE_NAMES, label } from '../api/constants';
import type { Organization, PageResponse, User } from '../api/types';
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

const USER_STATUSES = ['ACTIVE', 'DISABLED', 'LOCKED'];

export default function UsersPage() {
  const { user, hasRole } = useAuth();
  const isAdmin = hasRole('PLATFORM_ADMIN');
  const availableRoles = isAdmin ? ROLE_NAMES : ROLE_NAMES.filter((role) => role !== 'PLATFORM_ADMIN');

  const [data, setData] = useState<PageResponse<User> | null>(null);
  const [organizations, setOrganizations] = useState<Organization[]>([]);
  const [search, setSearch] = useState('');
  const [query, setQuery] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [modalError, setModalError] = useState<string | null>(null);

  const [createOpen, setCreateOpen] = useState(false);
  const [createForm, setCreateForm] = useState({
    email: '',
    password: '',
    fullName: '',
    phone: '',
    organizationId: user?.organizationId ? String(user.organizationId) : '',
    roles: ['SUPPLY_CHAIN_OPERATOR'] as string[],
  });

  const [editUser, setEditUser] = useState<User | null>(null);
  const [editForm, setEditForm] = useState({ fullName: '', phone: '', status: 'ACTIVE', roles: [] as string[] });

  const [resetUser, setResetUser] = useState<User | null>(null);
  const [newPassword, setNewPassword] = useState('');

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const response = await api.get<PageResponse<User>>('/users', {
        params: { page, size: 20, q: query || undefined },
      });
      setData(response.data);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [page, query]);

  useEffect(() => {
    void load();
  }, [load]);

  useEffect(() => {
    if (!isAdmin) return;
    api.get<PageResponse<Organization>>('/organizations', { params: { size: 200 } })
      .then((response) => setOrganizations(response.data.content))
      .catch(() => setOrganizations([]));
  }, [isAdmin]);

  const submitSearch = (event: FormEvent) => {
    event.preventDefault();
    setPage(0);
    setQuery(search.trim());
  };

  const toggleRole = (roles: string[], role: string): string[] =>
    roles.includes(role) ? roles.filter((entry) => entry !== role) : [...roles, role];

  const submitCreate = async (event: FormEvent) => {
    event.preventDefault();
    setBusy(true);
    setModalError(null);
    try {
      await api.post('/users', {
        email: createForm.email.trim(),
        password: createForm.password,
        fullName: createForm.fullName.trim(),
        phone: createForm.phone || undefined,
        organizationId: createForm.organizationId ? Number(createForm.organizationId) : undefined,
        roles: createForm.roles,
      });
      setCreateOpen(false);
      setCreateForm({
        email: '',
        password: '',
        fullName: '',
        phone: '',
        organizationId: user?.organizationId ? String(user.organizationId) : '',
        roles: ['SUPPLY_CHAIN_OPERATOR'],
      });
      setNotice('User created');
      await load();
    } catch (err) {
      setModalError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const openEdit = (target: User) => {
    setEditUser(target);
    setEditForm({
      fullName: target.fullName,
      phone: target.phone ?? '',
      status: target.status,
      roles: target.roles,
    });
    setModalError(null);
  };

  const submitEdit = async (event: FormEvent) => {
    event.preventDefault();
    if (!editUser) return;
    setBusy(true);
    setModalError(null);
    try {
      await api.put(`/users/${editUser.id}`, {
        fullName: editForm.fullName.trim(),
        phone: editForm.phone || undefined,
        status: editForm.status,
        roles: editForm.roles,
      });
      setEditUser(null);
      setNotice('User updated');
      await load();
    } catch (err) {
      setModalError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const submitReset = async (event: FormEvent) => {
    event.preventDefault();
    if (!resetUser) return;
    setBusy(true);
    setModalError(null);
    try {
      await api.post(`/users/${resetUser.id}/reset-password`, { newPassword });
      setResetUser(null);
      setNewPassword('');
      setNotice('Password reset');
    } catch (err) {
      setModalError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div>
      <PageHeader
        title="Users"
        subtitle={isAdmin ? 'Platform-wide user administration and role assignment.' : 'Users in your organization.'}
        actions={<button className="btn btn-primary" onClick={() => { setCreateOpen(true); setModalError(null); }}>Create user</button>}
      />

      {notice && <Alert tone="success">{notice}</Alert>}
      {error && <Alert>{error}</Alert>}

      <div className="toolbar">
        <form className="filters" onSubmit={submitSearch}>
          <input className="search-input" placeholder="Search by name or email" value={search} onChange={(e) => setSearch(e.target.value)} />
          <button className="btn btn-secondary btn-sm" type="submit">Search</button>
        </form>
        <span className="page-note">{data ? `${data.totalElements} users` : ''}</span>
      </div>

      {loading && !data && <Loading label="Loading users…" />}
      {data && data.content.length === 0 && (
        <div className="card"><EmptyState title="No users found" message="Adjust your search or create a user." /></div>
      )}

      {data && data.content.length > 0 && (
        <div className="card">
          <div className="table-wrap">
            <table className="table">
              <thead><tr><th>User</th><th>Organization</th><th>Roles</th><th>Status</th><th>Last login</th><th /></tr></thead>
              <tbody>
                {data.content.map((entry) => (
                  <tr key={entry.id}>
                    <td>
                      <div className="strong">{entry.fullName}</div>
                      <div className="muted small">{entry.email}</div>
                    </td>
                    <td>{entry.organizationName ?? 'Platform'}</td>
                    <td>
                      <div className="row gap-sm wrap">
                        {entry.roles.map((role) => <span className="pill" key={role}>{label(role)}</span>)}
                      </div>
                    </td>
                    <td><Badge value={entry.status} /></td>
                    <td className="muted small">{formatDate(entry.lastLoginAt)}</td>
                    <td className="actions">
                      <button className="btn btn-ghost btn-sm" onClick={() => openEdit(entry)}>Edit</button>
                      <button className="btn btn-ghost btn-sm" onClick={() => { setResetUser(entry); setNewPassword(''); setModalError(null); }}>Reset password</button>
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

      <Modal open={createOpen} title="Create user" onClose={() => setCreateOpen(false)}
        footer={<><button className="btn btn-ghost" onClick={() => setCreateOpen(false)}>Cancel</button><button className="btn btn-primary" form="create-user-form" type="submit" disabled={busy}>{busy ? 'Saving…' : 'Create user'}</button></>}>
        {modalError && <Alert>{modalError}</Alert>}
        <form id="create-user-form" className="form" onSubmit={submitCreate}>
          <div className="form-grid">
            <div className="field full"><label>Full name</label><input required value={createForm.fullName} onChange={(e) => setCreateForm({ ...createForm, fullName: e.target.value })} /></div>
            <div className="field"><label>Email</label><input type="email" required value={createForm.email} onChange={(e) => setCreateForm({ ...createForm, email: e.target.value })} /></div>
            <div className="field"><label>Password</label><input type="password" minLength={8} required value={createForm.password} onChange={(e) => setCreateForm({ ...createForm, password: e.target.value })} /></div>
            <div className="field"><label>Phone</label><input value={createForm.phone} onChange={(e) => setCreateForm({ ...createForm, phone: e.target.value })} /></div>
            <div className="field">
              <label>Organization</label>
              {isAdmin ? (
                <select value={createForm.organizationId} onChange={(e) => setCreateForm({ ...createForm, organizationId: e.target.value })}>
                  <option value="">Platform (no organization)</option>
                  {organizations.map((org) => <option key={org.id} value={org.id}>{org.name}</option>)}
                </select>
              ) : (
                <input value={user?.organizationName ?? ''} disabled />
              )}
            </div>
            <div className="field full">
              <label>Roles</label>
              <div className="row gap-md wrap">
                {availableRoles.map((role) => (
                  <label className="checkbox" key={role}>
                    <input
                      type="checkbox"
                      checked={createForm.roles.includes(role)}
                      onChange={() => setCreateForm({ ...createForm, roles: toggleRole(createForm.roles, role) })}
                    />
                    {label(role)}
                  </label>
                ))}
              </div>
            </div>
          </div>
        </form>
      </Modal>

      <Modal open={Boolean(editUser)} title={`Edit ${editUser?.fullName ?? 'user'}`} onClose={() => setEditUser(null)}
        footer={<><button className="btn btn-ghost" onClick={() => setEditUser(null)}>Cancel</button><button className="btn btn-primary" form="edit-user-form" type="submit" disabled={busy}>{busy ? 'Saving…' : 'Save changes'}</button></>}>
        {modalError && <Alert>{modalError}</Alert>}
        <form id="edit-user-form" className="form" onSubmit={submitEdit}>
          <div className="form-grid">
            <div className="field"><label>Full name</label><input required value={editForm.fullName} onChange={(e) => setEditForm({ ...editForm, fullName: e.target.value })} /></div>
            <div className="field"><label>Phone</label><input value={editForm.phone} onChange={(e) => setEditForm({ ...editForm, phone: e.target.value })} /></div>
            <div className="field">
              <label>Status</label>
              <select value={editForm.status} onChange={(e) => setEditForm({ ...editForm, status: e.target.value })}>
                {USER_STATUSES.map((entry) => <option key={entry} value={entry}>{label(entry)}</option>)}
              </select>
            </div>
            <div className="field full">
              <label>Roles</label>
              <div className="row gap-md wrap">
                {availableRoles.map((role) => (
                  <label className="checkbox" key={role}>
                    <input
                      type="checkbox"
                      checked={editForm.roles.includes(role)}
                      onChange={() => setEditForm({ ...editForm, roles: toggleRole(editForm.roles, role) })}
                    />
                    {label(role)}
                  </label>
                ))}
              </div>
            </div>
          </div>
        </form>
      </Modal>

      <Modal open={Boolean(resetUser)} title={`Reset password · ${resetUser?.email ?? ''}`} onClose={() => setResetUser(null)}
        footer={<><button className="btn btn-ghost" onClick={() => setResetUser(null)}>Cancel</button><button className="btn btn-primary" form="reset-form" type="submit" disabled={busy}>{busy ? 'Saving…' : 'Reset password'}</button></>}>
        {modalError && <Alert>{modalError}</Alert>}
        <form id="reset-form" className="form" onSubmit={submitReset}>
          <div className="field">
            <label>New password</label>
            <input type="password" minLength={8} required value={newPassword} onChange={(e) => setNewPassword(e.target.value)} />
          </div>
          <p className="small muted">The user will need to sign in again with the new password.</p>
        </form>
      </Modal>
    </div>
  );
}
