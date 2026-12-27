# Product Identifier Model

Status: proposed canonical domain contract
Scope: `numou-product`
Decision record: ADR-004

## 1. Purpose

Provide one channel-neutral model for identifiers that identify Products, ProductVariants, SKUs, and packaging trade items. Barcode and QR are carriers/representations of identifiers; they are not separate product identities.

This model extends the existing ProductIdentifier and SkuIdentifier concepts. It must not introduce a competing Product or SKU aggregate.

## 2. Concepts and ownership

- **Identifier scheme** describes the semantics and validation rules of a code (for example GTIN-13, UPC-A, an internal SKU scheme, or a manufacturer part-number scheme).
- **Identifier value** is the normalized value within a scheme and issuer namespace.
- **Issuer/namespace** defines who assigned the value and the scope in which it is unique.
- **Assignment** links an identifier to exactly one identifiable subject for a validity interval.
- **Symbology/carrier** describes how a value is encoded for machine reading (EAN-13, Code 128, QR Code, Data Matrix, RFID/EPC, NFC, etc.).
- **Rendered artifact** is a generated SVG/PNG/PDF label or symbol. It is derived output, never the source of identity.

Product owns product, variant, SKU, and product-packaging identity assignments. It does not own warehouse locations, inventory lots, shipment logistic units, assets, parties, or device identities. Those contexts may reference Product identifiers or own their own identifiers.

## 3. Assignment target

An assignment targets one explicit subject type:
- Product
- ProductVariant
- SKU
- ProductPackaging (packaging level / trade item)

Do not infer target from a code prefix. Do not attach the same assignment to several targets. If a packaging level is not yet modelled as an independent identity, defer packaging-level assignments rather than storing an ambiguous free-form target.

The existing ProductIdentifier and SkuIdentifier APIs remain compatible during migration. New shared concepts must not force a breaking rename of those public types in this milestone.

## 4. Scheme and namespace

An identifier is interpreted by the tuple:

`(scheme, namespace, normalizedValue)`

Uniqueness is enforced against that tuple plus the trusted ownership scope required by the scheme:
- Global standard identifiers: scheme + global namespace + normalized value.
- Tenant-internal identifiers: scheme + tenant namespace + normalized value.
- Manufacturer identifiers: scheme + issuer identity + normalized value.
- Supplier identifiers: scheme + tenant + supplier issuer + normalized value.
- Custom identifiers: scheme + tenant + explicitly configured namespace + normalized value.

The issuer and tenant are trusted platform/application context, not values trusted from an arbitrary client payload. The domain receives validated identity/namespace value objects; adapters derive authorization and tenant scope.

Do not assume all GTIN values are valid merely because they have the expected length. Scheme validators must check character set, length, check digit, and scheme-specific constraints. Keep standards validation versioned so rule updates do not silently reinterpret historical assignments.

## 5. Lifecycle and history

Assignments have explicit states and validity:
- A candidate identifier can be registered and validated before assignment.
- An active assignment can be superseded or revoked, but its historical record is retained.
- An identifier must not be silently reassigned to another subject while an active or historically protected claim exists.
- Reassignment requires an explicit release/retirement policy and an auditable transition.
- Validity intervals use a consistent instant/time-zone policy at the application boundary.

Do not add identifier lifecycle states to Product or SKU lifecycle. Identifier changes must not implicitly activate, discontinue, or archive the subject.

## 6. Normalization and validation

Preserve the submitted/display value separately from its canonical comparison value when formatting matters. Normalization is scheme-specific; never globally strip punctuation or leading zeroes. In particular, GTIN/UPC/EAN values are strings, not numbers.

Validation results should identify the scheme and ruleset version and return structured violations. A failed validation must not create an active assignment.

## 7. Barcode, QR and electronic carriers

A carrier is separate from the identifier:
- Linear symbologies include EAN-8, EAN-13, UPC-A, UPC-E, ITF-14, Code 128, Code 39, and GS1-128.
- 2D symbologies include QR Code, GS1 Digital Link QR, Data Matrix / GS1 DataMatrix, PDF417, and Aztec.
- Electronic carriers include RFID/EPC and NFC where a relevant identifier scheme defines their payload semantics.

One identifier may have multiple carrier representations. A carrier payload may contain additional structured data (for example GS1 Application Identifier data); parse and validate that data as a versioned payload, not as an opaque replacement for product identity.

A QR code containing an arbitrary URL is not automatically a Product identifier. A GS1 Digital Link URI can resolve a product identifier and optional qualified attributes. Resolution policy, authorization, redirects, and tenant access belong to application/API services.

## 8. Events and idempotency

Publish facts only after the owning transaction commits. Candidate event names:
- `ProductIdentifierRegistered`
- `ProductIdentifierValidated`
- `ProductIdentifierAssigned`
- `ProductIdentifierSuperseded`
- `ProductIdentifierRevoked`

Events carry stable assignment/subject IDs, scheme, safe normalized identifier reference, schema version, occurrence time, and platform correlation metadata. Do not leak tenant-private or supplier-private values to unauthorized consumers. Consumers must be idempotent and tolerate duplicate/out-of-order delivery.

## 9. Persistence and concurrency

The SPI/application boundary must expose owner-aware atomic claim/release semantics. A read-before-write existence check is only a usability preflight. Production persistence must enforce the applicable composite uniqueness constraints and coordinate identifier claims with aggregate writes in one transaction. A failed aggregate write must not leave a dangling claim; a failed claim must not partially mutate the aggregate.

In-memory implementations are for tests/demo only. Tenant and issuer scope must be tested under concurrent assignment attempts.

## 10. Migration and compatibility

1. Inventory all existing ProductIdentifier and SkuIdentifier fields, commands, events, repositories, and tests before changing implementation.
2. Map each existing identifier type to a scheme and explicit namespace without changing its externally visible value.
3. Preserve existing public constructors/accessors or provide a staged deprecation adapter.
4. Backfill normalized comparison values and scope metadata deterministically; report collisions for manual resolution, never auto-merge.
5. Introduce new APIs/events additively; version breaking event payload changes.
6. Remove legacy representations only in a separate approved migration after all consumers move.

## 11. Explicit non-goals

This model does not implement barcode image rendering, scanner device drivers, POS lookup workflows, inventory lot/serial traceability, shipment SSCC ownership, location GLNs, price/catalog behavior, or digital product passport content. Those are separate capabilities consuming the identifier contract.
