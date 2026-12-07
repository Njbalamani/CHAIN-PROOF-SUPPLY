# Testing guide

## Automated checks

### Backend

```powershell
cd D:\ChainProof\backend
mvn test
```

Integration tests use the `test` profile (H2, PostgreSQL mode) and MockMvc:

- `AuthSecurityIntegrationTest` — login/me, invalid credentials, role-protected access, public
  verification without auth.
- `SupplyChainLifecycleIntegrationTest` — full product lifecycle, custody, QR generation and public
  verification, ledger integrity and dashboard metrics.
- `LogisticsIntegrationTest` — shipment status transitions and tracking events, supplier
  verification, raw materials and purchase-order lifecycle transitions.
- `IntegrationTestSupport` — shared MockMvc helpers, admin login and org verification helpers.

Run a single test:

```powershell
mvn -Dtest=SupplyChainLifecycleIntegrationTest test
```

### Frontend

```powershell
cd D:\ChainProof\frontend
npm.cmd run lint    # tsc --noEmit
npm.cmd run build   # tsc -b && vite build
```

### Combined

```powershell
./scripts/run-tests.ps1
```

## Runtime smoke test

With the backend running:

```powershell
./scripts/verify.ps1
```

Signs in as the admin, then prints product/organization/transaction counts, ledger mode and chain
integrity. Expect `Chain integrity: True` in simulated mode.

## Manual acceptance scenarios

1. **Auth**: sign in with each demo account; verify navigation is role-filtered; sign out.
2. **Registration**: register a new organization (type, country), confirm it starts `PENDING`, then
   submit a verification request from Organizations.
3. **Approval**: as platform admin open Approvals, approve the request; confirm the org becomes
   `VERIFIED` and the requesting org can now create products.
4. **Products**: register a product; create a batch; assign serials; record
   `RAW_MATERIAL_PROCUREMENT` then advance stages; confirm the timeline and ledger transaction IDs.
5. **Custody**: transfer to a verified partner; confirm the product custodian changes and custody
   history records the ledger transaction.
6. **Shipments**: create a shipment, move it `DISPATCHED → IN_TRANSIT → DELIVERED`, add a tracking
   event, and run delay detection.
7. **QR/public verification**: generate a QR at product/batch/serial level, open `/verify/{code}`
   in a private window; confirm the green/amber/red result and that no supplier/customer contact
   details are exposed.
8. **Fraud**: run a fraud scan, triage an alert (`ACKNOWLEDGED`/`RESOLVED`), and confirm the risk
   summary updates.
9. **Explorer**: inspect a transaction, verify its hash, and run the integrity check.
10. **Audit/users**: search audit logs; create a user, edit roles, reset password; confirm only
    permitted roles can perform each action.

## What was verified during development

- Backend compiles and packages; integration tests pass (6 tests across 3 classes, including
  shipment status transitions, supplier verification and purchase-order transitions).
- Runtime smoke test: login, dashboard, products, ledger integrity `INTEGRITY_INTACT=True`.
- Frontend `tsc -b && vite build` passes and the production bundle is served successfully.
- Backend jar was started in the dev profile and answered the login API; the built SPA was served
  via Vite preview.

## Not covered here

- **Go chaincode** builds, passes `go vet` and `go test` with Go 1.27.4 (no unit test files; the
  package compiles cleanly).
- **Docker Compose** images build and the PostgreSQL + backend + frontend stack starts; the production
  profile, Flyway migrations and API smoke test were exercised.
- **Hyperledger Fabric** was not deployed; the `FabricLedgerAdapter` and chaincode require a live
  network. The adapter intentionally throws rather than simulating success.
- No browser E2E suite (Playwright/Cypress) is included; manual scenarios above cover the flows.

## Suggestions for CI

- Backend: `mvn -B verify` on JDK 21 with a PostgreSQL service for a prod-profile test.
- Frontend: `npm ci && npm run lint && npm run build`.
- Chaincode: `go vet ./... && go test ./...` with Go 1.26+ (tested with 1.27.4).
- Docker: build images and run compose smoke tests with a health check gate.
- Security: dependency/container scanning and secret scanning on every PR.
