# JDBC Product Write Unit of Work

## Responsibility

`JdbcProductWriteUnitOfWork` owns one JDBC connection and its transaction for a
Product write operation:

1. Acquire a connection from the host-provided `DataSource`.
2. Disable auto-commit and select PostgreSQL `READ COMMITTED` isolation.
3. Ask `JdbcProductWriteSessionFactory` to construct a transaction-bound
   `ProductWriteSession` using that exact connection and the trusted
   `ProductExecutionContext`.
4. Run the application callback.
5. Commit only after its returned stage succeeds; otherwise roll back.
6. Close the connection and complete the returned stage only after transaction
   finalization.

A commit failure triggers a rollback attempt. Rollback and close failures are
attached as suppressed exceptions when another failure is already present.

## Session factory contract

The factory is an adapter composition seam, not a persistence implementation.
Its implementation must construct Product/SKU repositories, the PostgreSQL
identifier claim repository and the outbox appender over the supplied
connection. It must not open a second connection or manage transaction
lifecycle. Until a concrete aggregate mapping and event serialization strategy
are supplied, this module does not claim to provide a complete PostgreSQL
Product persistence stack.

## Execution and threading

JDBC is blocking. Callers must execute this unit of work on a bounded blocking
worker rather than an event-loop thread. A transaction-bound session must not
be used concurrently. Compose repository operations sequentially; do not
dispatch parallel work against the same connection. The callback's returned
stage represents the complete lifetime of all work using the session. Do not
retain the session or use it after that stage completes.

## Trusted scope

The supplied `ProductExecutionContext` must come from the host's authenticated
context provider. Never construct it from command payload fields or
caller-controlled metadata. Tenant enforcement remains the responsibility of
the concrete repositories and database schema.

## Deliberate non-goals

This unit of work does not:
- implement Product or SKU JDBC aggregate mapping;
- implement the transactional outbox payload serializer or dispatcher;
- resolve trusted context itself;
- publish events before commit;
- make JDBC operations non-blocking;
- replace host transaction-manager integration where the host already owns the
  transaction lifecycle.

Those responsibilities remain explicit adapter/host integration work.
