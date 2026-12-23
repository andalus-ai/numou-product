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
4. Expose Product and SKU identifier lookup through IdentifierUniquenessRepository in product-spi; do not add tenant fields to domain aggregates.
5. Durable adapters must enforce the same dimensions with database unique constraints or an equivalent atomic claim/write. exists reads are preflight feedback only, never the final concurrency guard.
6. Product identifiers and SKU identifiers remain separate uniqueness namespaces unless a future business contract explicitly requires a shared namespace.

## Consequences

- The pure domain remains tenant-agnostic and framework-free.
- A durable adapter must map each scope to the corresponding unique index or atomic claim operation and translate conflicts into stable application errors.
- Same identifier values may exist in different tenants for tenant-scoped identifiers; cross-tenant access must still fail closed.
- Global identifiers collide across tenants by design.
- Supplier/manufacturer/custom identifiers require a stable issuer identity.

## Deferred work

This ADR defines the persistence contract, not a completed durable adapter. Application handlers must be wired to this port when the transactional persistence adapter is implemented. Integration tests must race concurrent claims and prove tenant isolation, global collision behavior, and issuer scoping. Product/SKU code uniqueness must receive the same atomic treatment.
