# PostgreSQL Product and SKU aggregate repositories

## Scope

`PostgresProductRepository` and `PostgresSkuRepository` persist the canonical
Product and SKU aggregates using the caller-owned JDBC connection. Both require
a trusted tenant identifier at construction and include it in every aggregate
lookup, update and delete predicate.

The V2 migration adds tenant-keyed aggregate tables and child identifier
tables. SKU rows reference their Product with a composite
`(tenant_id, product_id)` foreign key, preventing cross-tenant references.

## Aggregate reconstitution

The domain aggregates expose explicit `reconstitute(...)` factories for
persistence hydration. They restore status and identifier collections without
raising creation events. New aggregates must continue to use `create(...)`.

The adapter persists aggregate-owned fields only:
- Product: code, name, description, type, lifecycle status, external identifiers.
- SKU: Product reference, optional variant reference, code, name, lifecycle
  status, external identifiers.

Variant persistence is not part of this slice; `variant_id` is retained as a
reference and is not yet protected by a local foreign key.

## Transaction and uniqueness rules

Repositories never open, commit, roll back, or close the supplied connection.
They must be created per write session and use the same connection as the
identifier-claim adapter and outbox appender.

Product and SKU code uniqueness remains the responsibility of the separate
claim tables and `IdentifierUniquenessRepository`. Repository
`existsByCode` methods are preflight reads only. Callers must claim/release
codes and external identifiers in the same transaction as aggregate writes.
Do not treat an aggregate table lookup as a concurrency-safe reservation.

The repository is tenant-bound: never construct it with a tenant ID from a
command payload. Use the trusted `ProductExecutionContext` supplied by the
hosting platform.

## Operational constraints

JDBC operations are blocking. Execute them on a bounded blocking worker, not
an event loop. Do not use one repository/session concurrently. Compose all
operations sequentially and complete the enclosing write callback only after
all repository work and outbox append have completed.

## Remaining integration

The JDBC repositories are not yet wired into a concrete
`JdbcProductWriteSessionFactory`. The session factory must compose these
repositories, `PostgresIdentifierUniquenessRepository`, and a transactional
outbox appender over the same connection. PostgreSQL integration tests must
verify tenant isolation, aggregate/identifier round trips, foreign-key
behavior, claim conflicts, and rollback atomicity before production use.
