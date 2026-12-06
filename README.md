# Atlas Assist — Payment Investigation

A tenant-scoped backend for looking up accounts, investigating payments, and creating resilient support cases, with a DeepSeek-powered Asterisk/Zoiper voice demo. Built as a small Spring Boot modular monolith with deterministic mock integrations and PostgreSQL-backed consistency.

## Architecture

### Component architecture

![Component architecture showing the API client, Spring Boot security, controllers, services, integrations, persistence, and PostgreSQL](docs/images/component-architecture.svg)

### Request and resilience flow

![Request and resilience flow for payment investigations, idempotent support-case creation, and notification handling](docs/images/request-resilience-flow.svg)

## Technology

- Java 25 and Spring Boot 4.2
- Maven Wrapper
- Spring Web, Validation, Data JPA, and Security
- Spring AI 2.1 with DeepSeek chat, ASR, and TTS
- Asterisk FastAGI and Zoiper for the local voice call
- PostgreSQL 17 and Flyway
- SpringDoc OpenAPI / Swagger UI
- JUnit 5, Testcontainers, and Docker Compose

## Quick start

### Prerequisites

- Java 25 or newer (SDKMAN! users can run `sdk env`)
- Docker with Docker Compose
- No separate Maven installation is required

### Run everything in Docker

The core API needs no AI credentials. To use the voice conversation endpoint, set your DeepSeek key in the shell first; Compose passes it to the application without storing it in the repository:

```bash
export DEEPSEEK_API_KEY="your-deepseek-api-key"
```

Then start the application, PostgreSQL, and Asterisk:

```bash
docker compose up --build -d
docker compose ps
```

The application container waits for PostgreSQL to become healthy. PostgreSQL stays on the private Compose network, so it does not need a host port and cannot conflict with another local PostgreSQL installation. Asterisk exposes SIP on UDP port `5060` and RTP on UDP ports `10000` through `10010` for Zoiper.

Stop the application without deleting the database volume:

```bash
docker compose stop app
```

### Run the application with Maven or an IDE

Start PostgreSQL with the local-development override:

```bash
docker compose -f compose.yaml -f compose.local.yaml up -d postgres
```

The override publishes PostgreSQL only on `127.0.0.1:15432`. Then start the application:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=local
```

The local profile connects to `localhost:15432` automatically. Flyway creates the schema and seeds two demo accounts at startup. The application listens on `http://localhost:8080`. Set `DEEPSEEK_API_KEY` in the same shell before startup if you want to call the voice endpoint.

To use a different host port, set `POSTGRES_PORT` for Compose and `DATABASE_URL` for the application to matching values.

### Swagger UI and GET requests

Once the application is running, open **http://localhost:8080/swagger-ui.html** in your browser. The raw OpenAPI JSON is at **http://localhost:8080/v3/api-docs**.

The three read operations can be called directly:

```bash
# Account lookup
curl http://localhost:8080/api/accounts/ACC-1001 \
  -H "Authorization: Bearer atlas-assist-tenant-a"

# Support-case lookup; replace {caseId} with a real UUID
curl http://localhost:8080/api/support-cases/{caseId} \
  -H "Authorization: Bearer atlas-assist-tenant-a"

# Paginated support-case list
curl "http://localhost:8080/api/support-cases?page=0&size=20" \
  -H "Authorization: Bearer atlas-assist-tenant-a"
```

In Swagger UI, select **Authorize** and enter `atlas-assist-tenant-a` to try these operations.

## Demo tenants and data

The local profile supplies these development-only tokens:

| Tenant | Bearer token | Seeded account | Customer |
| --- | --- | --- | --- |
| `TENANT_A` | `atlas-assist-tenant-a` | `ACC-1001` | Amina Example |
| `TENANT_B` | `atlas-assist-tenant-b` | `ACC-2001` | Brian Example |

These static tokens demonstrate tenant isolation; they are not a production identity design. Production deployment would replace them with an identity provider and managed secrets.

The tenant always comes from the authenticated token. Clients cannot select a tenant through a request field.

## API documentation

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

## Demonstrate the API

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

## Design details

The application is one modular monolith organized by feature:

```text
com.atlasassist
├── account          Account lookup
├── investigation    Provider boundary, payment rules, investigation persistence
├── supportcase      Eligibility, idempotency, notification, and case queries
├── voice            Spring AI orchestration, DeepSeek speech, and Asterisk FastAGI
└── shared           Security, configuration, and problem responses
```

### Tenant isolation

- Bearer authentication establishes the only trusted tenant identity.
- Repositories include tenant in resource lookups and list queries.
- Cross-tenant and nonexistent resources both return `404`.
- Composite foreign keys prevent cross-tenant account, investigation, and case links.
- Every tenant-owned table stores `tenant_id`.

### Investigation rules

The provider returns payment facts, not support-case decisions. `PaymentOutcome` derives guidance and eligibility from those facts. Investigations are immutable records; eligibility is derived from the persisted outcome and token rather than duplicated as mutable state.

### PostgreSQL idempotency

Each support case stores its idempotency key and a SHA-256 fingerprint of the canonical request fields. The fingerprint uses deterministic field ordering and length-prefixed UTF-8 values; the raw body is not retained.

A unique `(tenant_id, idempotency_key)` constraint resolves concurrent requests:

1. Existing key + matching fingerprint returns the existing case with `200`.
2. Existing key + different fingerprint returns `409`.
3. A new key performs the eligibility check and insertion.
4. If a concurrent insert wins, the loser reads the winner and performs the same fingerprint comparison.

PostgreSQL is the source of truth. Redis, distributed locks, and a separate idempotency service would add operational complexity without improving this single-database design.

### Notification consistency

Case creation uses two transaction boundaries:

```text
Insert PENDING case and commit → Notify → Persist SENT or FAILED
```

The notifier is a synchronous deterministic mock. Notification failure does not roll back the case: the first request returns `201 FAILED`, and a valid replay returns the same case without notifying again. No background retry behavior is invented.

## Tests and verification

Run the complete suite and package the application:

```bash
./mvnw clean verify
```

Tests require Docker because PostgreSQL integration tests use Testcontainers. They cover:

- Every investigation rule and provider failure
- Tenant isolation at API and database levels
- Case eligibility, retrieval, and stable pagination
- First creation, replay, changed-body conflict, and tenant-scoped keys
- Real concurrent same-key inserts producing one case and one notification
- Notification failure preserving a retrievable `FAILED` case
- OpenAPI security, examples, and error responses
- Voice confirmation, tenant separation, stable retry keys, and failure handling
- Spring AI conversation memory and direct voice-to-service interactions
- DeepSeek ASR/TTS requests and the synchronous Asterisk FastAGI call protocol

Build and run the executable JAR directly:

```bash
./mvnw clean package
SPRING_PROFILES_ACTIVE=local java -jar target/payment-investigation-0.0.1-SNAPSHOT.jar
```

Start PostgreSQL with `compose.local.yaml` as shown above. The local application profile expects host port `15432`; set `DATABASE_URL` when using a different database address.

## Configuration

| Variable | Default / purpose |
| --- | --- |
| `DATABASE_URL` | Base: `localhost:5432`; local profile: `localhost:15432`; Compose app: `postgres:5432` |
| `DATABASE_USERNAME` | `atlas` |
| `DATABASE_PASSWORD` | `atlas` |
| `TENANT_A_TOKEN` | Local profile: `atlas-assist-tenant-a` |
| `TENANT_B_TOKEN` | Local profile: `atlas-assist-tenant-b` |
| `DEEPSEEK_API_KEY` | Required for live voice conversations; tests use model doubles |
| `DEEPSEEK_BASE_URL` | Default `https://api.deepseek.com` |
| `DEEPSEEK_MODEL` | Default `deepseek-chat` |
| `DEEPSEEK_TTS_VOICE` | DeepSeek voice: `stella` (default) or `tide` |
| `VOICE_TENANT_ID` | Server-bound voice-call tenant; default `TENANT_A` |
| `ASTERISK_ENABLED` | Enables FastAGI outside Compose; default `false`, Compose sets `true` |
| `VOICE_AUDIO_DIRECTORY` | Shared call-audio directory; Compose uses the `voice_audio` volume |
| `POSTGRES_PORT` | Local-development host port; default `15432` |

Use environment-specific secrets outside the local demo profile. The application uses `ddl-auto: validate`; Flyway owns schema changes.

## Deliberate tradeoffs

- **Modular monolith:** sufficient for one assignment service and keeps transactions and testing straightforward.
- **Deterministic mocks:** every integration outcome is reproducible without customer data or paid services.
- **Offset pagination:** appropriate for the required small API, with stable ordering and a matching index.
- **No retry scheduler or queue:** notification status records failure honestly without inventing infrastructure.
- **No Lombok:** explicit constructors and getters keep the small domain model transparent.
- **Modernization branch:** Java 25 / Boot 4.2 is isolated here; `main` retains the Java 17 / Boot 3.5 assignment baseline.

The [migration report and ProofCommit evidence](docs/migration/java-25-boot-4.2/README.md) document each hop, the manual fixes, and the runtime verification.

## Asterisk and Zoiper voice demo

The Compose stack connects the complete phone-call flow:

```text
Zoiper → Asterisk FastAGI → DeepSeek ASR
       → Spring AI conversation service → DeepSeek chat + existing business services
       → DeepSeek TTS → Asterisk playback → Caller
```

One `DEEPSEEK_API_KEY` is used for chat, speech recognition, and speech synthesis. DeepSeek ASR and TTS calls are billed separately; automated tests replace them with deterministic doubles.

### Connect Zoiper

1. Start the stack with `DEEPSEEK_API_KEY` set as shown in Quick start.
2. Create a SIP account in Zoiper using these local-demo values:

   | Setting | Value |
   | --- | --- |
   | Username | `1000` |
   | Password | `atlas-demo-password` |
   | Domain / server | `localhost` |
   | Transport | UDP |
   | Port | `5060` |

   Use the computer's LAN address instead of `localhost` if Zoiper runs on another device. The simplest demo runs Zoiper on the same computer as Docker.

3. Dial extension **`7000`**.
4. When prompted, provide account `ACC-1001` and reference `PAY-APPLIED-NO-TOKEN`.
5. Listen to the verified result and say **yes** to create the case, or **no** to decline.

The call is bound to `VOICE_TENANT_ID`, which defaults to `TENANT_A`. Spoken details never authenticate the caller. Set `VOICE_TENANT_ID=TENANT_B` before startup to use tenant B and account `ACC-2001` instead. `DEEPSEEK_TTS_VOICE` accepts `stella` or `tide`.

Asterisk records at most 12 seconds per turn and stops after two seconds of silence. The adapter plays each verified reply before listening again and ends the call after case creation. DeepSeek's raw 24 kHz PCM output is stored as Asterisk-native `.sln24` audio, so no FFmpeg or separate audio-conversion tool is needed. `asterisk/extensions.conf` records the complete call through MixMonitor. To copy the demo recordings to the host:

```bash
mkdir -p recordings
docker compose cp asterisk:/var/lib/asterisk/recordings/. ./recordings
```

The synchronous FastAGI design deliberately avoids streaming audio, WebSockets, and a second orchestration service. It is a small local demonstration, not a production telephony deployment.
