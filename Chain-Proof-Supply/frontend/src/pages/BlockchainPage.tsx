import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api, errorMessage } from '../api/client';
import { label } from '../api/constants';
import type {
  BlockchainTransaction,
  ChainIntegrity,
  LedgerInfo,
  PageResponse,
  TxVerification,
} from '../api/types';
import {
  Alert,
  Badge,
  EmptyState,
  KeyValue,
  Loading,
  Modal,
  PageHeader,
  Stat,
  formatDate,
  shortHash,
} from '../components/ui';

const TX_TYPES = [
  'REGISTER_PRODUCT',
  'RECORD_SUPPLY_CHAIN_EVENT',
  'TRANSFER_CUSTODY',
  'VERIFY_PRODUCT',
];

const TX_STATUSES = ['SIMULATED', 'CONFIRMED', 'PENDING', 'FAILED'];

export default function BlockchainPage() {
  const [info, setInfo] = useState<LedgerInfo | null>(null);
  const [integrity, setIntegrity] = useState<ChainIntegrity | null>(null);
  const [data, setData] = useState<PageResponse<BlockchainTransaction> | null>(null);
  const [status, setStatus] = useState('');
  const [type, setType] = useState('');
  const [productId, setProductId] = useState('');
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [checking, setChecking] = useState(false);
  const [selected, setSelected] = useState<BlockchainTransaction | null>(null);
  const [verification, setVerification] = useState<TxVerification | null>(null);
  const [verifying, setVerifying] = useState(false);
  const [modalError, setModalError] = useState<string | null>(null);

  const loadInfo = useCallback(async () => {
    try {
      const [infoRes, integrityRes] = await Promise.all([
        api.get<LedgerInfo>('/blockchain/info'),
        api.get<ChainIntegrity>('/blockchain/integrity'),
      ]);
      setInfo(infoRes.data);
      setIntegrity(integrityRes.data);
    } catch (err) {
      setError(errorMessage(err));
    }
  }, []);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const response = await api.get<PageResponse<BlockchainTransaction>>('/blockchain/transactions', {
        params: {
          page,
          size: 20,
          status: status || undefined,
          type: type || undefined,
          productId: productId || undefined,
        },
      });
      setData(response.data);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }, [page, status, type, productId]);

  useEffect(() => {
    void load();
  }, [load]);

  useEffect(() => {
    void loadInfo();
  }, [loadInfo]);

  const recheckIntegrity = async () => {
    setChecking(true);
    setError(null);
    try {
      const response = await api.get<ChainIntegrity>('/blockchain/integrity');
      setIntegrity(response.data);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setChecking(false);
    }
  };

  const openTransaction = async (transaction: BlockchainTransaction) => {
    setSelected(transaction);
    setVerification(null);
    setModalError(null);
    setVerifying(true);
    try {
      const response = await api.get<TxVerification>(`/blockchain/transactions/${encodeURIComponent(transaction.txId)}/verify`);
      setVerification(response.data);
    } catch (err) {
      setModalError(errorMessage(err));
    } finally {
      setVerifying(false);
    }
  };

  return (
    <div>
      <PageHeader
        title="Blockchain explorer"
        subtitle="Hash-chained ledger transactions, block ordering and integrity verification."
        actions={
          <button className="btn btn-secondary btn-sm" onClick={() => void recheckIntegrity()} disabled={checking}>
            {checking ? 'Checking…' : 'Re-check integrity'}
          </button>
        }
      />

      {error && <Alert>{error}</Alert>}

      {info && (
        <div className="stats">
          <Stat label="Ledger mode" value={info.simulated ? 'Simulated' : 'Fabric'} tone={info.simulated ? 'amber' : 'teal'} hint={info.network} />
          <Stat label="Transactions" value={info.transactionCount} tone="blue" hint={`${info.confirmedCount} confirmed · ${info.simulatedCount} simulated`} />
          <Stat label="Latest block" value={info.latestBlock ?? '—'} />
          <Stat label="Failed" value={info.failedCount} tone={info.failedCount > 0 ? 'red' : undefined} />
        </div>
      )}

      {integrity && (
        <div className={`card mt-md`}>
          <div className="card-head">
            <div>
              <h2 className="card-title">Chain integrity</h2>
              <p className="card-sub">
                {integrity.mode} · {integrity.checkedTransactions} transactions checked
              </p>
            </div>
            <Badge value={integrity.intact ? 'INTACT' : 'BROKEN'} />
          </div>
          {integrity.intact ? (
            <Alert tone="success">
              The hash chain is intact. Every transaction links to its predecessor and payload hashes match.
            </Alert>
          ) : (
            <Alert>
              Integrity violations detected:
              <ul style={{ margin: '6px 0 0', paddingLeft: 18 }}>
                {integrity.issues.map((issue) => <li key={issue}>{issue}</li>)}
              </ul>
            </Alert>
          )}
        </div>
      )}

      <div className="card mt-md">
        <div className="toolbar">
          <div className="filters">
            <select value={status} onChange={(e) => { setPage(0); setStatus(e.target.value); }}>
              <option value="">All statuses</option>
              {TX_STATUSES.map((entry) => <option key={entry} value={entry}>{label(entry)}</option>)}
            </select>
            <select value={type} onChange={(e) => { setPage(0); setType(e.target.value); }}>
              <option value="">All types</option>
              {TX_TYPES.map((entry) => <option key={entry} value={entry}>{label(entry)}</option>)}
            </select>
            <input
              className="search-input"
              placeholder="Filter by product public ID"
              value={productId}
              onChange={(e) => { setPage(0); setProductId(e.target.value.trim()); }}
            />
          </div>
          <span className="page-note">{data ? `${data.totalElements} transactions` : ''}</span>
        </div>

        {loading && !data && <Loading label="Loading ledger…" />}
        {data && data.content.length === 0 && (
          <EmptyState title="No transactions" message="Ledger transactions will appear here once products and events are recorded." />
        )}

        {data && data.content.length > 0 && (
          <>
            <div className="table-wrap">
              <table className="table">
                <thead>
                  <tr><th>Block</th><th>Tx ID</th><th>Type</th><th>Product</th><th>Status</th><th>Hash</th><th>Submitted</th><th /></tr>
                </thead>
                <tbody>
                  {data.content.map((tx) => (
                    <tr key={tx.id}>
                      <td className="mono">{tx.blockNumber}</td>
                      <td className="mono">{shortHash(tx.txId, 16)}</td>
                      <td>{label(tx.txType)}</td>
                      <td className="muted small">{tx.productPublicId ?? '—'}</td>
                      <td><Badge value={tx.status} /></td>
                      <td className="hash">{shortHash(tx.transactionHash, 14)}</td>
                      <td className="muted small">{formatDate(tx.submittedAt)}</td>
                      <td className="actions">
                        <button className="btn btn-ghost btn-sm" onClick={() => void openTransaction(tx)}>Inspect</button>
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
          </>
        )}
      </div>

      <Modal
        open={Boolean(selected)}
        title={selected ? `Transaction ${shortHash(selected.txId, 20)}` : 'Transaction'}
        onClose={() => { setSelected(null); setVerification(null); }}
      >
        {modalError && <Alert>{modalError}</Alert>}
        {selected && (
          <div className="stack">
            <KeyValue
              items={[
                ['Tx ID', <span className="mono">{selected.txId}</span>],
                ['Type', label(selected.txType)],
                ['Status', <Badge value={selected.status} />],
                ['Block', selected.blockNumber],
                ['Network', selected.network],
                ['Channel', selected.channelName ?? '—'],
                ['Product', selected.productPublicId ? <Link to={`/products/${selected.productPublicId}`}>{selected.productPublicId}</Link> : '—'],
                ['Batch', selected.batchCode ?? '—'],
                ['Submitted', formatDate(selected.submittedAt)],
                ['Committed', formatDate(selected.committedAt)],
              ]}
            />
            <div className="divider" />
            {verifying && <Loading label="Verifying transaction hash…" />}
            {verification && (
              <>
                <div className={`alert ${verification.valid ? 'alert-success' : 'alert-error'}`}>
                  <strong>{verification.valid ? 'Hash verified' : 'Hash mismatch'}</strong>
                  <div>{verification.message}</div>
                </div>
                <KeyValue
                  items={[
                    ['Expected hash', <span className="hash">{verification.expectedHash ?? '—'}</span>],
                    ['Stored hash', <span className="hash">{verification.transactionHash ?? '—'}</span>],
                    ['Mode', verification.simulated ? 'Simulated ledger' : 'Hyperledger Fabric'],
                  ]}
                />
              </>
            )}
            <div className="divider" />
            <div>
              <h3 className="card-title" style={{ marginBottom: 6 }}>Payload</h3>
              <pre className="code" style={{ whiteSpace: 'pre-wrap', wordBreak: 'break-all', margin: 0 }}>
                {selected.payload ?? '—'}
              </pre>
            </div>
            <KeyValue
              items={[
                ['Payload hash', <span className="hash">{selected.payloadHash ?? '—'}</span>],
                ['Previous hash', <span className="hash">{selected.previousHash ?? '—'}</span>],
                ['Transaction hash', <span className="hash">{selected.transactionHash ?? '—'}</span>],
              ]}
            />
            {selected.errorMessage && <Alert>{selected.errorMessage}</Alert>}
          </div>
        )}
      </Modal>
    </div>
  );
}
