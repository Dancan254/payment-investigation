# Java 25 and Spring Boot 4.2 migration

This branch modernizes the application without changing the assignment baseline on `main` or adding business features.

| | Before | After |
| --- | --- | --- |
| Java | 17 | 25 |
| Spring Boot | 3.5.16 | 4.2.0 |
| Spring AI | 1.1.8 | 2.1.0 |
| SpringDoc | 2.10.1 | 3.2.1 |
| Testcontainers | 1.x coordinates | 2.0.5 |

Open the [standalone ProofCommit evidence pack](evidence-pack.html) in a browser. Its machine-readable inputs are under [`proofcommit/`](proofcommit/), and the live Compose results are summarized in [`runtime-smoke.json`](runtime-smoke.json).

## Migration sequence

Each framework hop has its own commit, dry run, applied migration, and verification:

1. Spring Boot 3.5.16 to 4.0.10 with `io.arconia.rewrite.spring.boot4.UpgradeSpringBoot_4_0`.
2. Spring Boot 4.0.10 to 4.1.3 with `com.proofcommit.migrations.UpgradeSpringBoot_4_1`.
3. Spring Boot 4.1.3 to 4.2.0 with `io.arconia.rewrite.spring.boot4.UpgradeSpringBoot_4_2`, including Spring AI 2.1.0.
4. Java 25 compiler, Docker images, SDKMAN! configuration, and GitHub Actions in a separate commit.

Foundry 0.4.0 drove inspection, planning, Arconia 0.19.3 migration execution, verification, diffs, and the HTML pack. Arconia migrations used `io.arconia.migrations:rewrite-spring:1.7.0` and the reviewed ProofCommit 4.1 compatibility recipe. Foundry does not execute Java-version recipes, so the Java 25 configuration change was reviewed and applied directly.

## Manual migration fixes

- Adopted Boot 4 modular starters, Jackson 3 packages, relocated Boot security/test APIs, and Testcontainers 2 PostgreSQL coordinates.
- Updated Spring AI chat properties and supplied default chat options in the mocked assistant test.
- Excluded OpenAI Java SDK's older `swagger-annotations` transitive dependency. It otherwise won Maven conflict resolution over SpringDoc's Swagger 3 annotations and caused `NoSuchMethodError` for `Schema.$dynamicRef()`.
- Replaced deprecated `TestRestTemplate` with `RestTestClient` and a random port in the real-HTTP voice integration test.
- Updated Java 25 JDK/JRE images, CI, SDKMAN!, and README requirements.

The first Boot 4.0 application of the recipe is intentionally retained in the evidence as `post-migration-verification-failed`. The targeted fixes above were followed by a passing Boot 4.0 verification; no failing result is presented as successful.

## Verification

- `./mvnw clean verify`: **82 tests, 0 failures, 0 errors, 0 skipped**.
- Final `proofcommit verify`: **passed** on Java 25.
- Compiled application class file: **major version 69 (Java 25)**.
- Boot 4.0, 4.1, and 4.2 packaged applications each passed startup, authentication, PostgreSQL-backed account lookup, investigation creation, and OpenAPI smoke checks.
- Final `docker compose up --build -d`: application, PostgreSQL 17, and Asterisk all started; the application container reported Temurin Java 25.0.4.1.
- The real-HTTP voice integration test passed investigation, explicit confirmation, persisted case retrieval, and notification assertions using a mocked external model.

Final Compose HTTP checks:

| Behavior | Result |
| --- | --- |
| OpenAPI document | 200 |
| Missing bearer token | 401 |
| Tenant A and B account lookups | 200 |
| Cross-tenant account and case access | 404 |
| Eligible investigation | 201, `APPLIED`, `REVIEW` |
| Provider outage | 503 |
| Support-case creation | 201, notification `SENT` |
| Same idempotency key and body | 200, original case |
| Same idempotency key and different body | 409 |
| Case lookup and pagination | 200 |

A live Zoiper call using external DeepSeek ASR, chat, and TTS was not rerun during this migration. That provider-dependent check remains a manual pre-merge step; the in-process voice flow and real HTTP integration tests are green.

## Reproduce the final checks

```bash
sdk env
./mvnw clean verify
proofcommit verify .
docker compose up --build -d
docker compose ps
```

Stop the stack without deleting its database volume:

```bash
docker compose stop
```
