# InsureTechX API Guide (high level)

Base URL: `http://localhost:8080/api` (dev). Swagger UI: `/swagger-ui.html`, OpenAPI: `/v3/api-docs`.

Auth: `POST /api/auth/login` with `{ "username","password" }` returns `data.accessToken` (type `Bearer`).
Public customer self-registration: `POST /api/auth/register/customer`. Admin-only user creation: `POST /api/auth/register`.
Other identity endpoints: `/auth/me`, `/auth/change-password`, `/auth/users`, `/auth/users/{id}/roles`, `/auth/users/{id}/enabled`.

Key areas:
- Products: `/products` (CRUD), `/products/catalog`, `/products/type/{type}`. A product is versioned; `(code, productVersion)` must be unique.
- Premium: `POST /premium/quote`, `GET /premium/quotes`.
- Policies: `/policies`, `/policies/mine`, `/policies/{id}`, `/policies/{id}/history`; actions `PATCH /{id}/submit|review|approve|reject|cancel`, `POST /{id}/renew|document`.
- Underwriting: `/underwriting`, `/underwriting/policy/{policyId}/open`; actions `PATCH /{id}/assign|start-review|documents|decision`, `POST /{id}/notes`, `GET /{id}/notes`.
- Claims: `/claims`, `/claims/mine`, `/claims/{id}`, `/claims/{id}/timeline`; actions `PATCH /{id}/register|assign|investigate|request-documents|documents-received|review|approve|reject|settle|close`.
- Investigations: `/investigations`, `/investigations/claim/{claimId}/open`; actions `PATCH /{id}/assign|start|checklist/{itemId}|findings|decision`, `GET|POST /{id}/checklist`, `GET|POST /{id}/notes`, `GET /{id}/evidence`.
- Risk: `/risk/rules` (GET/POST), `POST /risk/assess` (flat `RiskContext` body), `GET /risk/assessments/{entityType}/{entityId}`.
- Payments: `GET /payments`, `/payments/customer/{customerId}`, `/payments/policy/{policyId}`, `/payments/claim/{claimId}`; `POST /payments/premium`; settlements via `GET|POST /payments/settlements`, `PATCH /payments/settlements/{id}/approve`, `POST /payments/settlements/{id}/pay`; refunds via `GET /payments/refunds`, `POST /payments/{id}/refund`; `POST /payments/reconcile` with `{ "paymentIds": [..] }`.
- Documents: `POST /documents/upload` (multipart: `file`, `ownerType`, `ownerId`, optional `category`, `notes`, `validUntil`), `GET /documents?ownerType=&ownerId=`, `GET /documents/{id}/download`, `PATCH /documents/{id}/review`.
- Customers/Notifications/Audit/Analytics: respective `/api/*` controllers.

Customers can only read/write their own policies, claims, payments and documents; staff access is role-gated via `@PreAuthorize`.
See `GET /v3/api-docs` for full OpenAPI.
