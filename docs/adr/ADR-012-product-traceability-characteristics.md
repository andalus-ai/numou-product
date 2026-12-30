# ADR-012: Product traceability characteristics and instance ownership

- Status: Accepted
- Date: 2026-12-30

## Context

Products may require lot, serial, expiry, or origin traceability across
grocery, manufacturing, software/device, asset, and supply-chain workflows.
Product already has canonical Product/Variant/SKU identities and a
namespaced, scoped ProductCapability value object. Operational lots, serial
instances, custody, expiry-on-stock, and handling units have separate
lifecycles and concurrency requirements.

## Decision

Publish stable standard capability identifiers:
- traceability.lot-tracked
- traceability.serial-tracked
- traceability.expiry-dated
- traceability.origin-tracked

Represent declarations through the existing ProductCapability and
CapabilityScope types. Do not add traceability aggregates or instance
identifiers to Product. Consumers own operational instance records and their
identifier namespaces.

## Consequences

- Product can communicate traceability characteristics without becoming an
  inventory or logistics system.
- Declarations can be made at Product, Variant, or SKU scope.
- Lot and serial tracking may coexist.
- Barcode/QR/RFID/NFC are carriers; they do not determine identity ownership.
- Consumers must validate capability definition versions and operational
  policy in their own application boundary.
- Existing Product, SKU, Packaging, and identifier persistence remain
  unchanged; no migration is required for this additive vocabulary.

## Alternatives considered

1. Store serials/lots directly on Product or SKU — rejected because
   operational instances have independent lifecycle and volume.
2. Treat every serial/lot barcode as a Product identifier — rejected because
   it conflates trade-item identity with instance identity.
3. Add a closed ProductTraceabilityMode enum — rejected because the existing
   namespaced ProductCapability model already supports extensible declarations.
