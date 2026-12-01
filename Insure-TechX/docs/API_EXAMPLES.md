# InsureTechX - API Quick Examples

Base: `http://localhost:8080/api`, `Authorization: Bearer <token>`

## Login
```bash
curl -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" \
  -d '{"username":"admin","password":"Password123!"}'
```

## Create policy
```bash
curl -X POST http://localhost:8080/api/policies -H "Authorization: Bearer $T" -H "Content-Type: application/json" \
  -d '{"productId":1,"customerId":1,"sumInsured":100000,"termMonths":12,"coverageIds":[],"notes":"demo"}'
```

## Submit/approve policy
`PATCH /api/policies/{id}/submit`, `PATCH /api/policies/{id}/review`, `PATCH /api/policies/{id}/approve` (body optional for `/review` and `/approve`; approve accepts `{"notes":"...","underwriterId":2}`).
Reject and cancel require a reason: `PATCH /api/policies/{id}/reject` or `/cancel` with `{"reason":"..."}`.

## Submit claim
```bash
curl -X POST http://localhost:8080/api/claims -H "Authorization: Bearer $T" -H "Content-Type: application/json" \
  -d '{"policyId":1,"claimCategory":"ACCIDENT","incidentDate":"2026-12-01","incidentLocation":"Pune","description":"demo","amountClaimed":1000}'
```

## Claim decisions
- Approve: `PATCH /api/claims/{id}/approve` with `{"approvedAmount":900,"reason":"ok"}`
- Reject: `PATCH /api/claims/{id}/reject` with `{"reason":"not covered"}`
- Settle: `PATCH /api/claims/{id}/settle` (no body)
- Close: `PATCH /api/claims/{id}/close` (no body)

## Risk assess (flat context)
```bash
curl -X POST http://localhost:8080/api/risk/assess -H "Authorization: Bearer $T" -H "Content-Type: application/json" \
  -d '{"entityType":"POLICY","entityId":1,"claimCount12m":0,"duplicateClaimIndicator":false,"claimAmount":0,"policySumInsured":100000,"customerAge":35,"missingDocuments":0,"daysToExpiry":365,"priorRejections":0,"manualReviewFlag":false}'
```

## Premium quote
`POST /api/premium/quote` with `{productId, customerId?, coverageIds?[], sumInsured, termMonths, customerAge?, discountPercent?, taxPercent?, riskMultiplier?, renewal?}`.

## Payments (sandbox)
`POST /api/payments/premium` with `{policyId, amount, method?, remarks?}`.
Settlements: `POST /api/payments/settlements` with `{claimId, amount, notes?}`, then `PATCH /api/payments/settlements/{id}/approve` and `POST /api/payments/settlements/{id}/pay`.
Refunds: `POST /api/payments/{id}/refund` with `{amount, reason?}`.
Reconcile: `POST /api/payments/reconcile` with `{"paymentIds":[1,2]}`.

## Documents
```bash
curl -X POST http://localhost:8080/api/documents/upload -H "Authorization: Bearer $T" \
  -F "file=@proof.pdf" -F "ownerType=POLICY" -F "ownerId=1" -F "category=POLICY_DOCUMENT"
```
List with `GET /api/documents?ownerType=POLICY&ownerId=1`, download with `GET /api/documents/{id}/download`.

For complete schema see Swagger: `/swagger-ui.html` and `/v3/api-docs`.
