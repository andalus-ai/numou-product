# ADR-008: Optimistic locking for Product Variant writes

- Status: Accepted
- Date: 2026-12-28

## Context

Product Variant writes previously used an unconditional PostgreSQL upsert keyed only by tenant and variant ID. Two transactions could load the same revision and the later save could overwrite the earlier change. Replacing all attributes also made a stale writer capable of erasing newer attribute changes.

## Decision

Persist a monotonically increasing `version` on each Product Variant. A newly inserted variant starts at revision zero. Existing aggregates are reconstituted with the stored revision. Updates use a conditional statement matching tenant, ID, and expected revision, and increment the database revision atomically.

A conditional update affecting no row raises `ProductVariantConcurrentModificationException`. Transactional variant mutation handlers translate it to the stable application error `PRODUCT_VARIANT_CONCURRENT_MODIFICATION`; callers should reload and retry the command rather than silently overwrite another writer.

The aggregate exposes its persistence revision and advances its in-memory revision only after a successful database update. The attribute replacement remains in the same JDBC transaction as the conditional aggregate update.

## Migration

V5 adds a non-negative `version` column with default zero. Existing records remain readable at revision zero. Apply V1–V5 in order.

## Consequences

- Stale writes fail instead of overwriting committed changes.
- The tenant predicate remains part of every write.
- A transaction rollback also rolls back the revision and attribute changes.
- Repository writes remain caller-connection-bound and must run inside ProductWriteUnitOfWork.
- Hosts should expose the stable concurrency error as a retryable conflict, not retry blindly without reloading.
