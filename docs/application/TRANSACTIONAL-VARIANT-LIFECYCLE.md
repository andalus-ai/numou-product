# Transactional Product Variant lifecycle

The transactional variant handlers use the trusted Product execution context and the Product write unit of work. They do not accept tenant or issuer scope from command payloads.

## Commands

- `CreateVariantTransactionalHandler`: verifies the parent Product exists in the current tenant, performs a duplicate-code preflight, persists the new DRAFT variant, and appends its creation event to the outbox.
- `ActivateVariantTransactionalHandler`: DRAFT to ACTIVE.
- `DiscontinueVariantTransactionalHandler`: ACTIVE to DISCONTINUED.
- `ArchiveVariantTransactionalHandler`: DISCONTINUED to ARCHIVED.
- `ChangeVariantAttributeTransactionalHandler`: adds or replaces an intrinsic variant attribute.
- `RemoveVariantAttributeTransactionalHandler`: removes an existing intrinsic variant attribute.

All mutations load the variant through the tenant-bound repository, invoke the aggregate's domain invariant, save it, and append raised events in the same transaction. Missing aggregates return `PRODUCT_VARIANT_NOT_FOUND`; invalid lifecycle/attribute operations return `PRODUCT_VARIANT_INVALID_STATE`.

## Concurrent updates

Variant persistence uses the revision stored on the aggregate. Updates are conditional on tenant, ID, and the expected revision; stale writes are rejected instead of overwriting newer changes. The transactional mutation handlers map this to `PRODUCT_VARIANT_CONCURRENT_MODIFICATION`. Clients should reload current state before retrying.

## Code uniqueness

Variant codes are unique within a Product and tenant, case-insensitively. The handler's lookup is a friendly preflight only. PostgreSQL V4 adds the authoritative unique index on `(tenant_id, product_id, lower(code))`, so concurrent creates cannot bypass uniqueness. A concurrent unique-index conflict is a persistence constraint failure and must be translated by the host's database-error mapping to `PRODUCT_VARIANT_CODE_ALREADY_EXISTS`.

Before V4, identify and resolve existing case-folded duplicates within each tenant/Product pair. The migration replaces the prior case-sensitive constraint.

## Rollout and wiring

These handlers are additive; existing legacy handlers remain unchanged. Register the transactional handlers in the host application's command dispatcher only when its PostgreSQL ProductWriteUnitOfWork is configured. Apply V1–V5 in order.

JDBC operations remain blocking. Execute the unit of work on a bounded worker, not an event-loop thread. Do not share a transaction session concurrently. ProductVariant domain events are appended to the transactional outbox and are not published directly by these handlers.
