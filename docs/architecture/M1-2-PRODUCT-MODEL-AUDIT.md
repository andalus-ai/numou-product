# M1.2 Product Model Audit and Compatibility Inventory

- Status: Review baseline; implementation inventory incomplete
- Date: 2026-12-28
- Scope: Canonical Product aggregate and directly inspected domain event/build files
- Related decision: ADR-004, Product nature/capability separation

## 1. Purpose

Record verified findings from the first source-level review before changing the canonical Product model. This document is intentionally conservative: it distinguishes inspected facts from items that still require a repository-wide search or runtime verification.

## 2. Verified findings

The following source files were inspected on the default branch:

- `product-domain/src/main/java/tech/kayys/numou/product/domain/product/ProductType.java`
- `product-domain/src/main/java/tech/kayys/numou/product/domain/product/Product.java`
- `product-domain/src/main/java/tech/kayys/numou/product/domain/product/ProductStatus.java`
- `product-domain/src/main/java/tech/kayys/numou/product/domain/event/ProductCreated.java`
- `product-domain/src/test/java/tech/kayys/numou/product/domain/product/ProductTest.java`
- `product-domain/pom.xml`
- `product-application/pom.xml`
- `product-adapter/pom.xml`
- `product-catalog/pom.xml`

### 2.1 ProductType has seven values

The actual enum contains:

- `PHYSICAL`
- `DIGITAL`
- `SERVICE`
- `SUBSCRIPTION`
- `FEE`
- `BUNDLE`
- `CONFIGURABLE`

This differs from the six-value list in the README. The README and compatibility documentation must be corrected to include CONFIGURABLE until its exact semantics and consumers are fully audited.

### 2.2 Product aggregate stores one immutable type

The inspected Product aggregate:
- stores `private final ProductType type`;
- requires a non-null type in its constructor;
- accepts ProductType in `create(...)` and `reconstitute(...)`;
- exposes it through `type()`;
- does not currently model nature and capabilities as independent dimensions.

The Product lifecycle remains DRAFT -> ACTIVE -> DISCONTINUED -> ARCHIVED. M1 must not alter it.

### 2.3 ProductCreated event exposes ProductType

The inspected `ProductCreated` record contains a `ProductType productType` field. The Product aggregate raises this event on creation.

Consequently, ProductType is already part of a domain event contract. Replacing or reinterpreting it without a compatibility strategy could break serializers, event consumers, stored event payloads and projections.

### 2.4 Existing tests assert legacy type behavior

The inspected Product tests create products using `ProductType.PHYSICAL` and assert the legacy `type()` accessor. These tests must remain valid during an additive migration, or be changed only with an explicit compatibility and deprecation plan.

### 2.5 Build boundaries

The inspected Maven module descriptors show:
- `product-domain` depends on foundation domain and test dependencies;
- `product-application` depends on Product domain and SPI;
- `product-adapter` is described as an in-memory persistence adapter;
- `product-catalog` is a separate context depending on Product domain.

This supports keeping new nature/capability value types in the pure Product domain, while keeping registration/orchestration and persistence concerns outside it.

## 3. Preliminary semantic mapping

This is a classification of concepts, not an approved data migration mapping. In particular, do not infer a one-to-one nature value for legacy types that represent a different dimension.

| Legacy value | Preliminary semantic dimension | Required treatment |
|---|---|---|
| PHYSICAL | Product nature | Candidate mapping to PHYSICAL |
| DIGITAL | Product nature | Candidate mapping to DIGITAL |
| SERVICE | Product nature | Candidate mapping to SERVICE |
| SUBSCRIPTION | Commercial arrangement | Preserve legacy value; migrate arrangement semantics to owning commercial capability |
| FEE | Charge/commercial concept | Preserve legacy value; determine owning capability and fee semantics |
| BUNDLE | Product structure/composition | Preserve legacy value; use existing Bundle boundary after consumer audit |
| CONFIGURABLE | Unresolved | Inspect implementation, tests, persistence and consumers before mapping |

A Product may need more than one nature or delivery characteristic. The final nature model must support combinations only where their semantics are well-defined. Do not encode commercial terms or bundle composition as nature values.

## 4. Compatibility requirements

Until the repository-wide inventory is complete:

1. Do not remove, rename, reorder, or reuse legacy enum constants.
2. Do not change the meaning or field type of `ProductCreated.productType`.
3. Do not change the Product constructor/factory/reconstitution signatures in a breaking way.
4. Do not alter Product IDs, lifecycle semantics, aggregate boundaries, or event type names.
5. Do not add a guessed default mapping for SUBSCRIPTION, FEE, BUNDLE, or CONFIGURABLE.
6. Do not introduce arbitrary JSON metadata as a substitute for typed nature/capability contracts.
7. Keep legacy compatibility explicit and testable; do not maintain two competing canonical Product aggregates.

## 5. Remaining inventory — required before runtime migration

The inspected files do not establish the complete set of usages. The following work remains open:

- Search all Java source and tests for ProductType, `type()`, and enum-name serialization.
- Inspect all Product commands, DTOs, REST/GraphQL contracts (if present), and validation.
- Inspect every Product persistence adapter, ORM mapping, schema, migration, and stored representation.
- Inspect ProductCreated serialization, outbox/event envelope, event consumers, projections, and replay behavior.
- Inspect catalog and other consuming bounded contexts for assumptions about each enum value.
- Inspect the legacy `product-runtime` module separately; it is excluded from the reactor and must not become a second canonical model.
- Run the actual Maven reactor build and relevant test suites after implementation changes.

Each finding should identify the file, contract, compatibility risk, and migration action. No API or persistence compatibility claim should be made until these checks are completed.

## 6. Proposed additive implementation sequence

1. Complete the repository-wide usage inventory.
2. Define a small, strongly typed ProductNature vocabulary and its invariants.
3. Define stable, namespaced ProductCapabilityId and a typed capability assignment model; do not introduce a generic unvalidated string bag.
4. Decide whether nature belongs directly on Product or in a separately governed definition, based on actual aggregate invariants and lifecycle.
5. Add compatibility mapping APIs while preserving ProductType and ProductCreated.
6. Add mapping, serialization, reconstitution, event compatibility and cross-domain fixture tests.
7. Only then plan deprecation and data migration, with consumer coordination and rollback.

## 7. Cross-domain conformance fixtures

The implementation must prove the model can represent, without domain-specific core fields:

- Grocery: physical, measurable, optionally perishable and batch-tracked by consuming capabilities.
- Manufacturing: physical components and finished goods, with BOM/revision owned by Manufacturing.
- Software: digital offering with version/release and licensing/entitlement owned by the relevant capabilities.
- Services: service offering with delivery/scheduling owned by Service.
- Hybrid offering: a deliberately defined combination of physical and digital/service aspects, with explicit compatibility rules.

## 8. Exit criteria

M1.2 is complete only when:
- the ProductType usage inventory is repository-wide and reviewed;
- CONFIGURABLE has an evidence-based semantic disposition;
- event/API/persistence compatibility surfaces are identified;
- the proposed new types do not duplicate existing abstractions;
- migration behavior is specified for every legacy value;
- the supported Maven build and relevant tests are executed and results recorded.

This audit is a source-review baseline, not a claim that all repository usages, persistence schemas, or external consumers have been verified.
