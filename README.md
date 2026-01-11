# InsureTechX

**Enterprise-grade insurance policy, claims, risk, and payment management platform.**

InsureTechX is a full-stack insurance operations sandbox built with Spring Boot and React. It models the complete insurance lifecycle — customer onboarding, product and coverage configuration, premium quoting, underwriting, policy issuance, claims investigation, settlement, payments, notifications, audit trails, and analytics — behind role-based access control.

> **Simulation notice:** premium calculations, risk scores, and payments are deterministic sandbox models. This project is not an insurer quotation engine and does not move real money.

---

## Table of Contents

- [Overview](#overview)
- [Key Features](#key-features)
- [Architecture](#architecture)
- [Low-Level Design](#low-level-design)
- [Data Model](#data-model)
- [Tech Stack](#tech-stack)
- [Requirements](#requirements)
- [Quick Start — Docker](#quick-start--docker)
- [Local Development](#local-development)
- [Environment Variables](#environment-variables)
- [Demo Accounts](#demo-accounts)
- [API Documentation](#api-documentation)
- [Testing](#testing)
- [Deployment](#deployment)
- [Project Structure](#project-structure)
- [Security and Simulation Notes](#security-and-simulation-notes)
- [Troubleshooting](#troubleshooting)
- [License](#license)
- [Author](#author)

---

## Overview

| Area | Description |
| --- | --- |
| Domain | Insurance policies, claims, underwriting, investigations, payments, risk, analytics |
| Backend | Java 21, Spring Boot 3.3.5, Spring Security, JPA, JWT, Swagger/OpenAPI |
| Frontend | React 19, TypeScript, Vite 8, Chart.js, custom navy/gold/cyan UI |
| Data | H2 in development, PostgreSQL 16 in Docker/production |
| Messaging | Kafka and Redis are optional and disabled by default for local reliability |
| Deployment | Docker Compose for the full stack; GitHub Actions CI and SSH-based VPS deployment |

### Core capabilities

- JWT authentication with role-based authorization.
- Customer self-registration and staff-managed user roles.
- Insurance product and coverage configuration with versioning.
- Deterministic premium quotations with a persisted breakdown.
- Explainable risk assessment rules and advisory scores.
- Policy lifecycle: draft, submission, underwriting, approval, activation, renewal, endorsement, cancellation.
- Claim lifecycle: registration, investigation, document requests, review, approval/rejection, settlement, close.
- Payment, refund, and settlement workflows using a sandbox payment gateway.
- Document upload, checksum verification, review, and download.
- Notifications, audit logs, dashboards, and role-aware analytics.
- Swagger/OpenAPI documentation and integration smoke tests.

---

## Key Features

### Identity and access control

- Stateless JWT access tokens.
- Roles: `SUPER_ADMIN`, `COMPANY_ADMIN`, `MANAGER`, `AGENT`, `UNDERWRITER`, `CLAIMS_OFFICER`, `FINANCE_OFFICER`, `AUDITOR`, `CUSTOMER`.
- Method-level authorization with `@PreAuthorize`.
- Customer data is scoped to the authenticated customer unless a staff role is authorized.
- Password change, user enable/disable, and role assignment endpoints.

### Policy and underwriting

- Product and coverage catalog with version uniqueness.
- Premium quote persistence and customer-scoped history.
- Policy submission, underwriting case creation, risk assessment, approval, rejection, renewal, endorsement, and cancellation.
- Approval can optionally assign an underwriter; rejection and cancellation require a reason.
- Policy history timeline and document attachment.

### Claims and investigation

- Claim registration and customer-scoped claim listing.
- Assignment to claims officers with role validation.
- Investigation checklists, notes, evidence metadata, findings, and decisions.
- Claim timeline visibility rules for customers versus staff.
- Settlement approval and sandbox payment execution.

### Finance and risk

- Premium payments, refunds, and settlement caps.
- Payment reconciliation with validated payment ID lists.
- Customer-scoped premium analytics.
- Configurable risk rules with validated rule definitions.
- Explainable risk assessments; no automatic claim rejection by score alone.

### Operations and observability

- Audit log records for sensitive operations.
- Notification inbox and unread counts.
- Health, info, and metrics actuator endpoints.
- WebSocket/STOMP notifications.
- Responsive dashboards with Chart.js.

---

## Architecture

### High-level architecture

```mermaid
flowchart LR
    subgraph Client["Browser"]
        UI["React + TypeScript SPA"]
    end

    subgraph Edge["Frontend Container"]
        NGINX["Nginx static host + reverse proxy"]
    end

    subgraph API["Backend Container — Spring Boot"]
        SEC["Spring Security / JWT filter"]
        CTRL["REST Controllers"]
        SVC["Domain Services"]
        REPO["Spring Data Repositories"]
        AUDIT["Audit AOP"]
        WS["WebSocket / STOMP"]
    end

    subgraph Data["Data and Infrastructure"]
        PG[("PostgreSQL 16")]
        REDIS[("Redis 7 — optional")]
        KAFKA["Kafka — optional"]
    end

    UI -->|HTTPS| NGINX
    NGINX -->|"/api, /ws"| SEC
    SEC --> CTRL
    CTRL --> SVC
    SVC --> REPO
    SVC --> AUDIT
    SVC --> WS
    REPO --> PG
    SVC -. optional .-> REDIS
    SVC -. optional .-> KAFKA
```

### Deployment topology

```mermaid
flowchart TB
    DEV["Developer push"] --> GH["GitHub repository"]
    GH --> CI["GitHub Actions CI<br/>backend tests + frontend build"]
    GH --> DEPLOY["GitHub Actions deploy<br/>SSH to VPS"]
    DEPLOY --> VPS["VPS / Cloud VM"]

    subgraph VPS["Docker Compose stack"]
        FE["frontend :80 / :5173<br/>Nginx"]
        BE["backend :8080<br/>Spring Boot"]
        DB[("postgres :5432")]
        RD[("redis :6379")]
        KF["kafka :9092"]
        FE -->|"/api proxy"| BE
        BE --> DB
        BE -. optional .-> RD
        BE -. optional .-> KF
    end

    USER["Internet users"] -->|"HTTPS :443"| FE
```

### Request flow — authenticated API call

```mermaid
sequenceDiagram
    autonumber
    participant U as User
    participant UI as React SPA
    participant N as Nginx
    participant F as JWT Filter
    participant C as Controller
    participant S as Service
    participant R as Repository
    participant DB as PostgreSQL

    U->>UI: Sign in
    UI->>N: POST /api/auth/login
    N->>C: Proxy request
    C->>S: Authenticate credentials
    S->>R: Load user
    R->>DB: SELECT user
    DB-->>R: User row
    R-->>S: User
    S-->>C: Signed JWT
    C-->>UI: accessToken
    UI->>N: GET /api/policies (Bearer token)
    N->>F: Proxy request
    F->>F: Validate JWT + roles
    F->>C: Authorized request
    C->>S: Business operation
    S->>R: Query/update
    R->>DB: SQL
    DB-->>R: Result
    R-->>S: Entity
    S-->>C: DTO
    C-->>UI: JSON response
```

---

## Low-Level Design

### Backend layering

```mermaid
flowchart TB
    subgraph Presentation
        CONTROLLERS["Controllers<br/>REST + validation"]
        DTO["DTOs / records<br/>request and response contracts"]
    end

    subgraph Application
        SERVICES["Services<br/>transactions, authorization, business rules"]
        ENGINES["PremiumEngine + RiskEngine<br/>deterministic domain logic"]
    end

    subgraph Domain
        ENTITIES["JPA entities<br/>User, Customer, Policy, Claim, Payment, ..."]
        ENUMS["Enums<br/>Role, statuses, types"]
    end

    subgraph Infrastructure
        REPOS["Repositories"]
        SECURITY["JWT + Spring Security"]
        AUDITLOG["@Audited + AOP"]
        MESSAGING["Kafka / Redis / WebSocket"]
    end

    CONTROLLERS --> DTO
    CONTROLLERS --> SERVICES
    SERVICES --> ENGINES
    SERVICES --> ENTITIES
    SERVICES --> REPOS
    SERVICES --> AUDITLOG
    SERVICES --> MESSAGING
    SECURITY --> CONTROLLERS
    REPOS --> ENTITIES
```

### Policy lifecycle

```mermaid
flowchart LR
    DRAFT["DRAFT"] --> SUBMITTED["SUBMITTED"]
    SUBMITTED --> UNDERWRITING["UNDERWRITING"]
    UNDERWRITING --> APPROVED["APPROVED"]
    UNDERWRITING --> REJECTED["REJECTED"]
    APPROVED --> ACTIVE["ACTIVE"]
    ACTIVE --> RENEWED["RENEWED"]
    ACTIVE --> ENDORSED["ENDORSED"]
    ACTIVE --> CANCELLED["CANCELLED"]
    ACTIVE --> EXPIRED["EXPIRED"]
```

### Claim lifecycle

```mermaid
flowchart LR
    SUBMITTED["SUBMITTED"] --> REGISTERED["REGISTERED"]
    REGISTERED --> UNDER_INVESTIGATION["UNDER_INVESTIGATION"]
    UNDER_INVESTIGATION --> DOCUMENTS_REQUESTED["DOCUMENTS_REQUESTED"]
    DOCUMENTS_REQUESTED --> DOCUMENTS_RECEIVED["DOCUMENTS_RECEIVED"]
    DOCUMENTS_RECEIVED --> UNDER_REVIEW["UNDER_REVIEW"]
    UNDER_REVIEW --> APPROVED["APPROVED"]
    UNDER_REVIEW --> REJECTED["REJECTED"]
    APPROVED --> SETTLED["SETTLED"]
    SETTLED --> CLOSED["CLOSED"]
    REJECTED --> CLOSED
```

### Premium and risk flow

```mermaid
flowchart LR
    REQ["Quote request<br/>product + customer + coverage"] --> VALIDATE["Validate inputs"]
    VALIDATE --> BASE["Base premium"]
    BASE --> FACTORS["Age / coverage / term / risk factors"]
    FACTORS --> OUTPUT["Premium quote breakdown"]
    OUTPUT --> SAVE[("premium_quotes")]
    SAVE --> POLICY["Policy proposal"]
    POLICY --> RISK["Risk assessment"]
    RISK --> RULES["Configured risk rules"]
    RULES --> SCORE["Explainable advisory score"]
    SCORE --> CASE["Underwriting case"]
```

---

## Data Model

```mermaid
erDiagram
    USER ||--o| CUSTOMER : "customer profile"
    USER ||--o{ NOTIFICATION : receives
    USER ||--o{ AUDIT_LOG : performs

    CUSTOMER ||--o{ POLICY : owns
    CUSTOMER ||--o{ CLAIM : files
    CUSTOMER ||--o{ DOCUMENT : uploads
    CUSTOMER ||--o{ PREMIUM_QUOTE : requests

    INSURANCE_PRODUCT ||--o{ COVERAGE : includes
    INSURANCE_PRODUCT ||--o{ POLICY : "issued as"
    INSURANCE_PRODUCT ||--o{ PREMIUM_QUOTE : "priced by"

    POLICY ||--o{ POLICY_HISTORY : "timeline"
    POLICY ||--o{ UNDERWRITING_CASE : "reviewed by"
    POLICY ||--o{ PAYMENT : "premium payments"
    POLICY ||--o{ DOCUMENT : "attached to"

    UNDERWRITING_CASE ||--o{ UNDERWRITING_NOTE : contains

    CLAIM ||--o{ CLAIM_TIMELINE : "audit timeline"
    CLAIM ||--o{ INVESTIGATION : "investigated by"
    CLAIM ||--o{ PAYMENT : "settled by"
    CLAIM ||--o{ DOCUMENT : "supports"

    INVESTIGATION ||--o{ CHECKLIST_ITEM : contains
    INVESTIGATION ||--o{ INVESTIGATION_NOTE : contains

    PAYMENT ||--o| REFUND : "may have"
    PAYMENT ||--o| SETTLEMENT : "may have"

    RISK_RULE ||--o{ RISK_ASSESSMENT : "evaluated by"
```

---

## Tech Stack

| Layer | Technologies |
| --- | --- |
| Backend | Java 21, Spring Boot 3.3.5, Spring Web, Spring Security, Spring Data JPA, Bean Validation |
| Auth | JWT (`jjwt` 0.12.6), role-based access control |
| API docs | Springdoc OpenAPI 2.6.0, Swagger UI |
| Persistence | H2 (dev), PostgreSQL 16 (Docker/prod), Hibernate |
| Messaging | Kafka, Redis, WebSocket/STOMP (optional) |
| Observability | Spring Boot Actuator, audit AOP |
| Frontend | React 19, TypeScript, Vite 8, Chart.js, React Router, Axios, STOMP/SockJS |
| Testing | JUnit 5, Spring Boot Test, MockMvc, Testcontainers |
| Infrastructure | Docker, Docker Compose, Nginx |
| CI/CD | GitHub Actions |

---

## Requirements

### Minimum versions

| Requirement | Version |
| --- | --- |
| Java JDK | 21 |
| Maven | 3.9+ |
| Node.js | 20+ |
| npm | 10+ |
| Git | 2.40+ |
| Docker Engine | 24+ |
| Docker Compose | v2.20+ |
| PostgreSQL | 16 (only when not using H2) |
| Redis | 7 (optional) |
| Kafka | 7.6-compatible (optional) |

### Hardware

- 4 GB RAM minimum.
- 8 GB RAM recommended for the full Docker stack.
- 2 GB free disk space for images, dependencies, and build output.

### Ports

| Port | Service |
| --- | --- |
| `8080` | Backend API |
| `5173` | Frontend (default host port; container serves port 80) |
| `5432` | PostgreSQL (bound to localhost by default) |
| `6379` | Redis (bound to localhost by default) |
| `9092` | Kafka (internal Docker network only by default) |

### Install commands

**Windows (PowerShell)**

```powershell
winget install EclipseAdoptium.Temurin.21.JDK
winget install Apache.Maven
winget install OpenJS.NodeJS.LTS
winget install Docker.DockerDesktop
winget install Git.Git
```

**Ubuntu / Debian**

```bash
sudo apt update
sudo apt install -y openjdk-21-jdk maven git curl
curl -fsSL https://deb.nodesource.com/setup_20.x | sudo -E bash -
sudo apt install -y nodejs
sudo apt install -y docker.io docker-compose-v2
sudo usermod -aG docker "$USER"
```

**macOS (Homebrew)**

```bash
brew install openjdk@21 maven node git
brew install --cask docker
```

Verify the installation:

```bash
java -version
mvn -version
node --version
npm --version
docker --version
docker compose version
```

---

## Quick Start — Docker

The recommended way to run the complete stack is Docker Compose.

```bash
git clone https://github.com/Njbalamani/INSURE-TECHX.git
cd INSURE-TECHX/Insure-TechX
cp .env.example .env
```

Edit `.env` and set at least:

```dotenv
JWT_SECRET=replace-with-a-long-random-secret-at-least-32-bytes
DB_PASSWORD=replace-with-a-strong-database-password
CORS_ALLOWED_ORIGINS=http://localhost:5173
```

Start the full stack:

```bash
docker compose -f docker/docker-compose.yml --env-file .env up -d --build
```

Open:

- Frontend: <http://localhost:5173>
- Backend API: <http://localhost:8080/api>
- Swagger UI: <http://localhost:8080/swagger-ui.html>
- Health: <http://localhost:8080/actuator/health>

Useful Docker commands:

```bash
# Follow logs
docker compose -f docker/docker-compose.yml --env-file .env logs -f

# Stop the stack
docker compose -f docker/docker-compose.yml --env-file .env down

# Stop and remove database volume (destructive)
docker compose -f docker/docker-compose.yml --env-file .env down -v
```

---

## Local Development

### Backend (H2, no external database)

Windows PowerShell:

```powershell
cd Insure-TechX/backend
mvn spring-boot:run
```

Linux/macOS:

```bash
cd Insure-TechX/backend
mvn spring-boot:run
```

The default profile uses an in-memory H2 database and seeds demo users. H2 console: <http://localhost:8080/h2-console>.

### Frontend

```bash
cd Insure-TechX/frontend
npm install
npm run dev
```

The Vite dev server proxies `/api` and `/ws` to `http://localhost:8080`.

### Useful frontend commands

```bash
npm run lint
npm run build
npm run preview
```

### Backend tests

```bash
cd Insure-TechX/backend
mvn -q -Dtest=SmokeApiTest test
```

### Build production artifacts

```bash
cd Insure-TechX/backend
mvn -DskipTests package

cd Insure-TechX/frontend
npm ci
npm run build
```

---

## Environment Variables

| Variable | Default | Required | Purpose |
| --- | --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | `dev` | Docker: yes | `dev`, `docker`, or `prod` |
| `DB_HOST` | `postgres` in Docker | Docker/prod | PostgreSQL host |
| `DB_PORT` | `5432` | No | PostgreSQL port |
| `DB_NAME` | `insuretechx` | No | Database name |
| `DB_USER` | `insuretechx` | No | Database user |
| `DB_PASSWORD` | `insuretechx` | Production: yes | Database password |
| `JWT_SECRET` | Development default | Production: yes | JWT signing secret, 32+ bytes |
| `CORS_ALLOWED_ORIGINS` | Local Vite URLs | Production: yes | Comma-separated allowed origins |
| `KAFKA_ENABLED` | `false` | No | Enable Kafka messaging |
| `KAFKA_BOOTSTRAP_SERVERS` | `localhost:9092` | If Kafka enabled | Kafka brokers |
| `REDIS_ENABLED` | `false` | No | Enable Redis usage and health check |
| `REDIS_HOST` | `localhost` | If Redis enabled | Redis host |
| `REDIS_PORT` | `6379` | No | Redis port |
| `SEED_ENABLED` | `true` | No | Seed demo data on startup |
| `BACKEND_PORT` | `8080` | No | Host port for backend |
| `FRONTEND_PORT` | `5173` | No | Host port for frontend |

Never commit `.env` or production secrets. Use `.env.example` as the documented template.

---

## Demo Accounts

All demo users share the password:

```text
Password123!
```

| Username | Role | Typical use |
| --- | --- | --- |
| `superadmin` | `SUPER_ADMIN` | Full platform administration |
| `admin` | `COMPANY_ADMIN` | Company administration |
| `manager` | `MANAGER` | Operational management |
| `agent` | `AGENT` | Customer and policy servicing |
| `underwriter` | `UNDERWRITER` | Underwriting decisions |
| `claims` | `CLAIMS_OFFICER` | Claims processing |
| `finance` | `FINANCE_OFFICER` | Payments and settlements |
| `auditor` | `AUDITOR` | Read-only audit access |
| `customer` | `CUSTOMER` | Customer self-service |

> Demo accounts are for local evaluation only. Disable or rotate them before exposing the platform publicly.

---

## API Documentation

| Resource | URL |
| --- | --- |
| Swagger UI | `http://localhost:8080/swagger-ui.html` |
| OpenAPI JSON | `http://localhost:8080/v3/api-docs` |
| API guide | [`docs/API.md`](Insure-TechX/docs/API.md) |
| API examples | [`docs/API_EXAMPLES.md`](Insure-TechX/docs/API_EXAMPLES.md) |

Authentication:

```bash
curl -X POST http://localhost:8080/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"Password123!"}'
```

Use the returned token:

```bash
curl http://localhost:8080/api/auth/me \
  -H "Authorization: Bearer <accessToken>"
```

---

## Testing

### Backend

```bash
cd Insure-TechX/backend
mvn test
```

Focused smoke suite:

```bash
mvn -q -Dtest=SmokeApiTest test
```

The smoke suite exercises authentication, role restrictions, validation errors, document upload rules, ownership checks, policy/claim flows, and core API contracts.

### Frontend

```bash
cd Insure-TechX/frontend
npm run lint
npm run build
```

### Docker configuration check

```bash
cd Insure-TechX
docker compose -f docker/docker-compose.yml --env-file .env config
```

---

## Deployment

### Option 1 — Docker Compose on a VPS (recommended)

1. Provision an Ubuntu VPS with Docker and Docker Compose.
2. Point a domain at the VPS (optional but recommended).
3. Clone the repository and create the environment file:

```bash
git clone https://github.com/Njbalamani/INSURE-TECHX.git
cd INSURE-TECHX/Insure-TechX
cp .env.example .env
nano .env
```

4. Set production values:

```dotenv
SPRING_PROFILES_ACTIVE=docker
DB_NAME=insuretechx
DB_USER=insuretechx
DB_PASSWORD=<strong-password>
JWT_SECRET=<random-secret-at-least-32-bytes>
CORS_ALLOWED_ORIGINS=https://your-domain.example
FRONTEND_PORT=80
BACKEND_PORT=8080
SEED_ENABLED=false
KAFKA_ENABLED=false
REDIS_ENABLED=false
```

5. Build and start:

```bash
docker compose -f docker/docker-compose.yml --env-file .env up -d --build
```

6. Verify:

```bash
docker compose -f docker/docker-compose.yml --env-file .env ps
curl -fsS http://localhost:8080/actuator/health
```

7. Add HTTPS with a reverse proxy such as Caddy, Nginx Proxy Manager, or Traefik. The frontend Nginx container proxies `/api` and `/ws` to the backend.

### Option 2 — GitHub Actions SSH deployment

The workflow [`.github/workflows/deploy.yml`](.github/workflows/deploy.yml) deploys on pushes to `main` or `master`, or manually from the Actions tab.

Add these as repository secrets in **GitHub → Settings → Secrets and variables → Actions**, or as secrets on the `production` environment. The preflight job uses the `production` environment so both repository and environment secrets work:

| Secret | Required | Purpose |
| --- | --- | --- |
| `VPS_HOST` | Yes | VPS public IP address or hostname |
| `VPS_USERNAME` | Yes | SSH login username |
| `VPS_SSH_PRIVATE_KEY` | Yes | Full SSH private key with deploy access (not the `.pub` file) |
| `VPS_PORT` | No | SSH port; defaults to `22` |
| `VPS_DEPLOY_PATH` | No | Deployment directory; defaults to `/opt/insuretechx` |
| `JWT_SECRET` | Yes | Production JWT secret |
| `DB_PASSWORD` | Yes | PostgreSQL password |
| `CORS_ALLOWED_ORIGINS` | Yes | Public frontend origin(s) |
| `GH_TOKEN` | No | GitHub token only if the repository is private |

The workflow validates the required secrets **before** calling `appleboy/ssh-action`. If any are missing, preflight emits a warning and the deployment job is skipped, so the SSH action is never called with an empty host. Secret values are never printed. Once configured, it clones or updates the repository on the server, writes the runtime `.env` inside `Insure-TechX/`, and runs Docker Compose with `--build`.

> The app lives in the `Insure-TechX/` folder of the repository; workflows and Docker commands use that path.

### Production checklist

- [ ] Set a strong `JWT_SECRET` (32+ random bytes).
- [ ] Set a strong `DB_PASSWORD`.
- [ ] Restrict `CORS_ALLOWED_ORIGINS` to the real frontend domain.
- [ ] Set `SEED_ENABLED=false` after initial setup.
- [ ] Do not expose PostgreSQL, Redis, or Kafka ports publicly.
- [ ] Put HTTPS in front of the frontend.
- [ ] Configure backups for the PostgreSQL volume.
- [ ] Review actuator exposure and logs.
- [ ] Rotate demo passwords or disable demo accounts.

---

## Project Structure

```text
INSURE-TECHX/
├── .github/
│   └── workflows/
│       ├── ci.yml
│       └── deploy.yml
├── Insure-TechX/
│   ├── backend/
│   │   ├── src/
│   │   │   ├── main/java/com/insuretechx/
│   │   │   │   ├── analytics/
│   │   │   │   ├── audit/
│   │   │   │   ├── claims/
│   │   │   │   ├── common/
│   │   │   │   ├── config/
│   │   │   │   ├── customer/
│   │   │   │   ├── document/
│   │   │   │   ├── identity/
│   │   │   │   ├── investigation/
│   │   │   │   ├── notification/
│   │   │   │   ├── payment/
│   │   │   │   ├── policy/
│   │   │   │   ├── premium/
│   │   │   │   ├── product/
│   │   │   │   ├── risk/
│   │   │   │   └── underwriting/
│   │   │   └── main/resources/application.yml
│   │   ├── Dockerfile
│   │   └── pom.xml
│   ├── database/
│   │   ├── migrations/001_schema.sql
│   │   └── seeds/001_demo_seed.sql
│   ├── docker/
│   │   └── docker-compose.yml
│   ├── docs/
│   │   ├── API.md
│   │   ├── API_EXAMPLES.md
│   │   └── ARCHITECTURE.md
│   ├── frontend/
│   │   ├── src/
│   │   ├── Dockerfile
│   │   ├── nginx.conf
│   │   ├── package.json
│   │   └── vite.config.ts
│   └── .env.example
├── .gitignore
├── LICENSE
└── README.md
```

---

## Security and Simulation Notes

- **No real payments:** `SandboxPaymentGateway` simulates payment outcomes. No bank transfer or card processing occurs.
- **Advisory risk engine:** risk assessments are explainable and advisory. The platform does not automatically reject claims from a score alone.
- **Deterministic pricing:** premium outputs are generated by a deterministic simulation model and are not real insurer quotations.
- **Demo data:** seeded users and records are for development only. Disable seeding in production.
- **Secrets:** never commit `.env` files, JWT secrets, database passwords, or private keys.
- **Transport:** use HTTPS in production. The included Nginx container terminates plain HTTP and should sit behind an HTTPS reverse proxy or load balancer.
- **Database:** PostgreSQL is preferred for production. H2 is intended for local development only.
- **Authorization:** customer-facing endpoints enforce ownership; staff endpoints use role checks. Review access rules before adding integrations.

---

## Troubleshooting

| Problem | Resolution |
| --- | --- |
| Deploy is skipped with `VPS_HOST is not configured` | Add the required `VPS_HOST`, `VPS_USERNAME`, and `VPS_SSH_PRIVATE_KEY` repository secrets, then rerun the workflow. `VPS_PORT` is optional and defaults to `22`. |
| Backend fails to start in Docker | Check `DB_PASSWORD`, `DB_HOST`, and `docker compose ... logs backend`. Ensure PostgreSQL is healthy. |
| `JWT_SECRET` is too short | Use a random secret of at least 32 bytes. |
| Frontend loads but API calls fail | Confirm backend is running on `8080` and Nginx proxies `/api` to `backend:8080`. |
| CORS error in the browser | Add the frontend origin to `CORS_ALLOWED_ORIGINS`. |
| H2 console inaccessible | Use the `dev` profile; H2 console is only enabled there. |
| Redis health is down | Set `REDIS_ENABLED=false` if Redis is not part of your deployment. |
| Port already in use | Change `BACKEND_PORT` or `FRONTEND_PORT` in `.env`. |
| Maven not found on Windows | Install Maven or use the Maven binary path configured on your machine. |
| Docker build is slow | Re-run with cached layers; backend and frontend builds are multi-stage. |

---

## License

This project is licensed under the **MIT License**.

Copyright © 2026 **N J Bala Manikantan**.

See [LICENSE](LICENSE) for the full license text.

---

## Author

**N J Bala Manikantan**

- GitHub: [@Njbalamani](https://github.com/Njbalamani)
- Repository: [Njbalamani/INSURE-TECHX](https://github.com/Njbalamani/INSURE-TECHX)

If this project helps you, consider starring the repository.
