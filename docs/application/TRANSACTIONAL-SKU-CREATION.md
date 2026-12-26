# Transactional SKU creation

`CreateSkuTransactionalHandler` is the first durable SKU write path.

1. Resolve tenant scope from `ProductExecutionContextProvider`.
2. Reject variant-bearing commands until variant lookup/persistence is included in the transaction session.
3. Verify the referenced Product through the tenant-bound session repository.
4. Claim the tenant-scoped SKU code atomically.
5. Persist the SKU and append its domain events to the same transaction's outbox.
6. Return success only after the unit of work commits.

A missing Product returns `PRODUCT_NOT_FOUND`; a duplicate code returns
`SKU_CODE_ALREADY_EXISTS`. Neither case writes the SKU or appends events.
Save or outbox failures must fail the transaction callback and roll back the
code claim and aggregate write.

## Variant boundary

The current `ProductWriteSession` exposes Product and SKU repositories but
does not expose a transaction-bound ProductVariantRepository. The existing
legacy handler can validate variants through its separate repository, but
that check cannot safely be reused here: it may execute outside the SKU
transaction and cannot guarantee tenant-consistent atomicity.

Therefore this transactional handler explicitly rejects a non-null
`variantId` with `SKU_VARIANT_VALIDATION_UNAVAILABLE`. Do not silently skip
variant ownership validation. A later slice should add variant persistence
and a transaction-bound variant port before enabling variant-bearing writes.

The legacy `CreateSkuHandler` remains unchanged for existing wiring. It
continues to use its configured repository/event publisher and should not be
mistaken for the durable PostgreSQL path.
