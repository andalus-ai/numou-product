# Product traceability characteristics and ownership boundaries

## Purpose

Product describes what traceability characteristics apply to an offering or
one of its variants/SKUs. It does not become the system of record for the
physical or digital instances being traced.

M7 standardizes capability identifiers that consumers can recognize while
preserving the existing ProductCapability scope model.

## Standard capability identifiers

| Identifier | Meaning at Product-definition level |
| --- | --- |
| traceability.lot-tracked | The relevant product scope requires lot/batch-level identity in an operational context. |
| traceability.serial-tracked | The relevant product scope requires individual-instance identity. |
| traceability.expiry-dated | Expiry/best-before data is relevant to operational handling. |
| traceability.origin-tracked | Origin/provenance information is required by a consuming workflow. |

The identifiers are exposed by TraceabilityCapabilities. They are stable
namespaced identifiers, not a closed enum. Consumers may define governed
extensions in their own namespaces.

## Scope

Use the existing CapabilityScope to state where a characteristic applies:

- PRODUCT: default characteristic for the product definition.
- VARIANT: applies only to a specific variant.
- SKU: applies only to a specific stock keeping unit.

A more specific scope must not be silently generalized to sibling variants or
SKUs. Capability definition/version validation remains governed by the
capability extension contract and its owning application boundary.

## Identity ownership

| Concept | Owner | Product relationship |
| --- | --- | --- |
| Product / variant / SKU identity | Product | Owns canonical definitions and stable IDs. |
| Lot or batch identity and lifecycle | Inventory / operational domain | Product may declare traceability.lot-tracked. |
| Individual serialized instance identity | Inventory, Asset, Device, or another instance-owning capability | Product may declare traceability.serial-tracked. |
| Expiry, best-before dates on stock | Inventory / supply-chain capability | Product may declare traceability.expiry-dated. |
| Origin, custody, transformation and provenance records | Supply Chain / Logistics / Manufacturing or regulated domain | Product may declare traceability.origin-tracked. |
| Shipment handling unit and SSCC | Logistics | Never a Product or packaging identifier. |
| Barcode/QR/RFID/NFC decoding and device identity | Alhambra hardware / integration | Product only resolves identifiers through published contracts. |

Product must not store serial-number lists, lot balances, expiry per stock
unit, custody events, recall cases, warehouse locations, or handling-unit
contents. Those facts have operational lifecycles and concurrency boundaries
owned elsewhere.

## Identifier relationship

Product identifiers (including GTIN) identify a product, SKU, or packaging
trade item. They do not identify a particular manufactured or received instance.

An operational serial, lot, or handling-unit code must be namespaced and
uniquely governed by its owning capability. It must not be inserted into the
Product identifier registry merely because it is printed as a barcode or QR
code. A scanner carrier is not an identity owner.

Consumers may resolve a GTIN to Product/SKU/packaging definition, then use
their own instance/lot resolver for the decoded instance identifier. Composite
codes may carry multiple application identifiers; parsing and routing those
elements belongs to the scanning/operational integration boundary, not the
Product domain.

## Compatibility and policy

- Capability declarations are additive and optional.
- Lot tracking and serial tracking are not assumed mutually exclusive.
- A capability's presence is a product-definition characteristic, not proof
  that operational records exist or that a workflow has completed.
- Consumers must validate that the selected capability definition/version is
  supported before enforcing behavior.
- Do not infer traceability requirements from ProductType, classification,
  packaging level, or barcode symbology.
- Do not introduce Product-level SerialNumber, Lot, Batch, Expiry,
  OriginRecord, or TraceabilityEvent aggregates.

## Follow-up integration

A future cross-capability contract may define how Inventory, Logistics,
Manufacturing, Asset, and Device capabilities consume these declarations.
That contract must specify idempotency, tenant/issuer namespaces, event
versioning, retention, correction/reversal, recall queries, and authorization.
Operational records remain in their owning capabilities.
