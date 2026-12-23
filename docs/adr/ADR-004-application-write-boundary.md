# ADR-004: Application write boundary for identifier claims

- Status: Accepted (SPI contract); implementation pending
- Date: 2026-12-23
- Scope: Product/SKU creation and external identifier mutations

## Context

ADR-003 defines atomic owner-aware claims for external identifiers and tenant-scoped Product/SKU codes. Existing application handlers use independent repository and event-publisher calls. There is no existing shared transaction boundary that guarantees claims, aggregate writes, and outbox records commit or roll back together. Commands also must not be trusted to supply tenant/issuer scope.

## Decision

The Product SPI defines:
- `ProductExecutionContextProvider` and `ProductExecutionContext` for trusted tenant and optional issuer scope;
- `ProductWriteUnitOfWork` for an atomic asynchronous write callback;
- `ProductWriteSession` for transaction-bound Product/SKU repositories, identifier claims, and transactional outbox append.

A durable adapter must bind all session operations to one physical transaction, enforce tenant scope, rely on database unique constraints, append outbox records transactionally, and complete successfully only after commit. External publication belongs to a post-commit outbox dispatcher.

Handlers must not wire the existing claim SPI through independent calls. Handler integration is permitted only through the write unit of work and trusted context provider.

## Required operation ordering

1. Product/SKU creation claims the canonical tenant-scoped code before aggregate save.
2. Identifier addition normalizes and validates before deriving the scoped key and claiming it.
3. Identifier removal releases only the exact canonical key owned by that aggregate.
4. Replacement claims the new key before releasing the old key.
5. Aggregate persistence, claim mutation, and outbox append commit or roll back together.
6. Events are not externally published until after commit.

## Stable business conflicts

- `PRODUCT_CODE_ALREADY_CLAIMED`
- `SKU_CODE_ALREADY_CLAIMED`
- `IDENTIFIER_ALREADY_CLAIMED`

Infrastructure failures must remain distinguishable from business conflicts and preserve observability context without exposing tenant data.

## Required verification

- Concurrent Product and SKU code creation in one tenant has exactly one winner.
- The same tenant-scoped code remains usable in a different tenant.
- Product and SKU identifier namespaces remain separate.
- GLOBAL, TENANT, SUPPLIER, MANUFACTURER, and CUSTOM scope dimensions are tested.
- Failed aggregate save and failed outbox append roll back claims and aggregate writes.
- Replacement claims the new key before releasing the old key.
- Release by a non-owner cannot remove a claim.
- Events are externally published only after commit.
- Retried commands are idempotent, including ambiguous commit outcomes.

## Consequences

The SPI is now explicit, but no durable adapter or handler integration is claimed. The in-memory uniqueness adapter remains test/demo-only. The legacy `existsByCode` methods are preflight lookups only and are not concurrency-safe uniqueness guarantees.
