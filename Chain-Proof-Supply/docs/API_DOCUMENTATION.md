# API documentation

Base path: `/api` (e.g. `http://localhost:8080/api`).

Interactive docs: `GET /swagger-ui.html` · OpenAPI JSON: `GET /v3/api-docs`.

## Conventions

- JSON request/response bodies; timestamps are ISO-8601 UTC instants.
- Authenticated endpoints require `Authorization: Bearer <jwt>`.
- Paged responses use `{ content, page, size, totalElements, totalPages, first, last }`.
- Paging params: `page` (0-based), `size`, `sort=field,direction`.
- Errors use a consistent body with `timestamp, status, error, message, path` and optional `details`.

## Authentication

| Method | Path | Description |
| --- | --- | --- |
| POST | `/auth/register` | Register an organization + ORG_ADMIN account; returns a token |
| POST | `/auth/login` | Email/password login; returns JWT and user |
| GET | `/auth/me` | Current principal, roles and organization |
| POST | `/auth/change-password` | Change current password |

`RegisterOrganizationRequest`: `organizationName, organizationType, registrationNumber, country,
city, email, password, fullName, phone`.

## Public verification

| Method | Path | Description |
| --- | --- | --- |
| GET | `/public/verify/{code}` | Verify a QR code without authentication; returns redacted product, timeline, ledger summary, risk score and alerts |

## Products

| Method | Path | Description |
| --- | --- | --- |
| GET | `/products` | List/filter (`status`, `manufacturerId`, `custodianId`, `q`) |
| GET | `/products/{publicId}` | Product summary |
| GET | `/products/{publicId}/detail` | Product + batches + serials + timeline + QR codes |
| POST | `/products` | Register product (genesis ledger tx) |
| PUT | `/products/{publicId}` | Update product |
| POST | `/products/{publicId}/recall` | Recall with `{ reason }` |
| GET/POST | `/products/{publicId}/batches` | List/create batches |
| GET/POST | `/products/{publicId}/serials` | List/assign serials (`{ count, prefix, batchId }`) |

## Supply chain

| Method | Path | Description |
| --- | --- | --- |
| GET | `/products/{publicId}/events` | Lifecycle timeline |
| POST | `/products/{publicId}/events` | Record event (`stage`, `batchId`, `previousLocation`, `newLocation`, `responsibleOrgId`, `metadata`, `notes`, `eventTimestamp`) |
| GET | `/products/{publicId}/custody-transfers` | Custody history |
| POST | `/products/{publicId}/custody-transfers` | Transfer custody (`toOrganizationId`, `batchId`, `notes`) |

Lifecycle is forward-only; first event must be `RAW_MATERIAL_PROCUREMENT`; `QUALITY_INSPECTION`
may repeat.

## QR codes

| Method | Path | Description |
| --- | --- | --- |
| GET | `/products/{publicId}/qr` | List QR identifiers |
| POST | `/products/{publicId}/qr` | Generate QR (`batchId`, `serialId` optional) |
| GET | `/verifications/activity` | Paged public verification audit |
| GET | `/verifications/stats` | Totals: authentic/suspicious/not-found/last 24h |

## Organizations and approvals

| Method | Path | Description |
| --- | --- | --- |
| GET | `/organizations` | List/filter (`status`, `type`, `q`) |
| GET | `/organizations/{id}` | Get organization |
| POST | `/organizations` | Create organization (platform admin) |
| PUT | `/organizations/{id}` | Update (admin or own org admin) |
| POST | `/organizations/{id}/suspend` | Suspend (platform admin) |
| POST | `/organizations/{id}/reactivate` | Reactivate (platform admin) |
| POST | `/organizations/{id}/verifications` | Submit verification request |
| GET | `/organizations/{id}/verifications` | Requests for an organization |
| GET | `/organization-verifications` | List by status (default PENDING) |
| POST | `/organization-verifications/{id}/decision` | `{ approved, notes }` (platform admin) |

## Users

| Method | Path | Description |
| --- | --- | --- |
| GET | `/users` | List (platform admin: all; org admin: own org); `q` |
| POST | `/users` | Create user (`email, password, fullName, phone, organizationId, roles`) |
| PUT | `/users/{id}` | Update (`fullName, phone, status, roles`) |
| POST | `/users/{id}/reset-password` | `{ newPassword }` |

## Categories

| Method | Path | Description |
| --- | --- | --- |
| GET | `/categories` | List active categories |
| POST | `/categories` | Create category (`name, description, parentId`) |

## Shipments

| Method | Path | Description |
| --- | --- | --- |
| GET | `/shipments` | List/filter (`status`, `q`) |
| GET | `/shipments/{trackingNumber}` | Shipment + events |
| POST | `/shipments` | Create shipment |
| PATCH | `/shipments/{trackingNumber}/status` | `{ status, location, description, latitude, longitude, delayReason }` |
| POST | `/shipments/{trackingNumber}/events` | Add tracking event |
| POST | `/shipments/detect-delays` | Run delay detection (admin/org admin/auditor) |

Statuses: `CREATED, DISPATCHED, IN_TRANSIT, DELIVERED, DELAYED, CANCELLED`.

## Suppliers, materials and purchase orders

| Method | Path | Description |
| --- | --- | --- |
| GET | `/suppliers` | List/filter (`status`, `q`) |
| GET | `/suppliers/{id}` | Get supplier |
| POST | `/suppliers` | Create supplier |
| POST | `/suppliers/{id}/verify` | Verify supplier |
| GET | `/suppliers/{id}/performance` | Order/on-time metrics |
| GET/POST | `/raw-materials` | List (optionally `supplierId`) / create |
| GET/POST | `/purchase-orders` | List / create |
| PATCH | `/purchase-orders/{poNumber}/status` | `{ status, receivedDate }` |

## Blockchain

| Method | Path | Description |
| --- | --- | --- |
| GET | `/blockchain/transactions` | List (`status`, `type`, `productId`, paging) |
| GET | `/blockchain/transactions/{txId}` | Transaction |
| GET | `/blockchain/transactions/{txId}/verify` | Verify payload/chain hash |
| GET | `/blockchain/products/{publicId}/history` | Ledger history for product |
| GET | `/blockchain/info` | Mode, network, counters, latest block |
| GET | `/blockchain/integrity` | Recompute hash chain integrity |

## Fraud and analytics

| Method | Path | Description |
| --- | --- | --- |
| GET | `/fraud/alerts` | List/filter (`status`, paging) |
| PATCH | `/fraud/alerts/{alertId}/status` | `{ status, notes }` (admin/org admin/auditor) |
| POST | `/fraud/scan` | Scan all products (admin/org admin/auditor) |
| GET | `/fraud/risk-summary` | Open/critical/high/medium/low counts and average risk |
| GET | `/products/{publicId}/fraud-alerts` | Alerts for a product |
| GET | `/analytics/dashboard` | All dashboard metrics and series |

## Audit and system

| Method | Path | Description |
| --- | --- | --- |
| GET | `/audit-logs` | Search (`q`, `from`, `to`, paging; admin/org admin/auditor) |
| GET | `/admin/system/info` | Runtime environment, ledger and limits |
| GET | `/admin/system/integrity` | Ledger integrity (admin/auditor) |

Actuator: `GET /actuator/health` (Redis indicator disabled; in-memory rate limiter by default).
