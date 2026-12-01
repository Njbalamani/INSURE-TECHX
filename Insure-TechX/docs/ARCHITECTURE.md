# InsureTechX Architecture

## Overview
Layered monolith (modular packages) for enterprise insurance simulation.

## Backend (`backend/`, Spring Boot 3.3.5, Java 21)
- **Layers**: `controller -> service -> repository -> entity`, DTOs for API boundaries, `common` for errors/response/audit base.
- **Security**: Stateless JWT (`JwtService`, `JwtAuthenticationFilter`), RBAC via `Role` enum + `@PreAuthorize`. CORS configurable.
- **Modules**: identity, customer, document, product/coverage, premium, risk, policy, underwriting, claim, investigation, payment, notification, analytics, audit, config.
- **Data**: JPA/Hibernate. Dev default H2; docker/prod PostgreSQL. `BigDecimal` for money. `BaseEntity` adds id/version/timestamps.
- **Messaging/Cache**: Kafka/Redis optional, guarded by `insuretechx.messaging.kafka-enabled/redis-enabled`. WebSocket STOMP `/ws`.
- **Audit**: `@Audited` + AOP writes `audit_logs`.
- **Rules**: Premium engine deterministic simulation; risk engine explainable/advisory (no auto claim rejection by score); payments sandbox-only (`SandboxPaymentGateway`).

## Frontend (`frontend/`, React + TypeScript, Vite)
- Vite dev proxy `/api`, `/ws` to backend. Axios interceptor injects JWT.
- Auth context + guarded routes; role-aware shell; Chart.js dashboards; table views for core modules.
- Design: navy/gold/cyan, glassmorphism, no Bootstrap.

## Infrastructure
- `docker/docker-compose.yml`: Postgres, Redis, Zookeeper, Kafka, backend, frontend(Nginx).
- `database/migrations/001_schema.sql`: core PostgreSQL schema.

## Key Domain Flows
- **Policy**: draft/submit -> underwriting case -> risk assessment -> approve/activate/reject -> renew/endorse/cancel.
- **Claim**: submit/register -> investigation/checklist -> review/approve/reject -> settlement/payment sandbox -> close.
- **Premium/Risk**: deterministic quote breakdown persisted as `premium_quotes`; configurable `risk_rules` produce explainable `risk_assessments`.
