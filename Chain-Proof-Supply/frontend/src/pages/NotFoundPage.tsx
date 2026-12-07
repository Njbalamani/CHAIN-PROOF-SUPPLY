import { Link } from 'react-router-dom';

export default function NotFoundPage() {
  return (
    <div className="center-screen">
      <div className="card" style={{ maxWidth: 440, textAlign: 'center' }}>
        <p className="muted small">404</p>
        <h1 style={{ marginBottom: 8 }}>Page not found</h1>
        <p className="muted">The page you are looking for does not exist or has moved.</p>
        <div className="row gap-sm right mt-md" style={{ justifyContent: 'center' }}>
          <Link className="btn btn-primary" to="/">
            Back to dashboard
          </Link>
          <Link className="btn btn-ghost" to="/verify">
            Verify a product
          </Link>
        </div>
      </div>
    </div>
  );
}
