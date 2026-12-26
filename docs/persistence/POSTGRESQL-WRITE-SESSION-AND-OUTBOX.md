# PostgreSQL write-session composition and transactional outbox

## Composition

PostgresJdbcProductWriteSessionFactory composes the Product repository, SKU
repository, identifier-claim adapter, and outbox appender over the exact JDBC
connection supplied by JdbcProductWriteUnitOfWork. Tenant scope comes only
from the trusted ProductExecutionContext.

The host wires JdbcProductWriteUnitOfWork with a DataSource and
PostgresJdbcProductWriteSessionFactory, and supplies a ProductOutboxEventMapper.
The host remains responsible for the DataSource, PostgreSQL driver, trusted
execution context, and event mapping/serialization.

## Event contract boundary

The shared foundation DomainEvent exposes only eventId, occurredAt, and
eventType. It deliberately does not expose aggregate identity, tenant
identity, schema version, or a wire payload.

ProductOutboxEventMapper supplies the missing persistence metadata through
ProductOutboxEventDescriptor: stable aggregate type and UUID, positive event
schema version, and JSON payload from an explicit allow-listed serializer.

The adapter uses event identity, type, and occurrence time from the event.
Tenant ID always comes from trusted execution context. Do not use toString(),
Java serialization, arbitrary reflection, or untrusted class names for event
serialization. SQL casts the payload to PostgreSQL jsonb, avoiding a
driver-specific JSON type or a JSON library dependency in this module.

## Atomicity

appendToOutbox inserts on the same transaction connection as aggregate writes
and identifier claims. It does not publish to a broker. Any mapping,
serialization, SQL, or uniqueness failure completes the append stage
exceptionally; the enclosing unit of work must roll back the entire
transaction.

Outbox delivery, leasing, retry policy, dead-letter handling, and consumer
idempotency remain a separate worker/runtime concern. Delivery is at-least-once.

## Operational constraints and validation

JDBC is blocking and must run on a bounded blocking worker. Do not issue
concurrent operations against one session/connection. Complete the write
callback only after repository calls and outbox append have completed.

This slice adds concrete session composition and transactional append. It
does not add a broker dispatcher or production event registry. The host must
provide and test its mapper against stable event contracts. PostgreSQL
integration tests must verify JSONB validation, duplicate event IDs, tenant
isolation, and rollback of aggregate/claim/outbox writes as one unit.
