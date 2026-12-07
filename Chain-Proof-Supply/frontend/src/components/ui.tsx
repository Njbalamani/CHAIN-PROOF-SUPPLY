import type { ReactNode } from 'react';
import type { NameCount, TimeSeriesPoint } from '../api/types';

const greenStatuses = new Set([
  'ACTIVE', 'VERIFIED', 'AUTHENTIC', 'CONFIRMED', 'DELIVERED', 'RESOLVED',
  'COMPLETED', 'RECEIVED', 'APPROVED', 'LOW', 'VERIFIED_ORGANIZATION',
]);

const amberStatuses = new Set([
  'PENDING', 'SUSPENDED', 'DELAYED', 'ACKNOWLEDGED', 'IN_TRANSIT',
  'SIMULATED', 'MEDIUM', 'PARTIALLY_RECEIVED', 'ACKNOWLEDGED_ORDER', 'DISPATCHED',
]);

const redStatuses = new Set([
  'REJECTED', 'SUSPICIOUS', 'FAILED', 'RECALLED', 'CRITICAL', 'OPEN', 'HIGH',
  'NOT_FOUND', 'LOCKED',
]);

const blueStatuses = new Set([
  'REGISTERED', 'CREATED', 'ISSUED', 'DRAFT', 'IN_PRODUCTION', 'IN_WAREHOUSE',
  'DETECTED', 'INFO',
]);

function badgeClass(value?: string): string {
  if (!value) {
    return 'badge-gray';
  }
  if (greenStatuses.has(value)) return 'badge-green';
  if (amberStatuses.has(value)) return 'badge-amber';
  if (redStatuses.has(value)) return 'badge-red';
  if (blueStatuses.has(value)) return 'badge-blue';
  return 'badge-gray';
}

export function Badge({ value }: { value?: string }) {
  return <span className={`badge ${badgeClass(value)}`}>{value ?? '—'}</span>;
}

export function PageHeader({
  title,
  subtitle,
  actions,
}: {
  title: string;
  subtitle?: string;
  actions?: ReactNode;
}) {
  return (
    <div className="page-header">
      <div>
        <h1>{title}</h1>
        {subtitle && <p className="subtitle">{subtitle}</p>}
      </div>
      {actions && <div className="row gap-sm wrap">{actions}</div>}
    </div>
  );
}

export function EmptyState({
  title,
  message,
  children,
}: {
  title: string;
  message?: string;
  children?: ReactNode;
}) {
  return (
    <div className="empty">
      <div className="empty-mark" aria-hidden="true" />
      <h3>{title}</h3>
      {message && <p className="muted">{message}</p>}
      {children}
    </div>
  );
}

export function Loading({ label = 'Loading…' }: { label?: string }) {
  return (
    <div className="loading">
      <span className="spinner" aria-hidden="true" />
      <span className="muted">{label}</span>
    </div>
  );
}

export function Alert({
  tone = 'error',
  children,
}: {
  tone?: 'error' | 'success' | 'warning' | 'info';
  children: ReactNode;
}) {
  return <div className={`alert alert-${tone}`}>{children}</div>;
}

export function Modal({
  open,
  title,
  onClose,
  children,
  footer,
}: {
  open: boolean;
  title: string;
  onClose: () => void;
  children: ReactNode;
  footer?: ReactNode;
}) {
  if (!open) {
    return null;
  }
  return (
    <div className="modal-backdrop" role="presentation" onMouseDown={onClose}>
      <div className="modal" role="dialog" aria-modal="true" onMouseDown={(e) => e.stopPropagation()}>
        <div className="modal-head">
          <h2>{title}</h2>
          <button type="button" className="icon-btn" onClick={onClose} aria-label="Close">
            ×
          </button>
        </div>
        <div className="modal-body">{children}</div>
        {footer && <div className="modal-foot">{footer}</div>}
      </div>
    </div>
  );
}

export function Stat({
  label,
  value,
  hint,
  tone,
}: {
  label: string;
  value: number | string;
  hint?: string;
  tone?: 'teal' | 'amber' | 'red' | 'blue';
}) {
  return (
    <div className={`stat ${tone ? `stat-${tone}` : ''}`}>
      <span className="stat-label">{label}</span>
      <span className="stat-value">{value}</span>
      {hint && <span className="stat-hint">{hint}</span>}
    </div>
  );
}

export function Bars({ data, emptyLabel = 'No data yet' }: { data?: NameCount[]; emptyLabel?: string }) {
  if (!data || data.length === 0) {
    return <p className="muted small">{emptyLabel}</p>;
  }
  const max = Math.max(...data.map((item) => item.value), 1);
  return (
    <div className="bars">
      {data.slice(0, 8).map((item) => (
        <div className="bar-row" key={item.name}>
          <span className="bar-label" title={item.name}>
            {item.name.replaceAll('_', ' ')}
          </span>
          <div className="bar-track">
            <div className="bar-fill" style={{ width: `${Math.max(4, (item.value / max) * 100)}%` }} />
          </div>
          <span className="bar-value">{item.value}</span>
        </div>
      ))}
    </div>
  );
}

export function Trend({ points }: { points?: TimeSeriesPoint[] }) {
  if (!points || points.length === 0) {
    return <p className="muted small">No movement recorded yet</p>;
  }
  const max = Math.max(...points.map((point) => point.count), 1);
  return (
    <div className="trend">
      {points.map((point) => (
        <div className="trend-col" key={point.date} title={`${point.date}: ${point.count}`}>
          <div
            className="trend-bar"
            style={{ height: `${Math.max(6, (point.count / max) * 100)}%` }}
          />
          <span className="trend-label">{point.date.slice(5)}</span>
        </div>
      ))}
    </div>
  );
}

export function formatDate(value?: string): string {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) {
    return value;
  }
  return date.toLocaleString(undefined, {
    year: 'numeric',
    month: 'short',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
  });
}

export function formatDay(value?: string): string {
  if (!value) {
    return '—';
  }
  const date = new Date(value);
  if (Number.isNaN(date.getTime())) {
    return value;
  }
  return date.toLocaleDateString(undefined, { year: 'numeric', month: 'short', day: '2-digit' });
}

export function labelFromStage(stage?: string): string {
  if (!stage) {
    return '—';
  }
  return stage
    .toLowerCase()
    .split('_')
    .map((part) => part.charAt(0).toUpperCase() + part.slice(1))
    .join(' ');
}

export function shortHash(value?: string, length = 12): string {
  if (!value) {
    return '—';
  }
  return value.length <= length ? value : `${value.slice(0, length)}…`;
}

export function KeyValue({ items }: { items: Array<[string, ReactNode]> }) {
  return (
    <dl className="kv">
      {items.map(([key, value]) => (
        <div key={key}>
          <dt>{key}</dt>
          <dd>{value ?? '—'}</dd>
        </div>
      ))}
    </dl>
  );
}
