# M1.4 — Capability extension contracts

## Ownership

Capability meaning and assignment remain in `product-domain`. Versioned
definitions and the registry port live in `product-spi`; adapters implement
the port. This keeps persistence, schema engines, plugin discovery, and
domain-specific execution out of the core model.

## Definition contract

A `CapabilityDefinition` is identified by `ProductCapabilityId` plus
`CapabilityVersion`. It provides a human-readable description, the product
model scopes where the capability may be asserted, and an optional absolute
URI to an externally governed configuration schema.

Versions use numeric major/minor/patch components. Breaking semantic changes
require a new major version; compatible additions may use minor/patch versions
according to the capability owner's governance policy. Consumers must request
or pin a version rather than assuming that the latest definition is safe.

## Registry port

`CapabilityDefinitionRegistry` supports exact-version lookup, listing
available versions for an identifier, and registration.

Adapter contract:
- identical registration is idempotent;
- a conflicting definition for the same identifier and version is rejected;
- implementations must define visibility (global or tenant-scoped), access
  control, concurrency, persistence, and audit behavior;
- lookup results must be deterministic and returned as immutable snapshots.

The SPI does not prescribe a database, event bus, plugin framework, JSON
format, or schema-validation library.

## Scope validation

A capability assignment is valid only when its scope is included in the
definition's `supportedScopes`. Application services should enforce this
before persisting an assignment. The domain assertion remains small and
independent of registry infrastructure.

## Compatibility and rollout

This is additive. No existing Product aggregate, event, persistence mapping,
or legacy `ProductType` behavior is changed. The registry is a port only;
no default in-memory or database implementation is selected here.
