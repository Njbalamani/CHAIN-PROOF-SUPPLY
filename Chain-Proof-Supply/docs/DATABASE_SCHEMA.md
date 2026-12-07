# Database schema

Production uses PostgreSQL with Flyway (`backend/src/main/resources/db/migration/V1__init.sql`).
Development and tests use H2 in PostgreSQL compatibility mode with `ddl-auto=create-drop`.

## Tables

### Identity and tenancy

| Table | Purpose | Notable constraints |
| --- | --- | --- |
| `organizations` | Platform participants | unique `name`, unique `registration_number`; enum checks on `type`/`status` |
| `users` | Accounts | unique `email`; `password_hash` (BCrypt); status `ACTIVE/DISABLED/LOCKED` |
| `roles` | RBAC roles | `PLATFORM_ADMIN, ORG_ADMIN, SUPPLY_CHAIN_OPERATOR, AUDITOR, VERIFIER` |
| `user_roles` | User↔role join | composite PK |
| `organization_verifications` | Onboarding review | links organization, requester, reviewer; status enum |
| `audit_logs` | Security/audit trail | actor, organization, action, entity, IP, UA, metadata |

### Product and lifecycle

| Table | Purpose | Notable constraints |
| --- | --- | --- |
| `product_categories` | Hierarchical categories | unique `name`, optional `parent_id` |
| `products` | Master product record | unique `public_id` and `sku`; manufacturer FK; current custodian; status and current stage |
| `product_batches` | Production lots | unique `batch_code`; quantity/remaining quantity; product and manufacturer FKs |
| `product_serial_numbers` | Item-level identifiers | unique `serial_number`; optional batch FK |
| `qr_identifiers` | Public verification codes | unique `code`; verification URL and PNG data URI; product/batch/serial FKs |
| `verification_requests` | Public scan history | result `AUTHENTIC/SUSPICIOUS/NOT_FOUND`, risk score, reasons, IP, UA |
| `supply_chain_events` | Immutable lifecycle timeline | per-product `sequence_number`, stage enum, responsible org, optional batch, ledger tx FK |
| `custody_transfers` | Ownership changes | from/to organizations, status, ledger tx FK, recorded-by user |

### Procurement and logistics

| Table | Purpose | Notable constraints |
| --- | --- | --- |
| `suppliers` | Supplier registry | unique `name`; rating and on-time rate; optional organization FK |
| `raw_materials` | Input materials | unique `code`; supplier FK; origin/hazard metadata |
| `purchase_orders` | Procurement orders | unique `po_number`; supplier, material, buyer org; status enum |
| `shipments` | Distribution records | unique `tracking_number`; origin/destination org, product, carrier, status enum |
| `shipment_events` | Tracking checkpoints | event type, location, lat/long, timestamp, recorded-by |

### Risk and ledger

| Table | Purpose | Notable constraints |
| --- | --- | --- |
| `fraud_alerts` | Detected risk signals | unique `fingerprint`; severity/status enums; risk score, reasons, resolution |
| `blockchain_transactions` | Ledger mirror / audit | unique `tx_id`; type and status enums; payload/hashes, block number, network/channel, simulated flag |
| `warehouses` | Warehouse registry | unique `code`; capacity/utilization; organization FK |

## Relationships (summary)

- Organization 1—N Users, Suppliers, Shipments (origin/destination), Products (manufacturer/custodian).
- Product 1—N Batches, Serials, QR codes, Supply chain events, Custody transfers, Fraud alerts.
- Supply chain event 0—1 Blockchain transaction; Custody transfer 0—1 Blockchain transaction.
- User 1—N Audit logs (actor), Products/events/shipments (created/recorded by).

## Migrations

- Run automatically under the `prod` profile (`spring.flyway.enabled=true`).
- Baseline migration is idempotent at the schema level and uses enum `check` constraints rather
  than PostgreSQL `CREATE TYPE`, keeping H2 test parity simpler.
- Add future migrations as `V2__...sql`, `V3__...sql`; never edit an applied migration in a live
  environment.

## Indexes

The baseline migration defines indexes for frequent query paths, including product public ID,
supplier/PO lookups, ledger block/tx/product, verification recency, fraud status/severity, and
shipment tracking/status.
