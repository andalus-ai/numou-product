# PostgreSQL claim adapter

`PostgresIdentifierUniquenessRepository` is a JDBC adapter for the
`IdentifierUniquenessRepository` port.

## Transaction ownership

The adapter receives an already-enlisted JDBC `Connection`. It deliberately
does not acquire a connection, change auto-commit, commit, roll back, or close
the connection. A Product transaction/session factory must construct it with
the connection belonging to the active write transaction and expose it from
that transaction's `ProductWriteSession`.

Use PostgreSQL READ COMMITTED isolation for the insert-then-owner-read claim
algorithm. `INSERT ... ON CONFLICT DO NOTHING` is the unique-index race guard;
the subsequent owner read determines idempotent same-owner success versus a
conflicting owner. The adapter uses prepared statements for all values. Table
and owner-column identifiers are internal constants, never caller input.

The adapter is synchronous JDBC wrapped in `CompletionStage` for SPI
compatibility. It must be invoked on a bounded blocking worker, not an event
loop. Create one instance per transaction/session and do not share it across
threads.

## Scope normalization

GLOBAL keys bind empty tenant and issuer dimensions. TENANT keys bind tenant
and an empty issuer. SUPPLIER, MANUFACTURER, and CUSTOM bind both tenant and
issuer. Product and SKU claims use separate tables.

## Remaining integration work

This adapter is not itself a `ProductWriteUnitOfWork`. Product aggregate
repositories, outbox append, trusted execution-context resolution, connection
lifecycle, and transaction rollback/commit remain responsibilities of the
host persistence integration. Do not wire application handlers to this
adapter outside a transaction-bound session.

Integration tests must run against PostgreSQL and cover concurrent claim
races, same-owner idempotency, cross-tenant/global scope, issuer isolation,
owner-safe release, and rollback.
