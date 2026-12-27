# Transactional command handler rollout

## First integrated write path

`CreateProductTransactionalHandler` is the first application command handler
that uses the durable write boundary end to end:

1. Resolve `ProductExecutionContext` from the trusted platform provider.
2. Open one `ProductWriteUnitOfWork`.
3. Atomically claim the tenant-scoped Product code.
4. Persist the Product aggregate using the session repository.
5. Append raised domain events to the session outbox.
6. Return success only after the unit of work commits.

A failed code claim returns the stable
`PRODUCT_CODE_ALREADY_EXISTS` application error without writing the
aggregate or outbox. A failed save or outbox append must fail the work stage,
causing the unit of work to roll back the code claim and all writes.

## Event delivery

This handler does not invoke `EventPublisher`. Events are appended to the
transactional outbox and are not visible to external consumers until a
separate dispatcher publishes committed records. Do not combine direct
publication and outbox append for the same event; that can create duplicates
or publish events for rolled-back writes.

## Tenant and code rules

Tenant ID is taken only from `ProductExecutionContext`; it is never accepted
from `CreateProductCommand`. The code claim key uses the Product aggregate's
trimmed code. If a deployment requires case-folding or another canonical
policy, it must apply the same policy consistently to command validation,
claim keys, repository queries, and persisted code values.

## Rollout boundary

The existing `CreateProductHandler` remains available for in-memory and
legacy wiring. Production PostgreSQL wiring should select the transactional
handler. This slice does not yet migrate the other Product/SKU command
handlers, add a dispatcher, or provide production event mappers. The host must
supply the explicit outbox event mapper required by the PostgreSQL adapter.

JDBC-backed implementations are blocking and must be invoked on a bounded
worker. Complete the write callback only after every repository operation and
outbox append has completed.
