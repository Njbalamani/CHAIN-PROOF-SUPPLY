# Security documentation

## Authentication

- JWT bearer tokens signed with HMAC-SHA256 using `JWT_SECRET` (must be ≥256-bit in production).
- Token TTL: `JWT_ACCESS_TTL_MINUTES` (default 120). Issuer: `JWT_ISSUER`.
- Passwords are hashed with BCrypt; login and registration validate password length (≥8).
- `JwtAuthenticationFilter` validates signature, expiry, issuer and loads the principal on every
  request. `UserPrincipal` carries user ID, organization, type and authorities.
- The SPA stores the token in `localStorage` (`chainproof.token`). A 401 event clears the session.
  Use short TTLs and a strict CSP in hardened deployments; localStorage is XSS-readable.

## Authorization (RBAC)

Roles: `PLATFORM_ADMIN`, `ORG_ADMIN`, `SUPPLY_CHAIN_OPERATOR`, `AUDITOR`, `VERIFIER`.

| Capability | Platform admin | Org admin | Operator | Auditor | Verifier |
| --- | --- | --- | --- | --- | --- |
| Platform dashboard / read | ✓ | ✓ (org-scoped data where applicable) | ✓ | ✓ | ✓ |
| Create/update products, events, custody | ✓ | ✓ | ✓ | — | — |
| Create/update shipments, suppliers, POs | ✓ | ✓ | ✓ | — | — |
| Submit own org verification | ✓ | ✓ | — | — | — |
| Decide verification / suspend orgs | ✓ | — | — | — | — |
| Create/manage users | ✓ (all) | ✓ (own org) | — | — | — |
| Fraud triage and scans | ✓ | ✓ | — | ✓ | — |
| Audit log search | ✓ | ✓ | — | ✓ | — |
| System settings / integrity | ✓ | — | — | integrity read | — |

Enforcement is layered:

1. Route guards in the SPA hide inaccessible navigation.
2. `@PreAuthorize` and `CurrentUserService.requireAnyRole` protect controllers/services.
3. `AuthorizationService`/`requireManage` enforce **organization scoping** for resources that can
   be managed by an org (products, suppliers, shipments, users, verification requests).
4. Mutating services verify the actor's organization is verified where required.

Never rely on the SPA for security; the API is authoritative.

## Public verification privacy

`GET /api/public/verify/{code}` intentionally omits supplier and customer contact details, internal
notes, user identities and raw ledger payloads. It returns product identity, public timeline,
ledger summary and risk information only.

## Rate limiting

- Enabled by default (`RATE_LIMIT_ENABLED=true`), in-memory backend by default.
- Login: `RATE_LIMIT_LOGIN` per minute (default 10).
- Public verification: `RATE_LIMIT_PUBLIC_VERIFY` per minute (default 30).
- For multi-instance deployments use a shared backend (the Redis integration point is configured
  but disabled for health checks by default). The in-memory limiter is per-instance.

## Transport and CORS

- Terminate TLS at the edge (Nginx/load balancer) in production.
- `CORS_ALLOWED_ORIGINS` is an explicit allow-list; do not use `*` with credentials.
- `server.forward-headers-strategy=framework` honours `X-Forwarded-*` when behind a proxy.
- Nginx config sets standard forwarding headers and proxies only `/api` and `/actuator`.

## Audit trail

`audit_logs` records security-relevant actions (auth-sensitive changes, organization decisions,
product/event/shipment/supplier mutations, user management, fraud triage) with actor, organization,
IP, user agent and metadata. Search: `GET /api/audit-logs` (RBAC-restricted).

## Secrets and configuration

- No secrets are committed; `.env` is git-ignored. Use environment variables or a secret manager.
- Replace the development `JWT_SECRET` and bootstrap admin password in production.
- Fabric certificates/keys are mounted or referenced by path, never embedded in images.
- Bootstrap seeding is controlled by `BOOTSTRAP_ENABLED`; demo data by `BOOTSTRAP_DEMO_ENABLED`
  (off in the prod profile by default).

## Supply chain integrity controls

- Forward-only lifecycle validation and per-product sequence numbers.
- Batch ownership checks; custody continuity checks in the domain service and Go chaincode.
- Hash-chained simulated ledger and transaction-level verification; Fabric commits are never faked.
- Fraud detection raises alerts for anomalies; suspicious public scans are recorded.

## Known gaps / hardening backlog

- No MFA or refresh-token rotation yet; tokens are bearer-only.
- Default rate limiter is per-instance, not distributed.
- Fabric and Go chaincode were not executed in this environment; validate before production.
- Add a Content-Security-Policy, HSTS, secure headers and secret rotation at the edge.
- Run dependency and container scanning in CI; rotate demo credentials.

## Production checklist

1. Set strong `JWT_SECRET`; disable or rotate bootstrap credentials.
2. Set `BOOTSTRAP_DEMO_ENABLED=false`; use a real PostgreSQL with managed backups.
3. Configure TLS, HSTS, CSP and an explicit CORS allow-list.
4. Choose `BLOCKCHAIN_MODE=fabric` with a hardened Fabric network if immutability is contractual.
5. Enable centralized logging/metrics and alerting on failed logins, fraud alerts and integrity
   failures.
