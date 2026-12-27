# M1.3 — Product nature and capability foundation

## Scope

This change introduces domain-neutral semantic types without changing the
existing Product aggregate, persistence contract, APIs, or domain events.

## Product nature

`ProductNature` describes the intrinsic nature of an offering:

- `PHYSICAL`: a tangible good.
- `DIGITAL`: a digital artifact or digitally delivered good.
- `SERVICE`: an activity or service outcome.

It intentionally excludes commercial arrangements (`SUBSCRIPTION`, `FEE`)
and composition (`BUNDLE`). Those existing `ProductType` values remain
untouched until their usage and compatibility surfaces have been inventoried.

No automatic conversion from `ProductType` is introduced. Even the three
apparently direct mappings must be applied deliberately in a later migration
after consumers, stored data, and event contracts are assessed.

## Capability identity and assignment

- `ProductCapabilityId` is a stable namespaced identifier, represented as
  `namespace.name`.
- Each token is lowercase and limited to letters, digits, and hyphens, with
  a letter as its first character.
- `ProductCapability` asserts that a capability applies at an explicit
  `PRODUCT`, `VARIANT`, or `SKU` scope.
- Example identifiers: `core.perishable`, `core.serializable`,
  `core.measurable`, and `software.licensable`.

The domain does not own a capability registry, schema language, JSON
configuration bag, plugin loader, or execution handler. Those concerns belong
to extension/application infrastructure and can evolve independently.

## Compatibility

This is additive. The legacy `ProductType` enum, Product constructors and
factories, reconstitution, `ProductCreated`, and current persistence behavior
are unchanged. No legacy value is reinterpreted or removed.

## Validation

Focused JUnit tests cover token normalization and validation, required
identity/scope, scoped capability assertions, and the intentionally limited
nature vocabulary. The Maven test suite must be run in CI before merge.
