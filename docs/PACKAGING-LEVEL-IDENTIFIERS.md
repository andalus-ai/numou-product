# Packaging-level identifiers

## Purpose

A product can have multiple trade-item packaging configurations, each of which
may carry its own GTIN. The same Product can therefore have a base unit, inner
pack, case, and pallet packaging identity without creating another Product or
SKU identity.

## Domain model

- `Packaging` remains the existing packaging configuration value object.
- `PackagingLevel` classifies the trade-item level: `BASE_UNIT`,
  `INNER_PACK`, `CASE`, `PALLET`, or `OTHER_TRADE_ITEM`.
- `PackagingIdentifier` associates a validated GTIN with a packaging code
  scoped by `ProductId` and its trade-item level.
- GTIN-8/12/13/14 and generic GTIN validation reuse the canonical
  `IdentifierValue` and `IdentifierScheme` rules. Leading zeroes remain
  significant.
- Assignment is optional. A packaging configuration does not automatically
  require a GTIN.

The packaging code identifies the existing `Packaging` value within the
Product definition; it is not a globally unique identifier. The ProductId
qualifies that local key.

## Boundaries

This is an association value object, not a new aggregate root and not a third
identifier registry. Product identity remains canonical. SKU identifiers
remain SKU-owned. Product packaging GTINs identify trade items at packaging
levels.

The following are explicitly different identities and remain outside this
model:

- Inventory lots, batches, and serial instances.
- Warehouse bins and locations.
- Shipment handling units and SSCC.
- Scanner/camera/RFID/NFC device identities and decoded payloads.
- Label rendering, printing, and channel-specific listing codes.

Alhambra hardware owns scanner/device integration. Inventory and Logistics
own stock, traceability, handling-unit, and shipment lifecycles.

## Persistence and assignment lifecycle

This milestone defines the domain association only. It does not yet create a
packaging aggregate, alter the existing Product/SKU claim tables, or claim
transactional persistence for packaging identifiers. Before enabling writes,
the next integration slice must:

1. Inventory the existing packaging persistence representation and migrations.
2. Decide whether packaging definitions are persisted with Product or through
   a dedicated child table while preserving the Product aggregate boundary.
3. Extend atomic uniqueness claims and identifier lookup to a typed packaging
   target without introducing a parallel registry.
4. Persist assignment changes in the same transaction/outbox boundary as the
   owning Product write.
5. Add PostgreSQL tests for duplicate GTIN claims, tenant/issuer scope,
   rollback, and Product/package ownership.

Do not implement this by reusing a SKU claim as if a package were a SKU.

## Quantity and hierarchy

The existing `Packaging.quantity` describes the quantity of its unit in that
packaging configuration. It does not by itself establish a complete packaging
hierarchy. Parent-child packaging composition and conversion rules require
explicit modelling in a later slice; do not infer that one case contains a
particular number of inner packs from labels or names.
