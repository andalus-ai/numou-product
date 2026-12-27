# ADR-006: Persist Product Variants in the Product write transaction

- Status: Accepted
- Date: 2026-12-27

## Context

ProductVariant is already a Product-domain aggregate with its own lifecycle
and descriptive attributes. PostgreSQL SKU persistence already stores an
optional `variant_id`, but the transactional write session did not expose a
variant repository. Transactional SKU creation consequently rejected every
variant-bearing command, and the database did not enforce that a referenced
variant belonged to the same Product and tenant.

## Decision

Expose ProductVariantRepository through ProductWriteSession and compose its
PostgreSQL implementation using the exact connection owned by the write unit
of work. Persist variant attributes in a child table. Rehydrate variants
without raising domain events. Add composite foreign keys so a SKU's optional
variant belongs to the same tenant and Product as the SKU.

## Consequences

- Variant and SKU changes can participate in one atomic transaction and
  transactional outbox.
- The tenant is supplied by trusted adapter composition, never by a command.
- Existing non-null SKU variant references must be reconciled before applying
  V3.
- Physical variant deletion is restricted while SKUs reference it; lifecycle
  transitions are preferred.
- JDBC operations remain blocking and must run on bounded worker threads.
