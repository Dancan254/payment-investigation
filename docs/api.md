[← Back to the README](../README.md)

# API guide

## Demo tenants and data

The local profile supplies these development-only tokens:

| Tenant | Bearer token | Seeded account | Customer |
| --- | --- | --- | --- |
| `TENANT_A` | `atlas-assist-tenant-a` | `ACC-1001` | Amina Example |
| `TENANT_B` | `atlas-assist-tenant-b` | `ACC-2001` | Brian Example |

These static tokens demonstrate tenant isolation; they are not a production identity design. Production deployment would replace them with an identity provider and managed secrets.

The tenant always comes from the authenticated token. Clients cannot select a tenant through a request field.

## Endpoints

Open Swagger UI at:

```text
http://localhost:8080/swagger-ui.html
```

Select **Authorize** and enter a token such as `atlas-assist-tenant-a`. Swagger UI supplies the `Bearer` prefix.

The raw OpenAPI document is available at `http://localhost:8080/v3/api-docs`.

| Operation | Success | Main failures |
| --- | --- | --- |
| `GET /api/accounts/{accountNumber}` | `200` | `400`, `401`, `404` |
| `POST /api/payment-investigations` | `201` | `400`, `401`, `404`, `503` |
| `POST /api/support-cases` | `201`; `200` on replay | `400`, `401`, `404`, `409` |
| `GET /api/support-cases/{caseId}` | `200` | `401`, `404` |
| `GET /api/support-cases?page=0&size=20` | `200` | `400`, `401` |
| `POST /api/voice/conversations/{conversationId}/messages` | `200` | `400`, `401` |

Errors use `application/problem+json`. Validation failures include field-specific errors.

## Walk through it

Set the local values once in your shell:

```bash
BASE_URL=http://localhost:8080
TENANT_A=atlas-assist-tenant-a
TENANT_B=atlas-assist-tenant-b
```

### Look up an account

```bash
curl "$BASE_URL/api/accounts/ACC-1001" \
  -H "Authorization: Bearer $TENANT_A"
```

Tenant A receives `200`. Repeating the request as tenant B returns the same `404` as an unknown account:

```bash
curl -i "$BASE_URL/api/accounts/ACC-1001" \
  -H "Authorization: Bearer $TENANT_B"
```

### Investigate a payment

```bash
curl -i -X POST "$BASE_URL/api/payment-investigations" \
  -H "Authorization: Bearer $TENANT_A" \
  -H "Content-Type: application/json" \
  -d '{
    "accountNumber": "ACC-1001",
    "paymentReference": "PAY-APPLIED-TOKEN"
  }'
```

Change only `paymentReference` to exercise the complete rule table:

| Reference | Outcome | Token | Eligible case type | Result |
| --- | --- | --- | --- | --- |
| `PAY-APPLIED-TOKEN` | `APPLIED` | Returned | None | `201` |
| `PAY-APPLIED-NO-TOKEN` | `APPLIED` | Absent | `REVIEW` | `201` |
| `PAY-PENDING` | `PENDING` | Absent | None; wait | `201` |
| `PAY-REVERSED` | `REVERSED` | Absent | `REVIEW` | `201` |
| `PAY-NOT-FOUND` | `NOT_FOUND` | Absent | `MISSING_PAYMENT` | `201` |
| `PAY-PROVIDER-DOWN` | No investigation | Absent | None | `503` |
| Any other reference | `NOT_FOUND` | Absent | `MISSING_PAYMENT` | `201` |

A provider outage is deliberately different from a missing payment: no investigation is persisted when the provider cannot answer.

### Create an eligible support case

First create an eligible investigation:

```bash
curl -X POST "$BASE_URL/api/payment-investigations" \
  -H "Authorization: Bearer $TENANT_A" \
  -H "Content-Type: application/json" \
  -d '{
    "accountNumber": "ACC-1001",
    "paymentReference": "PAY-APPLIED-NO-TOKEN"
  }'
```

Copy `investigationId` from the response:

```bash
INVESTIGATION_ID="paste-the-investigation-uuid-here"
IDEMPOTENCY_KEY="demo-review-001"
```

Create the case:

```bash
curl -i -X POST "$BASE_URL/api/support-cases" \
  -H "Authorization: Bearer $TENANT_A" \
  -H "Idempotency-Key: $IDEMPOTENCY_KEY" \
  -H "Content-Type: application/json" \
  -d "{
    \"investigationId\": \"$INVESTIGATION_ID\",
    \"subject\": \"Payment needs review\",
    \"description\": \"The payment was applied without a token.\"
  }"
```

The first request returns `201`, an `OPEN` case of type `REVIEW`, and notification status `SENT`.

`PAY-REVERSED` also produces a `REVIEW` case. `PAY-NOT-FOUND` produces `MISSING_PAYMENT`. Applied-with-token and pending investigations return `409 Case Not Eligible` without inserting a case.

### Replay and conflict behavior

Repeat the identical support-case command with the same key and body:

```text
200 OK + the original case ID
```

No second case or notification is created.

Now keep the same `Idempotency-Key` but change `subject`:

```text
409 Conflict + Idempotency Conflict
```

The fingerprint covers `investigationId`, `subject`, and `description`. A key belongs only to its tenant, so tenant B can independently use the same key for its own investigation.

For another first-creation demonstration on a persistent database, use a new key such as `demo-review-002`.

### Retrieve and paginate cases

```bash
CASE_ID="paste-the-case-uuid-here"

curl "$BASE_URL/api/support-cases/$CASE_ID" \
  -H "Authorization: Bearer $TENANT_A"

curl "$BASE_URL/api/support-cases?page=0&size=20" \
  -H "Authorization: Bearer $TENANT_A"
```

Pagination is zero-based, defaults to size 20, and is capped at 100. Cases are ordered by `createdAt DESC, id DESC` for deterministic ordering. Every query is tenant-scoped.

### Converse with the AI voice backend

Set `DEEPSEEK_API_KEY` before starting the application. The endpoint accepts transcribed caller messages from external adapters. The in-process Asterisk adapter calls the same conversation service directly, without loopback HTTP.

Start a conversation with a stable call identifier:

```bash
curl -X POST "$BASE_URL/api/voice/conversations/demo-call-001/messages" \
  -H "Authorization: Bearer $TENANT_A" \
  -H "Content-Type: application/json" \
  -d '{
    "message": "Investigate payment PAY-APPLIED-NO-TOKEN for account ACC-1001"
  }'
```

DeepSeek uses Spring AI tool calling to invoke the existing account and investigation services. When the investigation is eligible, the response has stage `AWAITING_CASE_CONFIRMATION` and includes the `investigationId`. The assistant asks for confirmation:

```json
{
  "conversationId": "demo-call-001",
  "reply": "Payment was applied without a token; a review is required. Would you like me to create a support case? Please say yes or no.",
  "stage": "AWAITING_CASE_CONFIRMATION",
  "investigationId": "a-real-investigation-uuid",
  "caseId": null
}
```

Confirm explicitly with the same conversation ID:

```bash
curl -X POST "$BASE_URL/api/voice/conversations/demo-call-001/messages" \
  -H "Authorization: Bearer $TENANT_A" \
  -H "Content-Type: application/json" \
  -d '{"message":"yes"}'
```

Only a recognized confirmation creates the case. The server—not the model—derives an idempotency key from the tenant, conversation ID, and investigation ID. Retrying after a lost response therefore replays the same logical case creation. Saying `no` cancels the offer, while an unclear response leaves it pending.

External requests derive the tenant from their bearer token; Asterisk calls use the server-configured `VOICE_TENANT_ID`. Both paths pass that tenant to the same services. The model never receives tenant tokens and cannot select a tenant. Investigation results and case-creation responses are rendered from verified backend data rather than model-generated claims.

Spring AI keeps a bounded 20-message conversation history in memory; pending confirmations are also held in memory for this single-instance local demo. Restarting the application clears conversation state, while PostgreSQL preserves any cases already created. A distributed deployment would move conversation state to shared persistent storage.
