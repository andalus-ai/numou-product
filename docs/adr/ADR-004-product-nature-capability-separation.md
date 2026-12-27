# ADR-004: Separate Product Nature, Capabilities, Classification, and Commercial Arrangement

- Status: Accepted for implementation
- Date: 2026-12-28
- Scope: Product domain neutrality (M1)

## Context

The Product foundation is consumed by multiple bounded contexts and industries. Its current `ProductType` vocabulary includes `PHYSICAL`, `DIGITAL`, `SERVICE`, `SUBSCRIPTION`, `FEE`, and `BUNDLE`. These values describe different dimensions: physical/digital/service describe the nature of an offering; subscription and fee describe commercial arrangements or charge concepts; bundle describes composition.

Treating these concepts as mutually exclusive product types makes combinations awkward. A digital subscription service, for example, is simultaneously digital, service-oriented, subscription-commercialized, and potentially composed of multiple entitlements. Adding industry-specific enum values would make the canonical model increasingly coupled to individual domains.

## Decision

The canonical Product model will distinguish these concepts:

1. **Identity and lifecycle** — stable ProductId, descriptive identity, and the existing Product lifecycle.
2. **Nature** — the broad nature/delivery form of the offering, modeled independently from commercial terms and composition.
3. **Capabilities** — explicit, validated characteristics or behaviors that a product supports (for example measurable, serializable, perishable, licensable). Capability identifiers are stable and namespaced; capability definitions and validation are registered through an extension/schema mechanism rather than an unbounded core enum.
4. **Classification** — membership in one or more independently governed classification schemes. Classification does not define behavior.
5. **Structure** — variants, SKUs, bundles, and packaging remain separate concepts with their existing identity and consistency boundaries.
6. **Commercial arrangements** — subscription, fee, pricing, billing, and sales terms remain in their owning commercial capabilities. They must not be represented as mutually exclusive Product nature values.

A Product may combine compatible nature and capability values. Compatibility rules must be explicit and validated; arbitrary unvalidated string maps are not an acceptable substitute.

## Compatibility and migration

- Do not silently remove or reinterpret existing `ProductType` values in a source-compatible change.
- First introduce the new vocabulary and an explicit, tested mapping/compatibility layer.
- Treat legacy `SUBSCRIPTION`, `FEE`, and `BUNDLE` values as migration cases, not as Product natures. Their destination is determined by the owning commercial or structural model.
- Preserve existing Product IDs, lifecycle semantics, aggregate boundaries, and event meaning.
- Any persisted-data migration must be deterministic, observable, reversible where practical, and accompanied by a rollback plan.
- Do not add domain-specific enum values for grocery, manufacturing, software, healthcare, or other industries.

## Boundaries

- Product owns canonical identity and reusable product-definition semantics.
- Product does not own price, billing, subscription contracts, inventory, batch/expiry operations, BOM, production routing, license activation, service scheduling, or channel publication.
- Domain capabilities may define extension schemas and behavior in their own bounded contexts and reference canonical Product IDs.
- Product core must remain pure Java and must not depend on Quarkus, persistence, messaging, or domain-specific modules.

## Consequences

### Positive
- One product can be represented across multiple domains and channels without duplicate canonical models.
- New industries can add governed extensions without modifying Product's core vocabulary.
- Product nature, classification, composition, and commercial terms can evolve independently.

### Trade-offs
- Consumers need explicit mappings from legacy ProductType values.
- Capability registration, schema versioning, compatibility validation, and migration tooling become important platform concerns.
- Some cross-capability validation may require application-level orchestration rather than a single aggregate transaction.

## Required implementation and verification

- Inventory all current ProductType usages, persisted representations, API contracts, events, and tests before changing code.
- Add ProductNature and capability identity/definition contracts only after confirming existing types do not already provide equivalent semantics.
- Add mapping tests for every legacy ProductType value.
- Add cross-domain fixtures for grocery, manufacturing, software/digital, and services.
- Add architecture tests preventing Product domain dependencies on consuming domains.
- Verify API/event compatibility and persistence migration behavior.
- Run the actual Maven build and tests; report exact commands and outcomes.

## Alternatives considered

1. **Keep one expanding ProductType enum.** Rejected because it mixes unrelated dimensions and forces core changes for new domains.
2. **Move every property into arbitrary JSON.** Rejected because it weakens typing, invariants, discoverability, and schema compatibility.
3. **Create separate canonical Product models per industry.** Rejected because it duplicates identity and fragments cross-domain integration.
4. **Separate nature, capabilities, classification, structure, and commercial arrangements.** Accepted because each concept has a distinct responsibility and evolution path.
