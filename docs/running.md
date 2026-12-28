[← Back to the README](../README.md)

# Running it

## Prerequisites

- Java 17 or newer
- Docker with Docker Compose
- No separate Maven installation is required

## Run everything in Docker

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

## Run the application with Maven or an IDE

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

## Swagger UI and GET requests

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
