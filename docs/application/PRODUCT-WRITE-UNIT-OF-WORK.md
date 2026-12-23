# Product write unit of work

## Purpose

The Product application layer needs one atomic boundary for:
- Product and SKU aggregate persistence;
- Product/SKU code claims;
- Product/SKU external-identifier claims and releases;
- transactional outbox append.

A sequence of independent repository calls is not sufficient. A process-local lock or the in-memory uniqueness adapter is not a substitute for a database transaction and unique constraints.

## SPI

The Product SPI provides four contracts:

- `ProductExecutionContextProvider`: resolves trusted tenant and optional issuer scope from the authenticated host platform.
- `ProductExecutionContext`: immutable normalized scope value. It is not a command DTO and must never be built from untrusted request fields.
- `ProductWriteUnitOfWork`: executes an asynchronous write callback and commits only after the callback completes successfully.
- `ProductWriteSession`: exposes transaction-bound Product/SKU repositories, the identifier-claim port, and transactional outbox append.

## Adapter obligations

A durable adapter must:

1. Open one transaction before invoking the callback.
2. Bind every session repository and claim operation to that same transaction/connection.
3. Enforce tenant scope from the supplied trusted context at the persistence boundary.
4. Use unique constraints for all claim keys; an application pre-check is not sufficient.
5. Append outbox records in the same transaction as aggregate and claim mutations.
6. Commit only when the callback and outbox append succeed.
7. Roll back all writes and claims if the callback throws, a returned stage fails, outbox append fails, or commit fails.
8. Complete the returned stage only after commit succeeds.
9. Reject or safely fail session operations attempted after the callback has completed.
10. Never publish external messages inside the transaction. A separate outbox dispatcher publishes committed records and retries delivery idempotently.

## Application operation ordering

### Create Product / SKU

1. Resolve trusted execution context.
2. Canonicalize the code using the Product code policy.
3. Enter the write unit of work.
4. Claim the tenant-scoped code for the newly generated aggregate ID.
5. If the claim is owned by another aggregate, return the stable duplicate-code application error without saving.
6. Save the aggregate and append its domain events to the outbox.
7. Commit.

### Add identifier

1. Resolve trusted context and normalize/validate the identifier.
2. Derive the uniqueness key from identifier type, normalized value, declared scope, and trusted tenant/issuer dimensions.
3. Enter the write unit of work and load the aggregate.
4. Claim the key for that aggregate.
5. Apply the aggregate mutation, save, and append events.
6. Commit.

### Remove or replace identifier

- Remove only the exact canonical key currently owned by the aggregate.
- Replacement must claim the new key before releasing the old key.
- Claim failure must leave the old key and aggregate unchanged.
- Release must be owner-checked.

## Error and retry semantics

- Product code conflict: `PRODUCT_CODE_ALREADY_CLAIMED`.
- SKU code conflict: `SKU_CODE_ALREADY_CLAIMED`.
- External identifier conflict: `IDENTIFIER_ALREADY_CLAIMED`.
- Infrastructure failures remain distinguishable from business conflicts and must retain correlation/trace context.
- Retried commands must be idempotent. The adapter must not convert an unknown commit outcome into a false duplicate or silently release another owner's claim.

## Current implementation status

The SPI contracts and execution-context value object are defined. No durable implementation, outbox adapter, or handler integration is included yet. The in-memory uniqueness adapter remains suitable only for tests/demo use. Application handlers still use their existing repository/event-publisher flow until a transaction-capable adapter is available.
