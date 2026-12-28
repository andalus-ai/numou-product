# M1.5 — Capability assignment validation

## Purpose

M1.3 introduced domain-level capability identity and scope. M1.4 introduced
versioned definitions and a registry port. This step connects those contracts
at the application boundary without adding capability state to the Product
aggregate.

## Validation contract

Every assignment carries a stable target reference, a namespaced capability
identifier, an explicit numeric version, and an explicit assignment scope.
The application validator performs an exact (capability id, version) lookup;
it never chooses the latest registered version. An assignment is accepted
only when the resolved definition declares the requested scope.

Validation failures are distinguishable:
- DEFINITION_NOT_FOUND: the exact version is not registered or not visible
  to the registry caller.
- SCOPE_NOT_SUPPORTED: the definition exists but excludes the requested scope.

## Assignment identity and duplicate prevention

The natural uniqueness key is (target reference, capability id, scope).
Version is deliberately excluded: assigning two versions of the same
capability to one target at one scope would make effective semantics ambiguous.

Adapters must enforce this key atomically. An application-level pre-check is
not sufficient under concurrent requests. Durable stores should reject
conflicting writes and translate the conflict into the established
application duplicate/conflict result.

## Lifecycle policy boundary

CapabilityDefinition currently has no lifecycle state. This step does not
invent deprecation or retirement semantics or silently extend that contract.
A later change should introduce an explicit lifecycle contract:
- deprecated definitions remain resolvable for existing assignments; new
  assignments follow a configurable, explicit policy;
- retired definitions cannot be newly assigned; historical assignments remain
  readable and auditable.

## Ownership and non-goals

- product-domain remains independent of registry and version metadata.
- product-application coordinates exact lookup and scope validation.
- SPI adapters own tenant/global visibility, authorization, persistence,
  atomic uniqueness, concurrency, and audit.
- No database adapter, arbitrary configuration payload, schema engine, or
  domain-specific capability behavior is introduced.
- Product aggregates, events, and legacy ProductType remain unchanged.
