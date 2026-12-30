# Product Capability Contract

Status: baseline architecture contract
Scope: `andalus-ai/numou-product`
Audience: Product capability maintainers and consuming Numou bounded contexts

## 1. Purpose

The Product capability owns the canonical, reusable definition of an offering. It is not a sales channel, inventory system, pricing engine, order system, or ecommerce application. A Product may be consumed by POS, retail, ecommerce, procurement, manufacturing, service, accounting, logistics, and ERP capabilities.

The capability must remain usable in a modular monolith and extractable as an independently deployed service without changing its domain semantics.

## 2. Ownership boundary

Product owns:
- Product identity, descriptive identity, type, and lifecycle.
- Product-level identifiers and identifier types.
- Product variants and their lifecycle.
- SKU identity and SKU-level identifiers.
- Product specifications, attribute definitions, and option definitions.
- Reusable classification schemes and classification nodes.
- Product-to-classification associations.
- Product bundles and bundle component references.
- Domain events describing committed Product state changes.

Product does not own:
- Prices, price lists, discounts, promotions, taxes, or quotations.
- Available-to-promise, stock balances, reservations, warehouses, or replenishment.
- Customers, suppliers, parties, contracts, or account relationships.
- Shopping carts, orders, checkout, invoices, payments, or subscriptions.
- Channel listings, merchandising campaigns, search ranking, or storefront content.
- Manufacturing bills of material or production routing.

A consumer may maintain its own context-specific projection or aggregate. It must reference canonical Product identities rather than copy Product domain logic.

## 3. Aggregate and consistency rules

The current documented aggregate boundaries are:
- Product
- ProductVariant
- ProductSpecification
- Sku
- ClassificationScheme
- ClassificationNode
- Bundle

Rules:
1. Each aggregate owns its invariants and transaction boundary.
2. Cross-aggregate references use stable identifiers, not live aggregate object references.
3. Do not introduce a transaction spanning multiple aggregate roots to simulate a single aggregate.
4. ProductClassification remains an association/value object; it is not a new aggregate root unless a separately documented invariant requires it.
5. Bundle components reference Product/SKU identities. They do not embed mutable copies of the referenced aggregate.
6. Collection mutation must preserve encapsulation; callers must not be able to mutate internal collections.
7. Domain constructors and factories must reject invalid state rather than rely on application handlers to repair it.

Any change to these boundaries requires an ADR describing the invariant, concurrency implications, migration impact, and consuming-context impact.

## 4. Lifecycle and immutability

The documented Product lifecycle is ordered and one-way:

`DRAFT -> ACTIVE -> DISCONTINUED -> ARCHIVED`

- Reject illegal transitions with the domain's state-transition exception.
- Do not add a reversible `INACTIVE` state as a shortcut for channel visibility or temporary availability.
- A channel-specific inactive/unpublished state belongs to the channel/catalog context.
- Archived records are immutable except for explicitly approved metadata that does not alter historical business meaning.
- Apply equivalent explicit lifecycle rules to variants, SKUs, bundles, and classification structures; do not assume their state machines are identical.

## 5. Identity, identifiers, and uniqueness

- ProductId, ProductVariantId, SkuId, and other IDs are stable domain identities.
- Product identifiers and SKU identifiers are distinct concepts and must not be conflated.
- Human-readable codes are not substitutes for internal IDs.
- Product code and SKU code uniqueness must be enforced atomically by the persistence/application boundary, not by a non-atomic check-then-save sequence alone.
- Identifier uniqueness scope is explicit: GLOBAL uses type + normalized value; TENANT adds tenant; SUPPLIER, MANUFACTURER, and CUSTOM add tenant + issuer.
- Product and SKU identifiers remain separate uniqueness namespaces.
- Tenant and issuer ownership belong to the platform/adapter boundary; the pure domain must not acquire persistence-specific tenant fields.
- `IdentifierUniquenessKey` carries the canonical key dimensions in the SPI boundary. Its tenant/issuer values must come from trusted platform context.
- `IdentifierUniquenessRepository` exposes owner-aware atomic claim/release operations for Product/SKU identifiers and tenant-scoped Product/SKU codes. Existence reads are preflight only; they do not provide concurrency safety.
- The in-memory implementation is process-local for tests/demo only. Production adapters must use database unique constraints and transactionally coordinate claims with aggregate writes.

See ADR-003 and `docs/persistence/IDENTIFIER-UNIQUENESS-SCHEMA.md` for the scope decision, schema, and concurrency contract.

## 6. Specifications and attributes

- Attribute definitions describe a typed schema; attribute values are data conforming to that schema.
- Keep schema definitions separate from product/variant values.
- Validate requiredness, type, allowed options, and cardinality at the application/domain boundary.
- Preserve stable attribute identifiers when labels are renamed or localized.
- Store locale-independent machine identifiers separately from translated display labels.
- Do not encode arbitrary JSON maps as an excuse to skip validation or versioning.
- Changes to a specification used by existing products need an explicit compatibility/versioning policy before mutable shared definitions are introduced.

## 7. Classification

- A Product may be associated with multiple classification schemes.
- Scheme/node identity is independent from a product's association to that node.
- Moving or archiving a node must not silently rewrite historical product associations.
- Define cycle prevention, parent ownership, and archived-node behavior in the ClassificationNode aggregate.
- Classification labels may be localized; stable node IDs and machine codes must not depend on locale.

## 8. Events and integration

- Domain events describe facts that have occurred; they are not commands.
- Events are created by domain behavior and published only after the owning transaction commits.
- If durable integration delivery is required, use a transactional outbox in the adapter/infrastructure layer; never claim an in-memory publisher provides durability.
- Event payloads must carry stable IDs, schema version, occurrence time, and correlation/causation metadata where available in the platform contract.
- Do not put secrets, credentials, or unnecessary personal data in events.
- Consumers must be idempotent and tolerate duplicate and out-of-order delivery.
- Breaking event changes require a new schema version or an explicit compatible evolution plan.

## 9. Tenant isolation and security

- Tenant context is resolved and enforced at the application/adapter boundary.
- Every persistence lookup and uniqueness scope must be tenant-safe where data is tenant-owned.
- Never trust a tenant identifier supplied only by an untrusted request payload.
- Cross-tenant access must fail closed; tests must cover same-ID records across tenants.
- Authorization is enforced by the application/API boundary, not by domain objects.
- Audit actor and tenant metadata should be attached by the platform integration, not embedded as framework dependencies in the pure domain.

## 10. API and consumer compatibility

- Expose Product IDs and versioned contracts, not persistence entities.
- Keep channel-specific names and state machines in the consuming bounded context (for example CatalogProduct and PosProduct).
- Consumers must not introduce another canonical Product aggregate under the foundation package.
- API and event compatibility must be tested independently from internal Java package structure.
- Deprecations require a migration path and a removal target; avoid indefinitely maintaining parallel domain models.

## 11. Required quality gates

Every change should include the applicable checks:
- Unit tests for value-object validation, aggregate invariants, and legal/illegal transitions.
- Architecture tests proving domain purity and forbidden dependency boundaries.
- Application tests for duplicate handling, authorization/tenant scoping, and event publication behavior.
- Persistence integration tests for uniqueness races, transaction rollback, and tenant isolation once a durable adapter exists.
- Contract tests for public API/event compatibility.
- Build and test execution on the repository's supported Java/Maven toolchain.

Do not report a check as passing unless it was actually executed and its result is available.

## 12. Change process

For changes that alter domain semantics, add an ADR under `docs/adr/` containing:
- Context and invariant being protected.
- Decision and alternatives considered.
- Aggregate/transaction and concurrency implications.
- Event/API compatibility.
- Data migration and rollback strategy.
- Impact on POS, Catalog, Retail, Ecommerce, Procurement, Manufacturing, Service, and ERP consumers.

This contract is a guardrail, not a substitute for executable tests. Implementation and CI must progressively enforce each rule.


## 13. Domain-neutral product semantics (M1)

The Product foundation must distinguish independent dimensions rather than encode them in one expanding type enum:

- **Identity and lifecycle:** canonical Product identity and its governed lifecycle.
- **Nature:** broad offering/delivery nature (for example physical, digital, service, or a combination where the domain requires it).
- **Capabilities:** validated, composable characteristics or behaviors (for example measurable, serializable, perishable, or licensable). Capability identifiers must be stable and governed; do not use arbitrary unvalidated string maps.
- **Classification:** membership in independently governed taxonomies. Classification labels do not imply behavior.
- **Structure:** variants, SKUs, bundles, and packaging retain distinct semantics and existing aggregate boundaries.
- **Commercial arrangement:** subscription, fee, pricing, billing, and sales terms belong to their owning commercial capabilities, not Product nature.

A product may combine compatible nature and capability values. Compatibility constraints must be explicit. Do not add industry-specific ProductType values for grocery, manufacturing, software, healthcare, or other domains.

### Legacy ProductType compatibility

The existing `ProductType` values must not be silently removed or reinterpreted. Inventory their code, persistence, API, event, and consumer usages before implementation. Introduce new semantics additively with explicit mappings and tests. In particular, `SUBSCRIPTION`, `FEE`, and `BUNDLE` are migration cases because they describe commercial or structural concepts rather than mutually exclusive product natures. Preserve Product IDs, lifecycle behavior, aggregate boundaries, and event meaning.

See `docs/adr/ADR-004-product-nature-capability-separation.md`.


## 14. Identifier resolution

Product identifier resolution accepts the same validated, namespace-qualified key used by the atomic identifier-claim boundary and returns typed Product/SKU owner references only. It must not introduce a parallel registry, infer a scheme from an arbitrary payload, or bypass trusted tenant/issuer context. Callers load the owning aggregate and enforce authorization and lifecycle policy. Barcode/QR decoding and device integration remain outside Product.

## 15. Packaging-level trade-item identifiers

- The existing `Packaging` value object describes a packaging configuration; it is not a SKU, inventory unit, or logistics handling unit.
- `PackagingLevel` distinguishes base unit, inner pack, case, pallet, and other trade-item levels.
- `PackagingIdentifier` associates a validated GTIN with an existing packaging code qualified by ProductId. It is an association value object, not a new aggregate or identifier registry.
- Packaging identifiers are optional. Reuse the canonical `IdentifierValue` and GTIN validation; preserve leading zeroes.
- Do not model lots, serial instances, locations, shipment handling units, or SSCC as Product packaging identifiers. Those remain with Inventory/Logistics.
- Persistence and atomic claim/lookup integration must be designed against the actual Product packaging storage and transaction boundary before write handlers are enabled. Do not reuse SKU claims for packaging.


## 16. Traceability characteristics and instance ownership

- Product may declare the standard namespaced capabilities traceability.lot-tracked, traceability.serial-tracked, traceability.expiry-dated, and traceability.origin-tracked.
- Declarations reuse ProductCapability and CapabilityScope (PRODUCT, VARIANT, SKU). A narrower scope must not be generalized to sibling variants or SKUs.
- These are product-definition characteristics only. Product does not own lot/batch records, serial instances, stock expiry, provenance/custody events, recall cases, handling units, or SSCC.
- Product/Variant/SKU/Packaging GTINs identify trade-item definitions, not individual received/manufactured instances.
- Operational instance identifiers must be namespaced and uniquely governed by the capability that owns their lifecycle. Barcode/QR/RFID/NFC are carriers, not identity ownership.
- Consumers validate capability definitions/versions and enforce operational policy. The presence of a capability does not prove that operational records exist.
- Lot and serial tracking may coexist; do not infer either from ProductType, classification, packaging level, or barcode symbology.

See docs/PRODUCT-TRACEABILITY-BOUNDARIES.md and ADR-012.
