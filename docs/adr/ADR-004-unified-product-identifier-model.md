# ADR-004: Unified Product Identifier Model

- Status: Accepted
- Date: 2026-12-28
- Scope: `numou-product`

## Context

Product already distinguishes ProductIdentifier from SkuIdentifier and has identifier uniqueness concerns at the application/SPI boundary. Adding barcode, QR, GTIN, manufacturer codes, and packaging identifiers as unrelated fields would create parallel registries and confuse identity with its machine-readable representation.

The capability must remain channel-neutral. POS, Catalog, Commerce, Logistics, Inventory, and hardware integrations consume product identity but must not become competing owners of it.

## Decision

Adopt one identifier model contract based on scheme, namespace/issuer, normalized value, explicit subject assignment, lifecycle/history, and optional carrier representations.

Barcode symbologies, QR payloads, RFID, and NFC are carriers/encodings. They are not themselves canonical product identities. Preserve ProductIdentifier and SkuIdentifier compatibility and evolve them additively after inventorying the actual codebase.

The model supports Product, ProductVariant, SKU, and ProductPackaging targets. Packaging-level assignment is enabled only when packaging has an explicit stable identity in the domain. Other domains retain ownership of their own identities (for example logistics units, locations, inventory lots, and assets).

Uniqueness is scheme- and namespace-aware. Trusted tenant and issuer scope comes from platform/application context. Persistence enforces claims atomically; preflight existence checks are not sufficient.

## Consequences

### Positive
- Prevents separate barcode and QR registries.
- Supports multiple identifiers and multiple carriers per product identity.
- Preserves leading zeroes and scheme-specific normalization.
- Supports global standards and tenant/manufacturer/supplier namespaces.
- Keeps scanner, POS, warehouse, and rendering concerns outside the Product domain.

### Trade-offs
- Scheme validation and namespace policy require explicit versioning.
- Atomic uniqueness and reassignment require persistence-level transaction design.
- Legacy identifiers need a careful additive migration and collision report.

## Alternatives considered

1. Store one barcode string directly on Product — rejected because products can have multiple identifiers, variants and packaging levels, and codes have different issuers/scopes.
2. Create a standalone numou-barcode repository as identity owner — rejected because barcode is a carrier concern and would fragment Product identity.
3. Treat every QR URL as a product identifier — rejected because arbitrary URLs and GS1 Digital Link have different semantics and security requirements.

## Required follow-up

- Inventory existing identifier domain types and commands before implementation.
- Add scheme/namespace/assignment value objects without duplicating ProductIdentifier or SkuIdentifier.
- Add validation and concurrency tests, including leading-zero, check-digit, issuer-scope, tenant-isolation, collision, and reassignment cases.
- Define event schemas and persistence constraints before enabling durable production assignment.
