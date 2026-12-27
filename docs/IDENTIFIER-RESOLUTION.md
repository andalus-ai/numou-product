# Product Identifier Resolution

Status: additive lookup capability.

## Responsibility

Product owns the meaning, validation, namespace and assignment of Product/SKU identifiers. This capability resolves an already validated identifier key to lightweight owner references. It does not create a second registry, load aggregate graphs, render barcodes/QR codes, or perform scanner/device workflows.

## Contract

- Input is the existing `IdentifierUniquenessKey`: scheme/type, normalized value, scope, and trusted tenant/issuer keys.
- Output is zero or more typed owner references: `PRODUCT` or `SKU`, each with its stable aggregate UUID.
- Product and SKU claim tables remain separate ownership categories. The lookup uses `UNION ALL`; it does not assume an identifier can resolve to only one aggregate category.
- Results contain identities only. The caller loads the aggregate through its owning repository and applies its own authorization and lifecycle policy.
- An empty result means no current claim exists. It does not imply that the submitted raw value was valid; normalization and validation must happen before lookup.

## Namespace and security

The caller must construct the key through the trusted execution context and existing namespace policy. Never accept tenant or issuer keys directly from a scanner payload or public lookup request. Global identifiers use the global namespace; tenant and issuer-scoped identifiers retain the exact claim-key semantics used for assignment.

The repository performs exact equality on normalized values. It must not guess schemes, strip leading zeroes, perform fuzzy matching, or silently normalize a value differently from the write path.

## Integration boundaries

- POS and Catalog may call this capability for product resolution.
- Scanner drivers and barcode/QR decoding belong in Alhambra hardware.
- Warehouse, lot, shipment, location, and asset identifiers remain owned by their respective Numou capabilities.
- The caller is responsible for authorization, tenant visibility, ambiguity policy, and subsequent aggregate loading.

## Verification still required

Add PostgreSQL integration coverage for Product-only, SKU-only, cross-category matches, absent values, and every namespace scope. Run it against the same migration set used by the claim adapter before production rollout.
