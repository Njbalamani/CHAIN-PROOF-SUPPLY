import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { api, errorMessage } from '../api/client';
import type { ChainIntegrity, SystemInfo } from '../api/types';
import {
  Alert,
  Badge,
  KeyValue,
  Loading,
  PageHeader,
  Stat,
  formatDate,
} from '../components/ui';

export default function SettingsPage() {
  const [info, setInfo] = useState<SystemInfo | null>(null);
  const [integrity, setIntegrity] = useState<ChainIntegrity | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [checking, setChecking] = useState(false);
  const [password, setPassword] = useState({ currentPassword: '', newPassword: '' });
  const [passwordState, setPasswordState] = useState<{ tone: 'success' | 'error'; message: string } | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [infoRes, integrityRes] = await Promise.all([
        api.get<SystemInfo>('/admin/system/info'),
        api.get<ChainIntegrity>('/admin/system/integrity'),
      ]);
      setInfo(infoRes.data);
      setIntegrity(integrityRes.data);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const recheck = async () => {
    setChecking(true);
    setError(null);
    try {
      const response = await api.get<ChainIntegrity>('/admin/system/integrity');
      setIntegrity(response.data);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setChecking(false);
    }
  };

  const changePassword = async (event: FormEvent) => {
    event.preventDefault();
    setPasswordState(null);
    try {
      await api.post('/auth/change-password', password);
      setPassword({ currentPassword: '', newPassword: '' });
      setPasswordState({ tone: 'success', message: 'Password changed successfully' });
    } catch (err) {
      setPasswordState({ tone: 'error', message: errorMessage(err) });
    }
  };

  if (loading && !info) {
    return <Loading label="Loading system information…" />;
  }

  return (
    <div>
      <PageHeader
        title="System"
        subtitle="Runtime configuration, security posture and ledger integrity."
        actions={
          <button className="btn btn-secondary btn-sm" onClick={() => void recheck()} disabled={checking}>
            {checking ? 'Checking…' : 'Run integrity check'}
          </button>
        }
      />

      {error && <Alert>{error}</Alert>}

      {info && (
        <div className="stats">
          <Stat label="Environment" value={info.environment.toUpperCase()} tone="blue" hint={`${info.application} ${info.version}`} />
          <Stat
            label="Ledger mode"
            value={info.blockchainSimulated ? 'Simulated' : 'Fabric'}
            tone={info.blockchainSimulated ? 'amber' : 'teal'}
            hint={info.blockchainNetwork}
          />
          <Stat
            label="Fabric configured"
            value={info.fabricConfigured ? 'Yes' : 'No'}
            tone={info.fabricConfigured ? 'teal' : undefined}
            hint={info.blockchainChannel ?? 'No channel'}
          />
          <Stat
            label="Rate limiting"
            value={info.rateLimitEnabled ? 'On' : 'Off'}
            hint={`Login ${info.loginLimitPerMinute}/min · Verify ${info.publicVerifyLimitPerMinute}/min`}
          />
        </div>
      )}

      <div className="split mt-md">
        <div className="stack">
          {info && (
            <div className="card">
              <div className="card-head">
                <div>
                  <h2 className="card-title">Runtime information</h2>
                  <p className="card-sub">Reported by the backend at request time</p>
                </div>
                <span className="pill">Server {formatDate(info.serverTime)}</span>
              </div>
              <KeyValue
                items={[
                  ['Application', info.application],
                  ['Version', info.version],
                  ['Environment', info.environment],
                  ['Java', info.javaVersion],
                  ['Database', info.database],
                  ['Ledger mode', info.blockchainSimulated ? 'Simulated hash chain' : 'Hyperledger Fabric'],
                  ['Network', info.blockchainNetwork],
                  ['Channel', info.blockchainChannel ?? '—'],
                  ['CORS origins', info.corsOrigins.join(', ') || '—'],
                ]}
              />
            </div>
          )}

          <div className="card">
            <div className="card-head">
              <div>
                <h2 className="card-title">Change password</h2>
                <p className="card-sub">Update the password for your administrator account</p>
              </div>
            </div>
            {passwordState && <Alert tone={passwordState.tone}>{passwordState.message}</Alert>}
            <form className="form mt-sm" onSubmit={changePassword}>
              <div className="field">
                <label>Current password</label>
                <input type="password" required value={password.currentPassword} onChange={(e) => setPassword({ ...password, currentPassword: e.target.value })} />
              </div>
              <div className="field">
                <label>New password</label>
                <input type="password" minLength={8} required value={password.newPassword} onChange={(e) => setPassword({ ...password, newPassword: e.target.value })} />
              </div>
              <div className="row right">
                <button className="btn btn-primary" type="submit">Change password</button>
              </div>
            </form>
          </div>
        </div>

        <div className="stack">
          <div className="card">
            <div className="card-head">
              <div>
                <h2 className="card-title">Ledger integrity</h2>
                <p className="card-sub">Hash chain verification</p>
              </div>
              {integrity && <Badge value={integrity.intact ? 'INTACT' : 'BROKEN'} />}
            </div>
            {integrity && (
              <div className="stack" style={{ gap: 10 }}>
                <KeyValue
                  items={[
                    ['Mode', integrity.mode],
                    ['Transactions checked', integrity.checkedTransactions],
                    ['Result', integrity.intact ? 'Intact' : 'Violations found'],
                  ]}
                />
                {!integrity.intact && integrity.issues.length > 0 && (
                  <Alert>
                    <ul style={{ margin: '0 0 0 16px', paddingLeft: 0 }}>
                      {integrity.issues.map((issue) => <li key={issue}>{issue}</li>)}
                    </ul>
                  </Alert>
                )}
                <p className="small muted">
                  In simulated mode each transaction is linked by SHA-256 over the previous hash,
                  payload hash, transaction ID and block number.
                </p>
              </div>
            )}
          </div>

          <div className="card">
            <div className="card-head">
              <div>
                <h2 className="card-title">Security controls</h2>
                <p className="card-sub">Active protection for this deployment</p>
              </div>
            </div>
            {info && (
              <KeyValue
                items={[
                  ['Authentication', 'JWT bearer'],
                  ['Authorization', 'Role-based access control'],
                  ['Rate limiting', info.rateLimitEnabled ? 'Enabled' : 'Disabled'],
                  ['Login limit', `${info.loginLimitPerMinute} / minute`],
                  ['Public verify limit', `${info.publicVerifyLimitPerMinute} / minute`],
                  ['Public data scope', 'Contact details redacted'],
                  ['Audit trail', 'Recorded for privileged actions'],
                ]}
              />
            )}
          </div>
        </div>
      </div>
    </div>
  );
}
