# ADR-011: Optimistic Locking for Product and SKU Aggregates

- Status: Accepted
- Date: 2026-12-30

## Context

Product Variant already uses a persistence revision and conditional update to prevent stale writes. Product and SKU repositories still used PostgreSQL upserts keyed only by tenant and aggregate ID. Two concurrent writers could therefore overwrite each other's aggregate state, including identifier collections.

The JDBC transaction synchronization contract is now implemented and can safely defer in-memory persistence metadata changes until the physical commit succeeds.

## Decision

1. Add a non-negative `version` column to Product and SKU rows in migration V6.
2. New aggregate instances use strict INSERT statements. A duplicate identity must not silently become an update.
3. Reconstituted instances use conditional UPDATE statements scoped by tenant, aggregate ID and expected version.
4. A zero-row update raises `ProductAggregateConcurrentModificationException`.
5. Identifier child-row replacement stays in the same transaction as the guarded aggregate-row update.
6. The repository registers persistence-marker changes through the shared transaction synchronization. The in-memory persisted flag/revision advances only after commit.
7. Failed transactions do not advance in-memory persistence metadata. A newly created aggregate whose insert rolled back can be retried as an insert.
8. A previously loaded aggregate mutated in a failed transaction should be reloaded before replaying the command. Do not apply the same state transition a second time to an already-mutated instance.

## Consequences

- Concurrent Product and SKU modifications no longer silently overwrite a newer revision.
- Existing rows migrate at revision zero.
- The Product and SKU repository constructors now require the transaction synchronization for correct commit-aware metadata.
- PostgreSQL integrations must apply V6 after V5.
- The JDBC adapter remains transaction-bound and caller-owned connection semantics are unchanged.
