[← Back to the README](../README.md)

# Design

## Component architecture

![Component architecture showing the API client, Spring Boot security, controllers, services, integrations, persistence, and PostgreSQL](images/component-architecture.svg)

## Request and resilience flow

![Request and resilience flow for payment investigations, idempotent support-case creation, and notification handling](images/request-resilience-flow.svg)

The application is one modular monolith organized by feature:

```text
com.atlasassist
├── account          Account lookup
├── investigation    Provider boundary, payment rules, investigation persistence
├── supportcase      Eligibility, idempotency, notification, and case queries
├── voice            Spring AI orchestration, DeepSeek speech, and Asterisk FastAGI
└── shared           Security, configuration, and problem responses
```

## Tenant isolation

- Bearer authentication establishes the only trusted tenant identity.
- Repositories include tenant in resource lookups and list queries.
- Cross-tenant and nonexistent resources both return `404`.
- Composite foreign keys prevent cross-tenant account, investigation, and case links.
- Every tenant-owned table stores `tenant_id`.

## Investigation rules

The provider returns payment facts, not support-case decisions. `PaymentOutcome` derives guidance and eligibility from those facts. Investigations are immutable records; eligibility is derived from the persisted outcome and token rather than duplicated as mutable state.

## PostgreSQL idempotency

Each support case stores its idempotency key and a SHA-256 fingerprint of the canonical request fields. The fingerprint uses deterministic field ordering and length-prefixed UTF-8 values; the raw body is not retained.

A unique `(tenant_id, idempotency_key)` constraint resolves concurrent requests:

1. Existing key + matching fingerprint returns the existing case with `200`.
2. Existing key + different fingerprint returns `409`.
3. A new key performs the eligibility check and insertion.
4. If a concurrent insert wins, the loser reads the winner and performs the same fingerprint comparison.

PostgreSQL is the source of truth. Redis, distributed locks, and a separate idempotency service would add operational complexity without improving this single-database design.

## Notification consistency

Case creation uses two transaction boundaries:

```text
Insert PENDING case and commit → Notify → Persist SENT or FAILED
```

The notifier is a synchronous deterministic mock. Notification failure does not roll back the case: the first request returns `201 FAILED`, and a valid replay returns the same case without notifying again. No background retry behavior is invented.

## Deliberate tradeoffs

- **Modular monolith:** sufficient for one assignment service and keeps transactions and testing straightforward.
- **Deterministic mocks:** every integration outcome is reproducible without customer data or paid services.
- **Offset pagination:** appropriate for the required small API, with stable ordering and a matching index.
- **No retry scheduler or queue:** notification status records failure honestly without inventing infrastructure.
- **No Lombok:** explicit constructors and getters keep the small domain model transparent.
- **Java 17 / Boot 3.x:** retained to match the assignment baseline rather than upgrading the core deliverable.
