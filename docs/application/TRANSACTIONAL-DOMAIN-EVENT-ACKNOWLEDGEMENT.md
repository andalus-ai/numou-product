# Transactional Domain-Event Acknowledgement

Transactional Product, SKU and Product Variant handlers must not consume aggregate events before the database transaction commits.

## Required flow

1. Save the aggregate in the transaction-bound write session.
2. Capture a non-destructive `pendingDomainEvents()` snapshot.
3. Append that exact snapshot to the transactional outbox.
4. Register `acknowledgeDomainEvents(snapshot)` with the transaction's `afterCommit` synchronization.
5. On rollback or outbox failure, do not acknowledge; the aggregate retains its pending events.

The acknowledgement API is provided by the shared Numou Foundation `AbstractAggregateRoot` (foundation PR #2231). It matches event object identity and occurrence count, so an event raised after the snapshot remains pending even if an adapter reuses the same event object instance.

## Scope in this change

The Product capability's transactional Product creation, SKU creation, Variant creation, Variant mutations, and Product/SKU identifier add/remove handlers use the commit-aware helper. Legacy handlers continue to use the established destructive `pullDomainEvents()` behavior and are not changed.

## Operational constraints

- Aggregate instances remain single-thread confined; this API does not make aggregates thread-safe.
- Outbox append and aggregate persistence must share the same database transaction.
- The event snapshot is acknowledged only after successful physical commit.
- If the outbox append fails or the transaction rolls back, retrying with the same aggregate instance reuses the still-pending events.
- Outbox delivery remains at-least-once; consumers still need idempotency/deduplication.

## Dependency

This change depends on the shared Foundation API in [andalus-ai/numu#2231](https://github.com/andalus-ai/numu/pull/2231). Merge the Foundation change before merging this Product change.
