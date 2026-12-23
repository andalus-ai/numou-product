# ADR-004: Application write boundary for identifier claims

- Status: Proposed
- Date: 2026-12-23
- Scope: Product/SKU creation and external identifier mutations

## Context

ADR-003 defines atomic owner-aware claims for external identifiers and tenant-scoped Product/SKU codes. The current application handlers still use check-then-save for Product and SKU codes. Identifier add/remove handlers mutate aggregates and save them without coordinating the claim repository.

The current handler dependencies expose separate asynchronous repository calls and an event publisher. There is no application-level unit-of-work/transaction port in this repository that can guarantee the claim, aggregate write, and outbox append commit or roll back together. Commands also do not carry a trusted tenant/issuer context, and the application layer has no trusted context resolver.

Wiring the claim SPI directly into the handlers now would therefore create a false production guarantee: a claim could succeed while aggregate persistence fails, or an event could be published before the claim and aggregate mutation are durable. Taking tenant/issuer values from command payloads would introduce a tenant-isolation vulnerability.

## Decision

Do not wire identifier claims into handlers until the following application boundary exists:

1. **Trusted scope resolution.** Introduce an application port that resolves tenant and issuer identifiers from authenticated platform execution context. Never derive them from command fields or user-controlled metadata.
2. **Atomic write unit of work.** Introduce a Product write transaction abstraction that executes claim/release operations, aggregate persistence, and outbox append on one transaction/session. Its contract must specify rollback on any failure. A durable adapter must implement it using the same database transaction.
3. **Outbox-first publication.** Handlers append domain/integration events to the outbox inside the unit of work. A post-commit dispatcher publishes them; handlers must not directly publish before commit.
4. **Atomic code ownership.** Product/SKU creation claims the tenant-scoped canonical code before saving the aggregate. The legacy `existsByCode` methods remain optional preflight checks only.
5. **Identifier lifecycle.** Add claims after normalization/validation and before aggregate save. Removal releases the exact canonical key owned by that aggregate. Replacement claims the new key before releasing the old key. A failed claim leaves the existing aggregate and claim untouched.
6. **Stable conflicts.** Map claim conflicts to `PRODUCT_CODE_ALREADY_CLAIMED`, `SKU_CODE_ALREADY_CLAIMED`, or `IDENTIFIER_ALREADY_CLAIMED`. Preserve lower-level storage errors for observability without leaking tenant data.
7. **Idempotency and concurrency.** The unit of work must honor command idempotency and use database unique constraints as the final race guard.

## Required verification

- Concurrent Product code creation in one tenant has exactly one winner.
- Concurrent SKU code creation in one tenant has exactly one winner; the same code in another tenant remains valid.
- Product and SKU identifier namespaces remain separate.
- GLOBAL, TENANT, SUPPLIER, MANUFACTURER, and CUSTOM scope dimensions are tested with trusted tenant/issuer context.
- A failed aggregate save rolls back its claim.
- A failed outbox append rolls back the aggregate and claim.
- Identifier replacement claims the new key before releasing the old key.
- Release by a non-owner cannot remove a claim.
- Events are not externally published until commit succeeds.

## Consequences

- The current `existsByCode` checks are explicitly documented as preflight only and are not a production uniqueness guarantee.
- Handler integration is intentionally deferred until a real transaction/outbox boundary and trusted execution-context port are available.
- The in-memory claim adapter remains test/demo-only and cannot prove cross-process correctness.
