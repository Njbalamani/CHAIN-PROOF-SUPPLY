import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { api, errorMessage } from '../api/client';
import type { AuditLog, PageResponse } from '../api/types';
import {
  Alert,
  EmptyState,
  KeyValue,
  Loading,
  Modal,
  PageHeader,
  formatDate,
} from '../components/ui';

export default function AuditPage() {
  const [data, setData] = useState<PageResponse<AuditLog> | null>(null);
  const [search, setSearch] = useState('');
  const [query, setQuery] = useState('');
  const [from, setFrom] = useState('');
  const [to, setTo] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [selected, setSelected] = useState<AuditLog | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const response = await api.get<PageResponse<AuditLog>>('/audit-logs', {
        params: {
          page,
          size: 50,
          q: query || undefined,
          from: from ? new Date(from).toISOString() : undefined,
          to: to ? new Date(to).toISOString() : undefined,
        },
      });
      setData(response.data);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [page, query, from, to]);

  useEffect(() => {
    void load();
  }, [load]);

  const submitSearch = (event: FormEvent) => {
    event.preventDefault();
    setPage(0);
    setQuery(search.trim());
  };

  return (
    <div>
      <PageHeader
        title="Audit logs"
        subtitle="Security-relevant actions across the platform, scoped by organization."
      />

      <div className="toolbar">
        <form className="filters" onSubmit={submitSearch}>
          <input className="search-input" placeholder="Search action, entity or actor" value={search} onChange={(e) => setSearch(e.target.value)} />
          <label className="muted small">From</label>
          <input type="datetime-local" value={from} onChange={(e) => { setPage(0); setFrom(e.target.value); }} />
          <label className="muted small">To</label>
          <input type="datetime-local" value={to} onChange={(e) => { setPage(0); setTo(e.target.value); }} />
          <button className="btn btn-secondary btn-sm" type="submit">Search</button>
        </form>
        <span className="page-note">{data ? `${data.totalElements} entries` : ''}</span>
      </div>

      {error && <Alert>{error}</Alert>}
      {loading && !data && <Loading label="Loading audit trail…" />}

      {data && data.content.length === 0 && (
        <div className="card"><EmptyState title="No audit entries" message="No events match the selected filters." /></div>
      )}

      {data && data.content.length > 0 && (
        <div className="card">
          <div className="table-wrap">
            <table className="table">
              <thead><tr><th>When</th><th>Action</th><th>Entity</th><th>Actor</th><th>Description</th><th>IP</th><th /></tr></thead>
              <tbody>
                {data.content.map((log) => (
                  <tr key={log.id}>
                    <td className="muted small">{formatDate(log.occurredAt)}</td>
                    <td className="mono">{log.action}</td>
                    <td className="muted small">{log.entityType ?? '—'}{log.entityId ? ` · ${log.entityId}` : ''}</td>
                    <td className="muted small">{log.actorEmail ?? '—'}</td>
                    <td className="muted small" style={{ maxWidth: 320 }}>{log.description ?? '—'}</td>
                    <td className="muted small mono">{log.ipAddress ?? '—'}</td>
                    <td className="actions">
                      <button className="btn btn-ghost btn-sm" onClick={() => setSelected(log)}>Details</button>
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

      <Modal open={Boolean(selected)} title="Audit entry" onClose={() => setSelected(null)}>
        {selected && (
          <div className="stack">
            <KeyValue
              items={[
                ['Action', <span className="mono">{selected.action}</span>],
                ['Occurred', formatDate(selected.occurredAt)],
                ['Actor', selected.actorEmail ?? '—'],
                ['Actor ID', selected.actorId ?? '—'],
                ['Organization', selected.organizationId ?? '—'],
                ['Entity', `${selected.entityType ?? '—'}${selected.entityId ? ` · ${selected.entityId}` : ''}`],
                ['IP address', selected.ipAddress ?? '—'],
                ['User agent', selected.userAgent ?? '—'],
              ]}
            />
            <div className="divider" />
            <h3 className="card-title" style={{ marginBottom: 6 }}>Description</h3>
            <p className="muted">{selected.description ?? '—'}</p>
            {selected.metadata && (
              <>
                <div className="divider" />
                <h3 className="card-title" style={{ marginBottom: 6 }}>Metadata</h3>
                <pre className="code" style={{ whiteSpace: 'pre-wrap', wordBreak: 'break-all', margin: 0 }}>{selected.metadata}</pre>
              </>
            )}
          </div>
        )}
      </Modal>
    </div>
  );
}
