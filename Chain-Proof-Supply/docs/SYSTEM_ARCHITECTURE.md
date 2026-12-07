# System architecture

ChainProof is a three-tier supply chain traceability platform: a React single-page application,
a Spring Boot REST API, and a persistence/ledger layer. It is designed so the ledger can be the
built-in simulated hash chain (default) or Hyperledger Fabric without changing domain services.

## Components

| Layer | Technology | Responsibility |
| --- | --- | --- |
| Frontend | React 18, TypeScript, Vite, React Router, Axios | Role-aware console, public verification page, dashboards, QR rendering |
| API | Spring Boot 3.3, Java 21, Spring Security, Bean Validation | REST endpoints, JWT auth, RBAC, rate limiting, audit, orchestration |
| Domain | Spring Data JPA services, transactions | Product lifecycle rules, custody continuity, shipments, fraud detection |
| Ledger abstraction | `BlockchainService` + adapters | Hash-chained simulated ledger or Fabric Gateway |
| Database | PostgreSQL 16 (prod), H2 PostgreSQL mode (dev/test) | Durable domain state, audit logs, ledger mirror, verification history |
| Chaincode | Go, Hyperledger Fabric contract API | Product registry, events, custody, verification on the real ledger |

## Backend package layout

```text
com.chainproof
├── blockchain      BlockchainService, ledger adapters and exceptions
├── common          Error handling, PageResponse, exceptions
├── config          Properties, security, rate limiting, CORS, bootstrap seeding
├── controller      REST controllers (one per domain area)
├── domain          JPA entities and enums
├── dto             Request/response records
├── repository      Spring Data repositories
├── security        JWT filter/service, UserPrincipal, CurrentUserService
└── service         Business logic and integrations
```

## Key request flows

### Authenticated operation

1. The SPA sends `Authorization: Bearer <jwt>`; `JwtAuthenticationFilter` validates the token and
   populates the SecurityContext.
2. Controllers validate input and delegate to services.
3. Services enforce organization scoping (`AuthorizationService`), domain rules, and write to the
   database in a transaction.
4. Mutations that need immutability also call `BlockchainService`, which records a ledger
   transaction (simulated or Fabric) and links it to the domain row.
5. Audit-worthy actions are appended to `audit_logs`.

### Public QR verification

1. A consumer opens `/verify/{code}`.
2. The SPA calls `GET /api/public/verify/{code}` (no authentication).
3. `QrService` resolves the QR identifier, evaluates product state and history, runs risk checks,
   records a `verification_requests` row, and returns a redacted public payload (no supplier or
   customer contact data).
4. The response includes the public timeline, ledger summary and a risk score.

### Lifecycle event recording

`SupplyChainService` enforces a forward-only lifecycle: the first event must be
`RAW_MATERIAL_PROCUREMENT`; `QUALITY_INSPECTION` may repeat for rework; all other stages advance
exactly one step. Each event increments a per-product sequence, verifies batch ownership, and
creates a ledger transaction and a `supply_chain_events` row.

## Frontend structure

```text
src
├── api        Axios client, shared DTO types, constants
├── auth       AuthContext (login, session restore, roles)
├── components Layout, route guards, UI primitives, charts
├── pages      Dashboard, Products, ProductDetail, Shipments, Suppliers,
│              Organizations, Approvals, Blockchain, Fraud, Users, Audit,
│              Settings, Login, Register, PublicVerify, NotFound
├── App.tsx    Route table with role guards
└── styles.css Dark enterprise design system
```

State is kept local to pages; the auth session is persisted in `localStorage` under
`chainproof.token` / `chainproof.user`. A 401 response dispatches `chainproof:unauthorized`,
which clears the session and returns the user to login.

## Deployment topology

- **Local dev**: Vite dev server on `:5173`, Spring Boot on `:8080`, H2 in-memory.
- **Compose/prod**: Nginx serves the built SPA and proxies `/api` to the backend; PostgreSQL
  persists data; Flyway applies the schema. Fabric is optional and external.

See `README.md`, `docs/INSTALLATION_GUIDE.md` and `docs/BLOCKCHAIN_ARCHITECTURE.md`.
