# ADR-011: Packaging-level trade-item identifiers

- Status: Accepted
- Date: 2026-12-28

## Context

Product already has a `Packaging` value object containing a packaging code,
name, unit, and quantity. Product and SKU identifiers have separate ownership
and claim paths. Treating a case or pallet GTIN as a SKU would conflate a trade
item's packaging identity with a stock keeping unit. Creating a new packaging
aggregate or claim registry without examining persistence would also expand
consistency boundaries prematurely.

## Decision

Represent a packaging-level GTIN assignment as the
`PackagingIdentifier` association value object, qualified by ProductId and
the existing packaging code. Classify the trade-item level with
`PackagingLevel`. Reuse `IdentifierValue` and GTIN validation. Keep
assignment optional and do not create a third aggregate or registry in this
milestone.

## Consequences

- A product may describe distinct base-unit, inner-pack, case, pallet, or
  other trade-item configurations.
- Each configured trade item may have its own GTIN; a GTIN is not required
  merely because a packaging configuration exists.
- The packaging code is local to its Product and must be qualified by ProductId.
- Product/SKU uniqueness infrastructure is not silently extended. Persistence,
  atomic claim ownership, lookup, and event integration remain follow-up work.
- Inventory lots, serials, locations, shipment handling units, and SSCC remain
  owned by Inventory/Logistics.
- Existing Product, Variant, SKU, and Packaging APIs remain source-compatible.
