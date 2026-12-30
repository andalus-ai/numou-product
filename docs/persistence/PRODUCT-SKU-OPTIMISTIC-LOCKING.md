# Product and SKU Optimistic Locking

Product and SKU are independent aggregate roots. Their PostgreSQL rows now carry a non-negative `version` revision.

## Write rules

- New aggregates are inserted strictly; a duplicate tenant/ID is not silently converted into an update.
- Reconstituted aggregates update with `WHERE tenant_id = ? AND id = ? AND version = ?`.
- A zero-row update raises `ProductAggregateConcurrentModificationException`.
- Identifier child rows are replaced in the same transaction as the guarded aggregate-row write.
- Persistence metadata (`isPersisted` and `persistenceVersion`) advances only in an `afterCommit` callback.
- Rollback or commit failure leaves the in-memory persistence marker unchanged, allowing an uncommitted new aggregate instance to retry as an INSERT.

## Retry contract

A loaded aggregate that has been mutated in a failed transaction is a failed unit-of-work instance. Do not replay another state transition on that mutated instance. Reload the aggregate in a fresh transaction and reapply the command. A new aggregate whose INSERT rolled back may be retried with the same instance because its persisted marker and revision remain unchanged; pending domain events remain available for the transactional outbox flow.

## Compatibility

The V6 migration adds `version bigint NOT NULL DEFAULT 0`, so existing rows start at revision zero. Existing Product/SKU reconstitution overloads remain available and default to revision zero; PostgreSQL hydration uses the explicit persisted revision overload.

## Transaction integration

The JDBC session factory supplies the same transaction synchronization registry to Product, SKU and Variant repositories. Their in-memory persistence markers are updated only after the physical database commit succeeds.
