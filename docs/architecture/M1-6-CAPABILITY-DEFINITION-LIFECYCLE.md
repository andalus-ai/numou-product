# M1.6 — Capability-definition lifecycle and compatibility

## Lifecycle is version-scoped

A capability definition is immutable once published. Lifecycle metadata is
stored separately and keyed by exact capability id and version, so a new
version can be active while an older version is deprecated or retired.
Lifecycle metadata does not alter the definition schema, supported scopes,
or meaning.

## States and allowed transitions

- ACTIVE: eligible for new assignments.
- DEPRECATED: existing assignments remain valid and readable. New assignments
  are rejected by default; an explicit application policy may allow them
  temporarily.
- RETIRED: no new assignments are allowed, regardless of deprecated policy.
  Existing assignments remain readable for history and audit.

Allowed transitions are ACTIVE to DEPRECATED, ACTIVE to RETIRED, and
DEPRECATED to RETIRED. Reverse transitions and same-state transitions are
rejected. A correction after retirement requires a new definition version,
not mutation of lifecycle history. Transition timestamps must be monotonic.

## Compatibility and migration

The lifecycle port is additive. If no lifecycle record exists for a definition,
consumers treat it as ACTIVE to preserve compatibility with registries created
before this contract. Registry adapters should backfill ACTIVE records before
enforcing lifecycle governance, then record future transitions durably.

The lifecycle record is separate from CapabilityDefinition, preserving its
constructor and serialized definition shape. Existing assignments must retain
their pinned version and remain readable after deprecation or retirement.
Only creation of new assignments is governed by the assignment policy.

## Ownership

- product-spi defines lifecycle metadata and the read port.
- Lifecycle persistence, authorization, tenant/global visibility, optimistic
  concurrency, and audit remain adapter responsibilities.
- product-application enforces new-assignment policy.
- Existing assignment reads must not call the new-assignment validator.
- No automatic replacement-version migration is performed. A successor is
  not assumed semantically equivalent to its predecessor.

## Non-goals

This step does not define a version migration engine, compatibility ranges,
automatic assignment rewrites, deletion, or a domain-specific capability
registry. Those require explicit compatibility and migration contracts.
