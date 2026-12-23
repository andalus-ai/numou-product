# ADR-003: Scoped identifier uniqueness at the persistence boundary

- Status: Accepted
- Date: 2026-12-23
- Scope: Product and SKU external identifiers

## Context

Product and SKU identifiers are normalized and structurally validated before being attached to their owning aggregates. Aggregate-local duplicate checks do not prevent two Product or SKU aggregates from claiming the same identifier. Existing product/SKU code checks also use check-then-save semantics, which are not concurrency-safe.

Identifier scope is explicit: GLOBAL, TENANT, SUPPLIER, MANUFACTURER, CUSTOM. Tenant and issuer identity belong to the platform boundary, not the pure Product domain.

## Decision

1. Keep normalization and structural validation in the Product domain/application boundary; persistence keys contain canonical normalized values.
2. Resolve tenant and issuer context from trusted platform context. Never trust tenant or issuer IDs supplied only in a request payload.
3. Uniqueness dimensions are:
   - GLOBAL: identifier type + normalized value;
   - TENANT: tenant + identifier type + normalized value;
   - SUPPLIER, MANUFACTURER, CUSTOM: tenant + issuer + identifier type + normalized value.
4. Expose owner-aware atomic claim/release operations through IdentifierUniquenessRepository in product-spi; do not add tenant fields to domain aggregates.
5. A claim is linearizable per key, idempotent for the same owner, rejects a different owner, and can only be released by its owner. Existence reads are preflight feedback only.
6. Product and SKU identifiers remain separate uniqueness namespaces. Product and SKU human-readable codes are separately unique per tenant.

## Consequences

- The pure domain remains tenant-agnostic and framework-free.
- A durable adapter must map each scope to the corresponding unique index or atomic claim operation and translate conflicts into stable application errors.
- Product/SKU code claims use a tenant-scoped canonical code key.
- The in-memory adapter is process-local and for tests/demo only; it is not a production multi-node guarantee.
- Same identifier values may exist in different tenants for tenant-scoped identifiers; cross-tenant access must still fail closed.
- Global identifiers collide across tenants by design.
- Supplier/manufacturer/custom identifiers require a stable issuer identity.

## Deferred work

This ADR defines the persistence contract and a process-local reference adapter, not a completed durable database adapter. Application handlers must claim/release in the same transaction as aggregate persistence. Integration tests against the actual database adapter must race concurrent claims and prove tenant isolation, global collision behavior, issuer scoping, rollback, and owner-safe release. See docs/persistence/IDENTIFIER-UNIQUENESS-SCHEMA.md for the PostgreSQL reference schema and algorithm.
