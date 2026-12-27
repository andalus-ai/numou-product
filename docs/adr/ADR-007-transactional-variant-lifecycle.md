# ADR-007: Transactional Product Variant commands

- Status: Accepted
- Date: 2026-12-28

## Context

Product Variant PostgreSQL persistence and the transaction-bound repository are available, but the established variant commands still need an explicit write path that guarantees tenant resolution, aggregate persistence, and outbox append in one transaction.

## Decision

Add transactional command handlers for variant creation, lifecycle transitions, and intrinsic attribute changes. All handlers use the trusted execution-context provider and ProductWriteUnitOfWork. Domain invariants remain in ProductVariant; handlers orchestrate loading, saving, and outbox append.

Variant codes are unique case-insensitively within a tenant/Product pair. PostgreSQL enforces this with a unique expression index; application lookup is only a preflight and cannot be relied upon for concurrency safety.

## Consequences

- Legacy handlers remain available for legacy wiring.
- Hosts must explicitly register the transactional handlers.
- Hosts must translate PostgreSQL unique-index conflicts into the stable variant-code conflict error.
- Existing case-folded duplicate codes must be resolved before V4 rollout.
- No direct event publication is introduced.
