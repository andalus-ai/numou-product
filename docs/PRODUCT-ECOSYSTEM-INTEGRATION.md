# Product Ecosystem Integration Map

Status: initial repository inventory (2026-12-10)
Scope: integration boundaries for `andalus-ai/numou-product`

## 1. Rule of integration

Product is a foundational capability. The repositories listed here are consumers or adjacent capabilities, not runtime dependencies of the Product domain.

- Product domain and application modules must not import another capability's domain model, persistence entity, repository, or internal package.
- Consumers reference Product through stable Product/Variant/SKU identifiers and versioned public contracts.
- Prefer consumer-owned projections and anti-corruption layers for channel- or industry-specific models.
- Product does not call downstream capabilities to complete a Product aggregate transaction.
- Optional integrations belong in consumer/application adapters and must not make the pure Product domain depend on infrastructure.
- A repository's existence or README is not proof that it publishes a usable Maven artifact or stable API. Verify publication and contract tests before adding a build dependency.

## 2. Repository ownership and relationship

| Repository | Capability ownership | Relationship to Product | Dependency direction |
| --- | --- | --- | --- |
| `numou-commerce` | Commerce, channel workflows and commercial transactions | Consumes Product IDs and product-definition contracts; owns offers, carts, orders, checkout and channel-specific product projections | Commerce -> Product contract |
| `numou-supply-chain` | Supply-chain workflows | Consumes Product/SKU references for sourcing, procurement, replenishment and supply execution; owns supply-side facts | Supply Chain -> Product contract |
| `numou-crm` | CRM and relationship workflows | May reference Product IDs in sales activities, opportunities or service context; does not own canonical Product | CRM -> Product contract when needed |
| `numou-customer` | Customer/party-facing customer capability | Owns customer identity/profile and customer lifecycle; Product must not own customer or party data | No Product runtime dependency |
| `numou-document` | Document identity, metadata, versions, scan state and storage integration | Product may retain typed document/evidence references through an integration contract where required; Document owns document lifecycle and binary delivery | Product adapter -> Document contract only when required |
| `numou-asset` | Digital asset/media capability | Product may reference asset IDs for images/media; Asset owns binary/media lifecycle and transformations | Product adapter -> Asset contract only when required |
| `numou-finance` | Accounting, payment, wallet, billing, tax and treasury | Finance may consume Product references for financial source context; Product never owns price, payment, invoice, ledger or financial obligation | Finance -> Product reference/contract |
| `numou-product` | Canonical product definition | Owns Product, Variant, SKU, Specification, Classification, UOM, Packaging and Bundle definitions | Foundation; no dependency on the listed consumers |

## 3. Boundary decisions

### Commerce and channel models

Commerce may maintain context-specific models such as `Offer`, `Listing`, `CatalogProduct`, `PosProduct`, or channel-specific availability. These models must not be renamed to or substituted for the canonical Product aggregate. Product does not own price, promotion, discount, tax, cart, order, checkout, or merchandising behavior.

### Supply Chain

Procurement and supply workflows reference Product/SKU identities. Supplier offers, purchase orders, sourcing policy, replenishment, inventory balances, warehouse operations and fulfillment remain outside Product. Product must not take a compile-time dependency on Supply Chain.

### CRM and Customer

Customer/person/organization identity and relationship management remain outside Product. CRM may associate sales and service activities with Product references. Product must not copy customer profiles or embed CRM/Customer aggregates.

### Document and Asset

Product may hold stable external references or descriptive metadata needed to associate media/evidence with a product. It must not store provider-specific storage keys, signed URLs, document bytes, scan verdicts, or asset-processing state in its domain. Resolve access and authorization through the owning capability.

### Finance

Product may be referenced by finance source records, but it must not calculate or persist accounting, payment, wallet, billing, tax, receivable/payable, or pricing policy. Shared money primitives belong to Numou Core/Foundation, not Product.

## 4. Contract requirements for integrations

Where an integration is implemented, its public contract should define:

- Stable Product, ProductVariant and SKU identifiers; never use mutable display names as keys.
- Tenant scope enforced by the consuming adapter/application boundary.
- Contract/schema version and compatibility policy.
- Source aggregate revision or equivalent ordering metadata where stale updates matter.
- Event ID, idempotency key, correlation ID and causation ID where asynchronous delivery is used.
- Explicit deletion/archive semantics and consumer projection behavior.
- Retry, duplicate-delivery and out-of-order handling for asynchronous consumers.
- Authorization and data minimization for document/asset references.

Consumers must tolerate Product events being delivered at least once. A consumer projection must be rebuildable from an agreed snapshot/API plus event stream, or have a documented reconciliation strategy.

## 5. Repository inventory and implementation gate

Inventory performed against the repositories' default branches on 2026-12-10:

| Repository | Observed state through repository metadata/file API | Consequence |
| --- | --- | --- |
| `numou-product` | README is available; no build descriptor or source files were exposed by the inspected file paths | Do not invent module coordinates or CI build commands |
| `numou-document` | README documents separate Document and storage Maven reactors; its adapter baseline is gated on the Identity adapter artifact | Integrate only through its published/verified public contracts |
| `numou-finance` | README documents ownership, Maven root build, and public-contract integration rules | Keep Product free of Finance implementation dependencies |
| `numou-supply-chain` | Repository metadata reports size 0; README is only a placeholder | Treat as planned relationship; verify source/contracts before wiring |
| `numou-commerce` | Repository metadata reports size 0; README content is placeholder text | Treat as planned relationship; verify source/contracts before wiring |
| `numou-crm` | Repository metadata reports size 0; README retrieval failed | Treat as planned relationship; verify source/contracts before wiring |
| `numou-customer` | Repository metadata reports size 0; README is unavailable because the repository is empty | Treat as planned relationship; verify source/contracts before wiring |
| `numou-asset` | Repository metadata reports size 0; README is only a placeholder | Treat as planned relationship; verify source/contracts before wiring |

This inventory is a point-in-time observation, not a claim that the repositories are permanently empty. Re-run it before implementing integrations.

## 6. M1 implementation gate

Before adding or restructuring executable modules:

1. Confirm the Product source tree and supported JDK/Maven versions.
2. Inventory existing module POMs, public packages, tests and workflow files.
3. Verify whether the documented modules exist and whether the legacy runtime is excluded intentionally.
4. Establish the smallest reproducible reactor build and CI against actual source.
5. Add architecture tests for forbidden cross-capability dependencies.
6. Publish/consume only verified artifacts; do not add dependencies on empty or placeholder repositories.

Do not create empty Maven modules merely to mirror the ecosystem map. The dependency direction and contracts above can be enforced once the corresponding source and artifact contracts exist.
