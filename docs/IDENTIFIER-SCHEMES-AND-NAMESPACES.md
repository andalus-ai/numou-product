# Identifier Schemes and Namespaces

Status: implemented foundation primitives (additive)
Related decision: ADR-004

## Scheme versus carrier

An `IdentifierScheme` defines what a value means and how it is normalized/validated. A barcode symbology or electronic carrier defines how a payload is encoded for reading. Do not use QR Code, Code 128, or RFID as a product identifier scheme unless a separate scheme defines the payload semantics.

## Supported scheme primitives

- GTIN-8, GTIN-12, GTIN-13, GTIN-14, plus generic GTIN validation for legacy GTIN values.
- ISBN-10 and ISBN-13.
- Internal, manufacturer part number, supplier, legacy, external, and custom codes.

GTIN and ISBN check digits are validated. ISBN separators are removed for comparison. GTIN values remain strings and retain leading zeroes. Other business codes are trimmed but otherwise preserved; do not globally uppercase or strip punctuation.

This is an initial explicit set, not a claim of full GS1 conformance. Additional schemes and rulesets require dedicated validators and tests.

## Namespace resolution

`IdentifierNamespace` lives in the SPI boundary because tenant and issuer identity are platform-owned. Construct it only after resolving trusted tenant/issuer context:
- GLOBAL: no tenant or issuer.
- TENANT: tenant key required.
- SUPPLIER / MANUFACTURER / CUSTOM: tenant and issuer keys required.

Do not populate these fields from an untrusted request body. The persistence uniqueness tuple is scheme + normalized value + scope + applicable tenant/issuer keys. Product and SKU identifier claims remain distinct owner categories in the existing repository port.

## Compatibility

The new scheme model is additive. `ProductIdentifierType`, `ProductIdentifierScope`, `ProductIdentifier`, `SkuIdentifier`, and `IdentifierUniquenessKey` are not removed or renamed. `IdentifierSchemeMapping` maps established product identifier types to the new scheme values.

## Limitations / follow-up

- This milestone does not yet change Product/SKU aggregate assignment APIs or persistence adapters.
- `IdentifierUniquenessKeyFactory` requires a validated `IdentifierValue` and a trusted `IdentifierNamespace`.
- Existing `IdentifierUniquenessRepository` claim/release methods remain the atomic persistence boundary.
- Add production database constraints and transaction integration tests with the durable adapter.
- Add a versioned validator registry before supporting customer-defined validation rules or evolving external standards.
