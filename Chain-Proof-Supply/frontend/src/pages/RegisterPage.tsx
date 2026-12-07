import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { errorMessage } from '../api/client';
import { ORG_TYPES, label } from '../api/constants';
import { useAuth } from '../auth/AuthContext';
import { Alert } from '../components/ui';

export default function RegisterPage() {
  const { registerOrganization } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState({
    organizationName: '',
    organizationType: 'MANUFACTURER',
    registrationNumber: '',
    country: '',
    city: '',
    fullName: '',
    email: '',
    password: '',
    phone: '',
  });
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const update = (key: keyof typeof form, value: string) =>
    setForm((current) => ({ ...current, [key]: value }));

  const submit = async (event: FormEvent) => {
    event.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      await registerOrganization({
        ...form,
        organizationName: form.organizationName.trim(),
        email: form.email.trim(),
        fullName: form.fullName.trim(),
      });
      navigate('/', { replace: true });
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
                <strong>Register your organization</strong>
                <span>Create an administrator account and submit your organization for verification.</span>
              </div>
            </div>
            <div className="auth-highlight">
              <span className="auth-bullet" />
              <div>
                <strong>Verification unlocks trust</strong>
                <span>Verified organizations can register products, record events and transfer custody.</span>
              </div>
            </div>
            <div className="auth-highlight">
              <span className="auth-bullet" />
              <div>
                <strong>Your data stays scoped</strong>
                <span>Role-based access keeps each organization's confidential data compartmentalized.</span>
              </div>
            </div>
          </div>
        </div>
        <p className="small">All accounts start with the ORG_ADMIN role for your organization.</p>
      </section>

      <section className="auth-main">
        <div className="auth-card">
          <h1>Create your organization</h1>
          <p className="subtitle">After registering you can request platform verification.</p>

          {error && <Alert>{error}</Alert>}

          <form className="form mt-md" onSubmit={submit}>
            <div className="field">
              <label htmlFor="organizationName">Organization name</label>
              <input
                id="organizationName"
                value={form.organizationName}
                onChange={(event) => update('organizationName', event.target.value)}
                required
              />
            </div>
            <div className="form-grid">
              <div className="field">
                <label htmlFor="organizationType">Organization type</label>
                <select
                  id="organizationType"
                  value={form.organizationType}
                  onChange={(event) => update('organizationType', event.target.value)}
                >
                  {ORG_TYPES.map((type) => (
                    <option key={type} value={type}>
                      {label(type)}
                    </option>
                  ))}
                </select>
              </div>
              <div className="field">
                <label htmlFor="registrationNumber">Registration number</label>
                <input
                  id="registrationNumber"
                  value={form.registrationNumber}
                  onChange={(event) => update('registrationNumber', event.target.value)}
                />
              </div>
              <div className="field">
                <label htmlFor="country">Country</label>
                <input
                  id="country"
                  value={form.country}
                  onChange={(event) => update('country', event.target.value)}
                />
              </div>
              <div className="field">
                <label htmlFor="city">City</label>
                <input
                  id="city"
                  value={form.city}
                  onChange={(event) => update('city', event.target.value)}
                />
              </div>
            </div>
            <div className="field">
              <label htmlFor="fullName">Administrator full name</label>
              <input
                id="fullName"
                value={form.fullName}
                onChange={(event) => update('fullName', event.target.value)}
                required
              />
            </div>
            <div className="form-grid">
              <div className="field">
                <label htmlFor="email">Administrator email</label>
                <input
                  id="email"
                  type="email"
                  value={form.email}
                  onChange={(event) => update('email', event.target.value)}
                  required
                />
              </div>
              <div className="field">
                <label htmlFor="phone">Phone</label>
                <input
                  id="phone"
                  value={form.phone}
                  onChange={(event) => update('phone', event.target.value)}
                />
              </div>
            </div>
            <div className="field">
              <label htmlFor="password">Password</label>
              <input
                id="password"
                type="password"
                minLength={8}
                value={form.password}
                onChange={(event) => update('password', event.target.value)}
                required
              />
            </div>
            <button type="submit" className="btn btn-primary" disabled={submitting}>
              {submitting ? 'Creating account…' : 'Create organization account'}
            </button>
          </form>

          <p className="auth-footer">
            Already have an account? <Link to="/login">Sign in</Link>
          </p>
        </div>
      </section>
    </div>
  );
}
