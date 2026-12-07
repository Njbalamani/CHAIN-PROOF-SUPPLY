# Installation guide

## Prerequisites

| Tool | Version | Notes |
| --- | --- | --- |
| Java JDK | 21 | Required by the backend |
| Maven | 3.9+ | Or use the Maven wrapper if added |
| Node.js | 20+ (24 tested) | Use `npm.cmd` on Windows PowerShell |
| Docker | Optional | PostgreSQL and compose; daemon must be running |
| PostgreSQL | 16 | Production profile only |
| Go | 1.26+ (tested 1.27.4) | Only for chaincode build/test |
| Fabric | 2.5+ | Only for real ledger mode |

## Option A — Local development (fastest)

Uses the `dev` profile with in-memory H2 and demo data.

```powershell
# Terminal 1 — backend (http://localhost:8080)
cd D:\ChainProof\backend
mvn spring-boot:run

# Terminal 2 — frontend (http://localhost:5173)
cd D:\ChainProof\frontend
npm.cmd install
npm.cmd run dev
```

If Maven is not on `PATH`, use its full path, e.g.:

```powershell
& "D:\tools\apache-maven-3.9.16\bin\mvn.cmd" spring-boot:run
```

The API is at `http://localhost:8080/api`; Swagger UI at `/swagger-ui.html`. The Vite dev server
proxies nothing — it calls the backend URL from `VITE_API_URL` (default
`http://localhost:8080/api`), and backend CORS allows `http://localhost:5173`.

### Demo credentials

| Role | Email | Password |
| --- | --- | --- |
| Platform admin | `admin@chainproof.io` | `Admin@12345` |
| Manufacturer operator | `maker@chainproof.io` | `Demo@12345` |
| Warehouse | `warehouse@chainproof.io` | `Demo@12345` |
| Distributor | `distributor@chainproof.io` | `Demo@12345` |
| Retailer | `retailer@chainproof.io` | `Demo@12345` |
| Supplier | `supplier@chainproof.io` | `Demo@12345` |

Demo data is seeded by `BootstrapDataInitializer` when `BOOTSTRAP_DEMO_ENABLED=true` (dev default).

## Option B — Packaged jar

```powershell
cd D:\ChainProof\backend
mvn -q -DskipTests package
java -jar target\chainproof-backend.jar --spring.profiles.active=dev
```

Serve the frontend build separately:

```powershell
cd D:\ChainProof\frontend
npm.cmd install
npm.cmd run build
npm.cmd run preview -- --port 4173
```

Build-time API base: set `VITE_API_URL` before `npm run build` (e.g. `http://localhost:8080/api`).

## Option C — Docker Compose (PostgreSQL + backend + Nginx SPA)

```powershell
Copy-Item .env.example .env
# edit JWT_SECRET and other values
docker compose up --build
```

Then open `http://localhost` (Nginx) and `http://localhost:8080` (API). The backend runs the
`prod` profile, Flyway applies the schema, and PostgreSQL data persists in the
`chainproof-db` volume.

> The Docker daemon was not running in the environment where this project was developed, so the
> compose stack has not been executed here. Validate it in an environment with Docker before
> relying on it.

## Production profile configuration

Key environment variables (see `.env.example`):

| Variable | Purpose |
| --- | --- |
| `SPRING_PROFILES_ACTIVE=prod` | PostgreSQL + Flyway |
| `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD` | PostgreSQL connection |
| `JWT_SECRET`, `JWT_ACCESS_TTL_MINUTES` | Token signing/TTL |
| `CORS_ALLOWED_ORIGINS` | Browser origin allow-list |
| `BOOTSTRAP_ENABLED`, `BOOTSTRAP_ADMIN_*`, `BOOTSTRAP_DEMO_ENABLED` | Seeding |
| `BLOCKCHAIN_MODE` | `simulated` or `fabric` |
| `QR_VERIFY_BASE_URL` | Public verification URL embedded in QR codes |
| `RATE_LIMIT_*` | Rate limiting |

## Fabric mode

Follow `fabric/README.md`: start `test-network`, package/install/approve/commit the Go chaincode,
then set the `FABRIC_*` identity paths and `BLOCKCHAIN_MODE=fabric`. Verify with
`GET /api/blockchain/info` (`mode: fabric`).

## Troubleshooting

- **Port 8080 in use**: set `SERVER_PORT` or stop the other process.
- **CORS errors**: add your frontend origin to `CORS_ALLOWED_ORIGINS`.
- **401 loops**: clear `localStorage` keys `chainproof.token`/`chainproof.user` and sign in again.
- **Health 503 on `/actuator/health`**: Redis health is disabled by default; if you add Redis,
  re-enable or configure it correctly.
- **Fabric `LedgerException`**: verify peer endpoint, TLS cert, certificate/key paths and MSP ID;
  the adapter will not silently fall back to simulation.
- **Fresh DB in prod**: Flyway baselines from `V1__init.sql`; do not run Hibernate DDL updates.
