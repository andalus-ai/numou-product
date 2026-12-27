# Transactional SKU creation

SKU creation resolves tenant scope from the trusted execution-context provider
and runs through one Product write unit of work.

1. Verify the Product exists in the trusted tenant.
2. If a variant ID is supplied, load it through the same tenant-bound write
   session and verify that its owning Product ID equals the command Product ID.
3. Claim the tenant-scoped SKU code atomically.
4. Save the SKU and append its domain events to the transactional outbox.
5. Commit all writes together.

A missing variant or a variant owned by another Product returns
`PRODUCT_VARIANT_NOT_FOUND`. Tenant scoping means a variant belonging to a
different tenant is indistinguishable from a missing variant. The PostgreSQL
composite foreign key is a second line of defense against cross-product or
cross-tenant references.

The handler does not publish integration events directly. Existing legacy
SKU handlers remain available for legacy wiring, but the transactional path
now supports both variant-free and variant-bearing SKUs.
