# ADR-010: Transaction-Synchronized Aggregate Persistence State

- Status: Accepted and implemented for ProductVariant JDBC persistence
- Date: 2026-12-28

## Context

A JDBC repository can execute SQL successfully while the transaction is still uncommitted. Advancing the in-memory persistence marker or optimistic-lock revision at that point can desynchronize an aggregate from PostgreSQL if a later outbox operation or commit fails.

## Decision

Persistence metadata advances only after the owning database transaction commits. The Product write-session SPI exposes transaction-scoped `afterCommit` and `afterRollback` callbacks. The PostgreSQL session factory binds one registry to the write session and its variant repository; the JDBC unit of work invokes it after the physical transaction outcome is known.

- New variants become persisted at revision zero only after commit.
- Updated variants advance from revision N to N+1 only after commit.
- Rollback leaves persistence markers and revisions unchanged.
- Callback execution is once-only and ordered.
- Callback registration is rejected after transaction completion starts.
- A callback failure after commit is reported as a post-commit synchronization failure and never triggers a fictitious rollback.

## Consequences

This is transaction infrastructure, not domain lifecycle behavior. The registry is transaction-local and not thread-safe; repository operations must be sequential. Other aggregate repositories must adopt the same rule before equivalent rollback-retry guarantees can be claimed.

Destructive domain-event buffer consumption is not solved by this decision and requires a separate acknowledgement/restoration design.
