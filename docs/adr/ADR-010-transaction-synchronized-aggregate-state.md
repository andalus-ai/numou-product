# ADR-010: Transaction-Synchronized Aggregate Persistence State

- Status: Accepted
- Date: 2026-12-28
- Context: M3.17 PostgreSQL write-session integration

## Context

The JDBC variant repository currently advances `ProductVariant`'s in-memory persistence marker and optimistic-lock version immediately after SQL statements succeed. Those statements are still part of an open transaction. A later outbox append or commit can fail and roll the database back while the Java aggregate remains marked persisted at a revision that does not exist in the database.

This makes retrying the same aggregate unsafe: an object inserted in a rolled-back transaction may issue an UPDATE instead of an INSERT; an object updated in a rolled-back transaction may carry a revision ahead of the database.

## Decision

Persistence metadata must advance only after the owning database transaction commits.

1. Transaction-bound write sessions expose a transaction synchronization registrar with `afterCommit` and `afterRollback` callbacks.
2. JDBC repositories perform SQL and register aggregate persistence-state advancement with `afterCommit`; they must not advance the aggregate marker immediately after statement execution.
3. A newly inserted variant is marked persisted at revision zero only after commit.
4. An updated variant advances its in-memory revision only after commit.
5. Rollback callbacks must leave the aggregate persistence marker and version unchanged. The repository must not mutate the aggregate's persistence metadata before commit.
6. The JDBC unit of work executes commit first, then after-commit callbacks, then closes the connection. On operation or commit failure it rolls back, invokes rollback callbacks, then closes.
7. Callback failures after a successful database commit are reported as synchronization failures and must never trigger a fictitious rollback. Implementations should make callbacks deterministic and non-throwing; callback failures require operational logging/alerting.
8. Callbacks execute once, in registration order, and registration is rejected after transaction completion begins.

## Why not restore a snapshot on rollback?

Restoration would require capturing and coordinating mutable persistence metadata across every aggregate and repository. Deferring the metadata transition is simpler and avoids exposing transient, uncommitted persistence state to callers.

## Consequences

- The synchronization contract belongs to the write-session SPI, not to Product domain lifecycle behavior.
- Non-JDBC adapters must implement equivalent commit/rollback semantics or document that their transaction is not durable.
- Repository calls must be sequential within one JDBC transaction.
- Integration tests must reuse the same aggregate instance after rollback and prove that retry chooses INSERT for a rolled-back insert and the original revision for a rolled-back update.
- A successful SQL statement is not equivalent to a successful persistence operation; the enclosing unit of work's commit is authoritative.
