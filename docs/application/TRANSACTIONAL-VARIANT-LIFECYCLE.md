# Transactional Product Variant lifecycle

The transactional variant handlers use the trusted Product execution context and the Product write unit of work. They do not accept tenant or issuer scope from command payloads.

## Commands

- `CreateVariantTransactionalHandler`: verifies the parent Product exists in the current tenant, performs a duplicate-code preflight, persists the new DRAFT variant, and appends its creation event to the outbox.
- `ActivateVariantTransactionalHandler`: DRAFT to ACTIVE.
- `DiscontinueVariantTransactionalHandler`: ACTIVE to DISCONTINUED.
- `ArchiveVariantTransactionalHandler`: DISCONTINUED to ARCHIVED.
- `ChangeVariantAttributeTransactionalHandler`: adds or replaces an intrinsic variant attribute.
- `RemoveVariantAttributeTransactionalHandler`: removes an existing intrinsic variant attribute.
- `UpdateVariantDetailsTransactionalHandler`: changes the canonical variant code and/or name while retaining the stable variant ID.

All mutations load the variant through the tenant-bound repository, invoke the aggregate's domain invariant, save it, and append raised events in the same transaction. Missing aggregates return `PRODUCT_VARIANT_NOT_FOUND`; invalid lifecycle/attribute operations return `PRODUCT_VARIANT_INVALID_STATE`. Updating code/name raises `ProductVariantDetailsChanged` only when a value actually changes. Archived variants cannot be modified.

## Concurrent updates

Variant persistence uses the revision stored on the aggregate. Updates are conditional on tenant, ID, and the expected revision; stale writes are rejected instead of overwriting newer changes. The transactional mutation handlers map this to `PRODUCT_VARIANT_CONCURRENT_MODIFICATION`. Clients should reload current state before retrying.

## Code uniqueness

Variant codes are unique within a Product and tenant, case-insensitively. The handler's lookup is a friendly preflight only. PostgreSQL V4 adds the authoritative unique index on `(tenant_id, product_id, lower(code))`, so concurrent creates cannot bypass uniqueness. The PostgreSQL adapter recognizes SQLSTATE `23505` only when the violated constraint is `uq_numou_product_variant_product_code_ci`, and raises `ProductVariantCodeAlreadyExistsException`. The create and mutation application handlers translate that specific failure to `PRODUCT_VARIANT_CODE_ALREADY_EXISTS`; unrelated unique violations and database failures are not disguised.

Before V4, identify and resolve existing case-folded duplicates within each tenant/Product pair. The migration replaces the prior case-sensitive constraint.

## Rollout and wiring

These handlers are additive; existing legacy handlers remain unchanged. Register the transactional handlers in the host application's command dispatcher only when its PostgreSQL ProductWriteUnitOfWork is configured. Apply V1–V5 in order.

JDBC operations remain blocking. Execute the unit of work on a bounded worker, not an event-loop thread. Do not share a transaction session concurrently. ProductVariant domain events are appended to the transactional outbox and are not published directly by these handlers.


## Product and SKU lifecycle consistency

Product and Variant retain independent lifecycle state machines; discontinuing a Product does not implicitly discontinue all of its Variants. The write boundary nevertheless prevents new downstream assortment from being attached to retired records:

- New Variants cannot be created when the parent Product is DISCONTINUED or ARCHIVED (`PRODUCT_NOT_AVAILABLE`).
- New SKUs cannot be created for a DISCONTINUED or ARCHIVED Product (`PRODUCT_NOT_AVAILABLE`).
- A SKU may reference only a Variant belonging to the same Product and tenant.
- A new SKU may reference a DRAFT or ACTIVE Variant, but not a DISCONTINUED or ARCHIVED Variant (`PRODUCT_VARIANT_NOT_AVAILABLE`).
- Existing SKU and Variant history remains intact; this rule does not cascade lifecycle changes or rewrite historical references.

The Product/Variant checks occur in the same trusted, tenant-scoped write unit of work as the SKU/Variant creation. Database foreign keys remain the final referential-integrity authority.
