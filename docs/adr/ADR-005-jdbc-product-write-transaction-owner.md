# ADR-005: JDBC Product Write Transaction Owner

- Status: Accepted
- Date: 2026-12-25

## Context

The Product SPI defines a write session and unit-of-work contract, and the
PostgreSQL identifier claim adapter accepts a caller-owned connection. The
repository did not yet provide a concrete owner for connection acquisition,
transaction completion and cleanup. Implementing aggregate persistence and
outbox serialization is a separate concern because Product domain mapping and
the shared DomainEvent serialization contract must be explicit.

## Decision

Add a JDBC unit-of-work adapter that owns a single connection for one write
callback. A session factory composes all transaction-bound capabilities over
that exact connection. The unit of work commits after successful callback
completion, rolls back failed operations, attempts rollback after commit
failure, and always closes the connection.

The adapter uses PostgreSQL READ COMMITTED isolation to align with the
identifier claim adapter's insert-then-owner-read algorithm. The host supplies
the DataSource and the session factory.

## Consequences

- Transaction lifecycle is now concrete and independently reusable.
- Product/SKU repository mapping and transactional outbox append remain
  explicit work; no placeholder implementation is presented as production
  persistence.
- JDBC work must run on a bounded blocking worker and a session must not be
  used concurrently.
- Hosts with an existing transaction manager may provide a compatible session
  factory or choose a host-native unit-of-work implementation instead.
