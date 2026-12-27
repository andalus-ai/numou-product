# ADR-009: Transactional Product Variant identity updates

- Status: Accepted
- Date: 2026-12-28

## Context

A Product Variant has a stable ID and tenant/Product-scoped code. Its code and name are canonical Product-domain identity/details, not Marketplace or POS projections. Updates must preserve the stable ID, emit a domain event, and participate in the existing write transaction and optimistic locking.

## Decision

Add `ProductVariant.changeDetails(code, name)` and `UpdateVariantDetailsTransactionalHandler`. The aggregate normalizes nonblank values, no-ops when unchanged, and raises `ProductVariantDetailsChanged` when either value changes. The handler uses the trusted execution context, tenant-bound repository, optimistic revision check, and transactional outbox.

The PostgreSQL unique index `uq_numou_product_variant_product_code_ci` remains authoritative. The adapter translates only SQLSTATE 23505 for that named index to `ProductVariantCodeAlreadyExistsException`. The application boundary maps it to `PRODUCT_VARIANT_CODE_ALREADY_EXISTS`. Other database failures remain failures and are not disguised as duplicate-code errors.

## Consequences

- Code and name updates retain the variant ID.
- Stale revisions map to `PRODUCT_VARIANT_CONCURRENT_MODIFICATION`.
- Duplicate code conflicts map to `PRODUCT_VARIANT_CODE_ALREADY_EXISTS`, including concurrent updates.
- Product/tenant scope is enforced by repository predicates and the unique index.
- Host command dispatchers must register the new handler.
