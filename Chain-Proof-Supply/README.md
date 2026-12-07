# ChainProof - Blockchain Supply Chain Traceability Platform

[![Java](https://img.shields.io/badge/Java-21-orange?logo=openjdk&logoColor=white)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.5-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![React](https://img.shields.io/badge/React-18-61DAFB?logo=react&logoColor=black)](https://react.dev/)
[![TypeScript](https://img.shields.io/badge/TypeScript-5-3178C6?logo=typescript&logoColor=white)](https://www.typescriptlang.org/)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1?logo=postgresql&logoColor=white)](https://www.postgresql.org/)
[![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)](https://docs.docker.com/compose/)
[![Go](https://img.shields.io/badge/Go-1.27-00ADD8?logo=go&logoColor=white)](https://go.dev/)
[![Tests](https://img.shields.io/badge/Tests-6%2F6%20passing-brightgreen)](#testing)
[![Smoke](https://img.shields.io/badge/API%20Smoke-78%2F78%20passing-brightgreen)](#testing)
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)

ChainProof is a full-stack supply chain traceability platform. It records every product movement on
a tamper-evident ledger, exposes an authenticated operations console, provides public QR-based
product verification, and scores fraud risk from ledger integrity and behavioral signals.

Created and maintained by **N J Bala Manikantan**.

---

## Table of Contents

### Overview

| # | Section | What you will find |
| :---: | --- | --- |
| 1 | [Key Features](#key-features) | Traceability, ledger, verification and fraud capabilities |
| 2 | [System Architecture](#system-architecture) | Component topology and runtime diagram |
| 3 | [Supply Chain Lifecycle](#supply-chain-lifecycle) | Product stages, transitions and verification outcomes |
| 4 | [Verification Sequence](#verification-sequence) | QR scan to authenticity verdict sequence |
| 5 | [Technology Stack](#technology-stack) | Languages, frameworks and infrastructure |

### Getting Started

| # | Section | What you will find |
| :---: | --- | --- |
| 6 | [Requirements](#requirements) | Toolchain versions and environment checks |
| 7 | [Installation](#installation) | Docker Compose, local development and chaincode setup |
| 8 | [Configuration](#configuration) | Environment variables and secrets |
| 9 | [Demo Accounts](#demo-accounts) | Seeded users for each role |
| 10 | [Testing](#testing) | Backend tests, API smoke suite and chaincode checks |

### Platform Reference

| # | Section | What you will find |
| :---: | --- | --- |
| 11 | [API Overview](#api-overview) | REST resource groups and authentication |
| 12 | [Project Structure](#project-structure) | Source tree and module responsibilities |
| 13 | [Security](#security) | Authentication, authorization and hardening |
| 14 | [Deployment](#deployment) | Production topology and checklist |
| 15 | [Troubleshooting](#troubleshooting) | Common issues and remedies |

### Project

| # | Section | What you will find |
| :---: | --- | --- |
| 16 | [Documentation](#documentation) | Detailed architecture, API and operations guides |
| 17 | [License](#license) | MIT license and author attribution |

<p align="right"><sub><a href="#chainproof---blockchain-supply-chain-traceability-platform">Back to top</a></sub></p>

## Key Features

- **Product traceability** - register products with public IDs, batch/serial numbers, categories,
  ownership and lifecycle status.
- **Immutable ledger** - every lifecycle event is hashed into a chain (`prevHash + payloadHash +
  txId + block`) for tamper detection.
- **Dual blockchain modes** - `simulated` hash-chain for local/demo use, or `fabric` through a
  Hyperledger Fabric Gateway adapter and Go chaincode.
- **Public QR verification** - consumers scan a QR code and receive an authenticity verdict plus the
  verified event history without logging in.
- **Fraud detection** - integrity checks, risk scoring, alert lifecycle and dashboard summaries.
- **Logistics** - shipments, tracking events, supplier records, raw materials and purchase orders.
- **Role-based access** - platform admin, manufacturer, warehouse, distributor, retailer and supplier
  roles scoped by organization.
- **Audit trail** - searchable audit logs for security and operational events.
- **Analytics** - dashboard counts, stage distribution and risk summaries.
- **One-command deployment** - PostgreSQL, backend and nginx-served SPA via Docker Compose.

## System Architecture

```mermaid
flowchart LR
    subgraph Client
        B[Browser / Mobile]
        QR[QR Scanner]
    end

    subgraph Frontend["Frontend - React + TypeScript"]
        SPA[Vite SPA]
        NGX[nginx reverse proxy]
    end

    subgraph Backend["Backend - Spring Boot 3"]
        API[REST API]
        SEC[JWT Security and RBAC]
        SVC[Domain Services]
        INT[Ledger Integrity and Fraud]
        AUD[Audit Logging]
    end

    subgraph Data
        PG[(PostgreSQL 16 / Flyway)]
        H2[(H2 dev profile)]
    end

    subgraph Ledger["Ledger Modes"]
        SIM[Simulated SHA-256 Chain]
        FAB[Fabric Gateway Adapter]
        CC[Go Chaincode]
    end

    B --> SPA
    QR --> SPA
    SPA --> NGX
    NGX --> API
    API --> SEC
    API --> SVC
    SVC --> INT
    SVC --> AUD
    API --> PG
    API -. dev .-> H2
    INT --> SIM
    INT --> FAB
    FAB --> CC
```

## Supply Chain Lifecycle

```mermaid
flowchart LR
    A[Raw Material Procurement] --> B[Manufacturing]
    B --> C[Quality Inspection]
    C --> D[Distribution]
    D --> E[Warehousing]
    E --> F[Retail]
    F --> G[Consumer Verification]
    G --> H{Ledger Integrity OK?}
    H -->|Yes| I[Authentic]
    H -->|No| J[Suspicious]
    G --> K{Risk Score 50+?}
    K -->|Yes| J
    K -->|No| I
```

Status transitions are forward-only. `Quality Inspection` may repeat; the first lifecycle event is
`Raw Material Procurement`. Purchase orders follow `DRAFT -> ISSUED -> ACKNOWLEDGED ->
PARTIALLY_RECEIVED -> RECEIVED`, with cancellation available before receipt.

## Verification Sequence

```mermaid
sequenceDiagram
    autonumber
    actor Consumer
    participant SPA as React SPA
    participant API as Spring Boot API
    participant QR as QR Verification
    participant DB as PostgreSQL
    participant L as Ledger

    Consumer->>SPA: Scan QR code
    SPA->>API: GET /api/qr/verify/{code}
    API->>QR: Resolve product and code
    QR->>DB: Load product, events, alerts
    QR->>L: Verify atomic hash chain
    L-->>QR: Chain result
    QR->>QR: Compute risk score
    QR-->>API: Authenticity verdict
    API-->>SPA: AUTHENTIC or SUSPICIOUS + history
    SPA-->>Consumer: Verification result
```

## Technology Stack

| Layer | Technology |
| --- | --- |
| Backend | Java 21, Spring Boot 3.3.5, Spring Security, Spring Data JPA, Bean Validation |
| Auth | JWT (JJWT 0.12), access tokens, role/organization authorization |
| Database | PostgreSQL 16 with Flyway migrations; H2 (PostgreSQL mode) for dev/test |
| Ledger | Simulated SHA-256 hash chain; optional Hyperledger Fabric Gateway 1.5 + Go chaincode |
| QR | ZXing QR generation and public verification |
| API Docs | springdoc-openapi / Swagger UI |
| Frontend | React 18, TypeScript, Vite, React Router, Axios |
| Ops | Docker, Docker Compose, nginx, Spring Boot Actuator |
| Testing | JUnit 5, Spring Boot Test, MockMvc, H2; PowerShell API smoke suite |

## Requirements

| Tool | Minimum Version | Notes |
| --- | --- | --- |
| JDK | 21 | Required for backend build/run |
| Maven | 3.9+ | `mvn` on PATH |
| Node.js / npm | 20+ / 10+ | Frontend build |
| Docker Desktop | Latest | Includes Docker Compose v2 |
| PostgreSQL | 16 | Provided by Compose; external instance optional |
| Go | 1.26+ | Only for building/testing chaincode (verified with 1.27) |
| Git | 2.30+ | Source checkout |

Verify your environment:

```bash
java -version
mvn -v
node -v
npm -v
docker --version
docker compose version
go version
```

## Installation

### Option 1 - Docker Compose (full stack, production profile)

```bash
cd Chain-Proof-Supply
cp .env.example .env
# Edit .env and set a strong JWT_SECRET before exposing the app.
docker compose up -d --build
docker compose ps
```

Open:

- Web application: http://localhost
- REST API: http://localhost:8080/api
- Swagger UI: http://localhost:8080/swagger-ui.html
- Health: http://localhost:8080/actuator/health
- PostgreSQL: `localhost:5432`

Enable demo seed data for a local demo:

```bash
BOOTSTRAP_DEMO_ENABLED=true docker compose up -d
```

Windows PowerShell:

```powershell
Copy-Item .env.example .env
$env:BOOTSTRAP_DEMO_ENABLED='true'
docker compose up -d --build
```

Stop or reset:

```bash
docker compose down          # stop and remove containers
docker compose down -v       # also remove the PostgreSQL volume
```

### Option 2 - Local development

Backend (H2 in PostgreSQL mode):

```bash
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

Frontend:

```bash
cd frontend
npm ci
npm run dev
```

Open http://localhost:5173 (the Vite dev server proxies API calls). The default admin account is
created from `BOOTSTRAP_ADMIN_EMAIL` / `BOOTSTRAP_ADMIN_PASSWORD`.

Build production artifacts locally:

```bash
cd backend && mvn -B clean package
cd frontend && npm ci && npm run build
```

### Option 3 - Hyperledger Fabric chaincode

```bash
cd chaincode
go mod download
go build ./...
go vet ./...
go test ./...
```

To deploy against a Fabric network, set `BLOCKCHAIN_MODE=fabric` and provide the Fabric connection
settings in `.env`. See [fabric/README.md](fabric/README.md) and
[Chaincode Documentation](docs/CHAINCODE_DOCUMENTATION.md).

## Configuration

Copy `.env.example` to `.env` and adjust values. Key settings:

| Variable | Default | Description |
| --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | `prod` | `prod` (PostgreSQL) or `dev` (H2) |
| `SERVER_PORT` | `8080` | Backend HTTP port |
| `JWT_SECRET` | placeholder | Must be replaced with a strong 256-bit secret |
| `JWT_ACCESS_TTL_MINUTES` | `120` | Access token lifetime |
| `CORS_ALLOWED_ORIGINS` | localhost origins | Allowed browser origins |
| `RATE_LIMIT_ENABLED` | `true` | Enable request rate limiting |
| `BOOTSTRAP_ENABLED` | `true` | Create bootstrap admin on startup |
| `BOOTSTRAP_DEMO_ENABLED` | `false` | Seed demo users and data |
| `DATABASE_URL` | `jdbc:postgresql://localhost:5432/chainproof` | PostgreSQL JDBC URL |
| `DATABASE_USERNAME` / `DATABASE_PASSWORD` | `chainproof` | Database credentials |
| `BLOCKCHAIN_MODE` | `simulated` | `simulated` or `fabric` |
| `QR_VERIFY_BASE_URL` | `http://localhost:5173/verify` | Base URL encoded into QR codes |
| `VITE_API_URL` | `http://localhost:8080/api` | Frontend build-time API base URL |

Never commit a real `.env` or production secrets. The repository ignores `.env` files.

## Demo Accounts

Seeded when `BOOTSTRAP_DEMO_ENABLED=true`:

| Role | Email | Password |
| --- | --- | --- |
| Platform admin | admin@chainproof.io | Admin@12345 |
| Manufacturer | maker@chainproof.io | Demo@12345 |
| Warehouse | warehouse@chainproof.io | Demo@12345 |
| Distributor | distributor@chainproof.io | Demo@12345 |
| Retailer | retailer@chainproof.io | Demo@12345 |
| Supplier | supplier@chainproof.io | Demo@12345 |

## Testing

Backend integration tests:

```bash
cd backend
mvn -B test
```

Current result: **6 tests, 0 failures** across auth/RBAC, full supply chain lifecycle and logistics
flows.

Runtime API smoke suite (requires a running stack with demo data):

```bash
cd scripts
powershell -NoProfile -ExecutionPolicy Bypass -File smoke-test.ps1
```

Current result against prod profile + PostgreSQL: **78/78 checks passing** (auth, RBAC, products,
lifecycle, shipments, suppliers, raw materials, purchase orders, QR verification, blockchain
integrity, fraud and analytics). See [Testing Guide](docs/TESTING_GUIDE.md).

Chaincode:

```bash
cd chaincode
go test ./...
```

## API Overview

All endpoints are under `/api`. Authentication uses `Authorization: Bearer <token>`.

| Group | Representative Endpoints |
| --- | --- |
| Auth | `POST /auth/login`, `GET /auth/me` |
| Products | `GET/POST /products`, `GET/PATCH /products/{publicId}` |
| Supply chain | lifecycle event creation and product history endpoints |
| QR verification | public `GET /qr/verify/{code}` |
| Blockchain | `/blockchain/info`, `/blockchain/integrity`, `/blockchain/transactions` |
| Fraud | `/fraud/risk-summary`, alerts and risk endpoints |
| Shipments | shipment creation, status updates and tracking events |
| Suppliers | supplier directory and verification workflow |
| Raw materials | registration, listing and status updates |
| Purchase orders | creation and lifecycle transitions |
| Organizations / users | platform administration |
| Audit logs | searchable security and operational audit events |
| Analytics | dashboard metrics and stage distribution |

See [API Documentation](docs/API_DOCUMENTATION.md) and the live Swagger UI for schemas and payloads.

## Project Structure

```text
Chain-Proof-Supply/
|-- backend/
|   |-- src/main/java/com/chainproof/
|   |   |-- config/          # Security, OpenAPI, rate limiting, bootstrap
|   |   |-- controller/      # REST endpoints
|   |   |-- service/         # Business logic and transactions
|   |   |-- repository/      # Spring Data JPA repositories
|   |   |-- entity/          # JPA entities and enums
|   |   |-- dto/             # Request/response models
|   |   |-- blockchain/      # Simulated and Fabric ledger adapters
|   |   `-- security/        # JWT filters and authorization
|   |-- src/main/resources/
|   |   |-- application*.yml # Profile configuration
|   |   `-- db/migration/    # Flyway migrations
|   `-- src/test/            # Integration tests
|-- frontend/
|   `-- src/                 # Pages, components, API client, auth context
|-- chaincode/               # Go Fabric smart contract
|-- fabric/                  # Connection profile and deployment scripts
|-- docs/                    # Architecture, API, database, security, testing
|-- scripts/                 # Start/build/test/smoke helpers
|-- docker-compose.yml
|-- .env.example
|-- LICENSE
`-- README.md
```

## Security

- JWT access tokens with configurable TTL and issuer validation.
- Password hashing with BCrypt; no plaintext credentials stored.
- Role-based authorization for every protected endpoint; organization scoping for tenant data.
- Public verification endpoint is explicitly unauthenticated and rate limited.
- Configurable rate limits for login, public verification and backend requests.
- Input validation and consistent error handling; no stack traces exposed to clients.
- Ledger integrity detects tampering by recomputing the hash chain on demand.
- Audit logging captures sensitive operations for investigation.

Review [Security Documentation](docs/SECURITY_DOCUMENTATION.md) before production use. Replace the
default `JWT_SECRET`, database credentials and bootstrap password, and restrict
`CORS_ALLOWED_ORIGINS`.

## Deployment

```mermaid
flowchart TB
    subgraph Host["Docker Host"]
        FE[nginx:80<br/>React build]
        BE[backend:8080<br/>Spring Boot jar]
        DB[(postgres:16<br/>volume: chainproof-db)]
        FE -->|/api proxy| BE
        BE --> DB
    end
    Client[Client Browser] -->|http://localhost| FE
    CDN[Optional TLS / Reverse Proxy] -.-> FE
```

Build and start:

```bash
cp .env.example .env
docker compose up -d --build
docker compose ps
docker compose logs -f backend
```

Production checklist:

- Set a strong `JWT_SECRET` (minimum 256-bit random value).
- Change `POSTGRES_PASSWORD` and `DATABASE_PASSWORD`.
- Set `CORS_ALLOWED_ORIGINS` to the real frontend origin.
- Set `QR_VERIFY_BASE_URL` to the public verification URL.
- Keep `BOOTSTRAP_DEMO_ENABLED=false`.
- Configure TLS at an upstream reverse proxy or load balancer.

## Troubleshooting

| Symptom | Fix |
| --- | --- |
| Backend not healthy | `docker compose logs backend`; verify Postgres is healthy and `.env` is valid |
| `401` on API calls | Log in again; use `Authorization: Bearer <token>` (login returns `token`) |
| QR verification shows `SUSPICIOUS` | Check `GET /api/blockchain/integrity` and fraud alerts for the product |
| Port 80 or 8080 already in use | Stop the conflicting service or override the published ports |
| Fabric mode fails | Ensure a Fabric network is running and certificate paths are configured |
| Docker build out of disk | Prune unused images/volumes or relocate the Docker data root |

## Documentation

- [System Architecture](docs/SYSTEM_ARCHITECTURE.md)
- [Database Schema](docs/DATABASE_SCHEMA.md)
- [Blockchain Architecture](docs/BLOCKCHAIN_ARCHITECTURE.md)
- [Chaincode Documentation](docs/CHAINCODE_DOCUMENTATION.md)
- [API Documentation](docs/API_DOCUMENTATION.md)
- [Security Documentation](docs/SECURITY_DOCUMENTATION.md)
- [Installation Guide](docs/INSTALLATION_GUIDE.md)
- [Testing Guide](docs/TESTING_GUIDE.md)
- [Fabric Deployment Assets](fabric/README.md)

## License

MIT License. Copyright (c) 2026 **N J Bala Manikantan**.

See [LICENSE](LICENSE) for the full text.
