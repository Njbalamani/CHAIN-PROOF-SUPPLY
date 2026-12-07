import { useState, type FormEvent } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { errorMessage } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import { Alert } from '../components/ui';

export default function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [email, setEmail] = useState('admin@chainproof.io');
  const [password, setPassword] = useState('Admin@12345');
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const from = (location.state as { from?: string } | null)?.from ?? '/';

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      await login(email.trim(), password);
      navigate(from, { replace: true });
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="auth-page">
      <section className="auth-side">
        <div>
          <div className="verify-brand">
            <span className="brand-mark" aria-hidden="true" />
            ChainProof
          </div>
          <div className="auth-highlights">
            <div className="auth-highlight">
              <span className="auth-bullet" />
              <div>
                <strong>Immutable product history</strong>
                <span>Every lifecycle event is hash-chained and independently verifiable.</span>
              </div>
            </div>
            <div className="auth-highlight">
              <span className="auth-bullet" />
              <div>
                <strong>End-to-end supply chain visibility</strong>
                <span>Track batches, custody transfers, shipments and serial numbers in one place.</span>
              </div>
            </div>
            <div className="auth-highlight">
              <span className="auth-bullet" />
              <div>
                <strong>Fraud detection & public verification</strong>
                <span>Consumers scan a QR code; anomalies raise alerts automatically.</span>
              </div>
            </div>
          </div>
        </div>
        <p className="small">
          Hyperledger Fabric ready · PostgreSQL persistence · JWT + RBAC security
        </p>
      </section>

      <section className="auth-main">
        <div className="auth-card">
          <h1>Sign in to ChainProof</h1>
          <p className="subtitle">Use your organization credentials to access the traceability console.</p>

          {error && <Alert>{error}</Alert>}

          <form className="form mt-md" onSubmit={submit}>
            <div className="field">
              <label htmlFor="email">Email</label>
              <input
                id="email"
                type="email"
                autoComplete="email"
                value={email}
                onChange={(event) => setEmail(event.target.value)}
                required
              />
            </div>
            <div className="field">
              <label htmlFor="password">Password</label>
              <input
                id="password"
                type="password"
                autoComplete="current-password"
                value={password}
                onChange={(event) => setPassword(event.target.value)}
                required
              />
            </div>
            <button type="submit" className="btn btn-primary" disabled={submitting}>
              {submitting ? 'Signing in…' : 'Sign in'}
            </button>
          </form>

          <div className="demo-box">
            <span>Platform administrator demo</span>
            <span><code>admin@chainproof.io</code> / <code>Admin@12345</code></span>
            <span>Supply chain operator demo</span>
            <span><code>maker@chainproof.io</code> / <code>Demo@12345</code></span>
          </div>

          <p className="auth-footer">
            New to ChainProof? <Link to="/register">Register your organization</Link> ·{' '}
            <a href="/verify" target="_blank" rel="noreferrer">Public verification</a>
          </p>
        </div>
      </section>
    </div>
  );
}
