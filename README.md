# ChainProof Supply Chain Traceability Platform

[![Java](https://img.shields.io/badge/Java-21-orange?logo=openjdk&logoColor=white)](https://openjdk.org/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.5-6DB33F?logo=springboot&logoColor=white)](https://spring.io/projects/spring-boot)
[![React](https://img.shields.io/badge/React-18-61DAFB?logo=react&logoColor=black)](https://react.dev/)
[![PostgreSQL](https://img.shields.io/badge/PostgreSQL-16-4169E1?logo=postgresql&logoColor=white)](https://www.postgresql.org/)
[![Docker](https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white)](https://docs.docker.com/compose/)
[![Go](https://img.shields.io/badge/Go-1.27-00ADD8?logo=go&logoColor=white)](https://go.dev/)
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)

A full-stack supply chain traceability platform that records product movement on a tamper-evident
ledger, verifies products through QR codes, and surfaces fraud risk through automated integrity
checks and analytics.

The application lives in [`Chain-Proof-Supply/`](Chain-Proof-Supply/). Start with the
[project README](Chain-Proof-Supply/README.md) for full setup, architecture, API and deployment
details.

---

## Table of Contents

| # | Section | What you will find |
| :---: | --- | --- |
| 1 | [Highlights](#highlights) | Platform capabilities at a glance |
| 2 | [Architecture](#architecture) | System topology and component diagram |
| 3 | [Supply Chain Flow](#supply-chain-flow) | End-to-end lifecycle and verification flow |
| 4 | [Quick Start](#quick-start) | Docker and local development setup |
| 5 | [Demo Accounts](#demo-accounts) | Seeded users for every role |
| 6 | [Repository Layout](#repository-layout) | Folder structure and module ownership |
| 7 | [Verification Status](#verification-status) | Test, smoke and build results |
| 8 | [Documentation](#documentation) | Architecture, API, database and testing guides |
| 9 | [License](#license) | MIT license and attribution |

<p align="right"><sub><a href="#chainproof-supply-chain-traceability-platform">Back to top</a></sub></p>

## Highlights

| Area | Capability |
| --- | --- |
| Traceability | Product registration, batch and serial tracking, custody transfers, lifecycle events |
| Ledger | Simulated SHA-256 hash chain by default; optional Hyperledger Fabric Gateway mode |
| Verification | QR codes with public product verification and tamper/suspicion scoring |
| Fraud Detection | Integrity checks, risk scoring, alert lifecycle and dashboard summaries |
| Operations | Shipments and tracking events, suppliers, raw materials, purchase orders, warehouses |
| Security | JWT authentication, role and organization authorization, rate limiting, audit logs |
| Analytics | Dashboard metrics, stage distribution, risk summaries and operational insights |
| Deployment | Docker Compose stack (PostgreSQL + backend + nginx-served SPA), dev H2 profile |

## Architecture

```mermaid
flowchart LR
    U[Browser / Mobile] --> FE[React + TypeScript SPA]
    FE -->|/api via nginx| BE[Spring Boot 3 REST API]
    BE --> SEC[JWT Security & RBAC]
    BE --> PG[(PostgreSQL 16)]
    BE --> LEDGER{Blockchain Mode}
    LEDGER -->|simulated| SIM[Simulated SHA-256 Ledger]
    LEDGER -->|fabric| GW[Fabric Gateway Adapter]
    GW --> CC[Go Chaincode]
    BE --> QR[QR Verification Service]
    BE --> FRAUD[Fraud Detection & Risk Scoring]
    BE --> AUDIT[Audit Logging]
    BE --> OBS[Actuator Health & Metrics]
```

## Supply Chain Flow

```mermaid
flowchart LR
    A[Raw Material Procurement] --> B[Manufacturing]
    B --> C[Quality Inspection]
    C --> D[Distribution]
    D --> E[Warehousing]
    E --> F[Retail]
    F --> G[Consumer Verification]
    G --> H{Atomic Hash-Chain Valid?}
    H -->|Yes| I[AUTHENTIC]
    H -->|No or Risk >= 50| J[SUSPICIOUS]
```

## Quick Start

### Option 1 - Docker Compose (recommended)

```bash
git clone https://github.com/Njbalamani/CHAIN-PROOF-SUPPLY.git
cd CHAIN-PROOF-SUPPLY/Chain-Proof-Supply
cp .env.example .env
docker compose up -d --build
```

| Service | URL |
| --- | --- |
| Web application | http://localhost |
| REST API | http://localhost:8080/api |
| Health check | http://localhost:8080/actuator/health |
| PostgreSQL | localhost:5432 |

### Option 2 - Local development

```bash
# Backend (dev profile, in-memory H2)
cd Chain-Proof-Supply/backend
mvn spring-boot:run -Dspring-boot.run.profiles=dev

# Frontend (new terminal)
cd Chain-Proof-Supply/frontend
npm ci
npm run dev
```

Frontend: http://localhost:5173 - API: http://localhost:8080/api

### Requirements

| Tool | Version |
| --- | --- |
| JDK | 21+ |
| Maven | 3.9+ |
| Node.js / npm | 20+ / 10+ |
| PostgreSQL | 16 (Docker image provided) |
| Docker Desktop + Compose | Latest |
| Go | 1.26+ (chaincode only) |

## Demo Accounts

| Role | Email | Password |
| --- | --- | --- |
| Platform admin | admin@chainproof.io | Admin@12345 |
| Manufacturer | maker@chainproof.io | Demo@12345 |
| Warehouse | warehouse@chainproof.io | Demo@12345 |
| Distributor | distributor@chainproof.io | Demo@12345 |
| Retailer | retailer@chainproof.io | Demo@12345 |
| Supplier | supplier@chainproof.io | Demo@12345 |

> Demo data is enabled with `BOOTSTRAP_DEMO_ENABLED=true` for local/demo environments.

## Repository Layout

```text
CHAIN-PROOF-SUPPLY/
|-- README.md                  # Repository landing page
|-- LICENSE                    # MIT license (N J Bala Manikantan)
`-- Chain-Proof-Supply/        # Application root
    |-- backend/               # Spring Boot API, tests, Flyway migrations
    |-- frontend/              # React + TypeScript SPA (Vite)
    |-- chaincode/             # Go Hyperledger Fabric smart contract
    |-- fabric/                # Fabric network / deployment assets
    |-- docs/                  # Architecture, API, database, security, testing docs
    |-- scripts/               # Start, build, test and verification scripts
    |-- docker-compose.yml
    |-- .env.example
    `-- README.md              # Detailed project documentation
```

## Verification Status

- Backend integration tests: **6/6 passing** (auth/RBAC, full product lifecycle, logistics).
- Runtime API smoke suite: **78/78 checks passing** against the production profile and PostgreSQL.
- Frontend: TypeScript typecheck and Vite production build pass; SPA served through nginx.
- Ledger: integrity verification reports intact simulated hash chain; public verification resolves
  `AUTHENTIC` for valid products.
- Chaincode: `go build`, `go vet` and `go test` pass with Go 1.27.
- Hyperledger Fabric network deployment is optional and requires a running Fabric network.

## Documentation

| Document | Description |
| --- | --- |
| [Project README](Chain-Proof-Supply/README.md) | Setup, architecture, features, API and deployment |
| [System Architecture](Chain-Proof-Supply/docs/SYSTEM_ARCHITECTURE.md) | Components and runtime topology |
| [Database Schema](Chain-Proof-Supply/docs/DATABASE_SCHEMA.md) | Entities, relationships and migrations |
| [Blockchain Architecture](Chain-Proof-Supply/docs/BLOCKCHAIN_ARCHITECTURE.md) | Ledger design and verification |
| [Chaincode Documentation](Chain-Proof-Supply/docs/CHAINCODE_DOCUMENTATION.md) | Go smart contract reference |
| [API Documentation](Chain-Proof-Supply/docs/API_DOCUMENTATION.md) | REST endpoints and payloads |
| [Security](Chain-Proof-Supply/docs/SECURITY_DOCUMENTATION.md) | Auth, RBAC and hardening |
| [Installation Guide](Chain-Proof-Supply/docs/INSTALLATION_GUIDE.md) | Environment setup |
| [Testing Guide](Chain-Proof-Supply/docs/TESTING_GUIDE.md) | Test strategy and results |

## License

MIT License. Copyright (c) 2026 **N J Bala Manikantan**.

See [LICENSE](LICENSE) for the full text.
