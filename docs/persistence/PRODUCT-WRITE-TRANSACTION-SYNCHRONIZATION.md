# Product Write Transaction Synchronization

## Implemented contract

The write session exposes `ProductTransactionSynchronization`, a transaction-scoped callback registrar:

- `afterCommit(Runnable)`
- `afterRollback(Runnable)`

The PostgreSQL session factory creates one JDBC synchronization registry per session and passes the same registry to the variant repository. The JDBC unit of work resolves that registry from the session and completes it with the physical transaction outcome.

## Lifecycle

1. Begin JDBC transaction and create the write session.
2. Repository SQL runs using the session's caller-owned connection.
3. Variant persistence metadata changes are registered as after-commit callbacks; no in-memory persistence marker is advanced while SQL is uncommitted.
4. On successful database commit, callbacks execute once in registration order.
5. On operation or commit failure, JDBC rollback is attempted and rollback callbacks execute. A failed rollback is attached as a suppressed exception.
6. A callback failure after successful commit is surfaced as a post-commit synchronization failure. The unit of work does not attempt to roll back a transaction that is already committed.
7. Connection closure happens after transaction completion and callback execution.

The registry rejects callback registration after completion starts. It is transaction-local and intentionally not thread-safe; callers must keep operations sequential.

## Variant state rules

| Operation | Before commit | After commit | After rollback |
|---|---|---|---|
| Insert new variant | unpersisted, version 0 | persisted, version 0 | unpersisted, version 0 |
| Update persisted variant at revision N | persisted, revision N | revision N+1 | persisted, revision N |

## Validation

Unit tests cover callback order, one-shot completion, registration after completion, and callback failure aggregation. The PostgreSQL write-session integration test additionally verifies that a variant insert rolled back by a later outbox failure leaves the same Java aggregate unpersisted and can be retried as an INSERT.

The PostgreSQL integration suite requires `NUMOU_PRODUCT_PG_URL` and a PostgreSQL JDBC driver on the test classpath. It has not been executed in this implementation environment.

## Boundaries and follow-up

- This implementation currently wires synchronization for ProductVariant persistence metadata. Other aggregate repositories must adopt the same rule before claiming equivalent retry safety.
- Domain-event buffers are a separate concern: if an aggregate's events are destructively pulled before commit, rollback may require an event-buffer restoration/acknowledgement design. This milestone does not claim to solve that concern.
- JDBC operations remain blocking and must run on a bounded worker, not an event-loop thread.
## Problem

A JDBC repository can execute SQL successfully while the transaction is still uncommitted. It must not update the aggregate's in-memory persistence metadata at that point.

For ProductVariant, the current immediate calls to `markPersistedInsert()` and `markPersistedUpdate()` can desynchronize the object from PostgreSQL when a later outbox operation or transaction commit fails.

## Required SPI

The write-session contract will provide a transaction-scoped synchronization facility:

```java
public interface ProductTransactionSynchronization {
    void afterCommit(Runnable callback);
    void afterRollback(Runnable callback);
}
```

The registrar is scoped to one ProductWriteSession/UOW invocation. It is not a global event bus and must not be retained after the callback.

## Required JDBC lifecycle

1. Acquire connection and begin transaction.
2. Create one synchronization registry and bind it to the write session and repositories.
3. Execute sequential repository and outbox operations.
4. If work fails: rollback; invoke rollback callbacks; close connection; complete exceptionally.
5. If work succeeds: commit; invoke after-commit callbacks; close connection; complete successfully.
6. If commit fails: attempt rollback; invoke rollback callbacks; close connection; complete exceptionally.
7. If an after-commit callback fails, the database is already committed. Report a synchronization failure distinctly; do not attempt to roll back or claim the transaction was rolled back.

## Aggregate state rules

| Operation | Before commit | After commit | After rollback |
|---|---|---|---|
| Insert new variant | remains unpersisted, version 0 | persisted, version 0 | unpersisted, version 0 |
| Update persisted variant at revision N | remains persisted, revision N | revision N+1 | revision N |

The SQL update must still use the original expected revision N. A retry after rollback must therefore use the same in-memory aggregate metadata and be able to repeat the operation safely.

## Required tests

- Insert then fail a later outbox append: object remains unpersisted; retry inserts successfully.
- Update then fail a later outbox append: object retains revision N; retry updates successfully.
- Commit failure: callbacks follow rollback path and object metadata remains unchanged.
- Successful commit: callbacks run once and metadata advances exactly once.
- Callback registration after completion starts is rejected.
- Callback ordering is deterministic.
- Callback exceptions after commit are surfaced as post-commit synchronization failures, without an attempted rollback.
- Concurrent access to one session/aggregate remains unsupported; calls must be sequential.

## Scope

This contract is adapter transaction infrastructure. Product domain events, Product lifecycle state, tenant identity, and outbox event semantics remain unchanged.
