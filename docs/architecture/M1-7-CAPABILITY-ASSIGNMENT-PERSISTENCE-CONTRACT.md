# M1.7 — Capability assignment persistence contract

## Purpose

M1.5 introduced version-pinned assignment validation. M1.6 governs whether a
definition version may receive new assignments. This step defines the
persistence boundary required to store assignments safely without coupling
the product domain to a database or tenant implementation.

## Tenant-scoped identity

The persistence natural key is:

`(tenantId, targetReference, capabilityId, scope)`

The capability version is deliberately excluded. A target in one tenant may
have at most one version of a capability at a given scope. The same target
reference may legitimately exist in different tenants.

Tenant identity is explicit in `CapabilityAssignmentRecord` and every
repository read operation. Adapters must derive/verify the tenant from the
authenticated application context and reject cross-tenant access; callers
must not be able to use an arbitrary tenant identifier to escape authorization.

## Atomic creation

`CapabilityAssignmentRepository.createIfAbsent` is an atomic insert
contract. It returns:

- `CREATED`: this call inserted the assignment.
- `ALREADY_EXISTS`: the natural key was already occupied.

An implementation must enforce a unique constraint or equivalent
serialization at the persistence boundary. A read-before-write sequence is
not sufficient. Existing assignments must never be silently overwritten,
including when the requested version differs.

## Read and lifecycle behavior

Reads return the stored, explicitly pinned version. They must not resolve a
newer definition automatically. Deprecated or retired definition metadata
must not make historical assignments unreadable. M1.6 validation applies to
new assignment writes; historical reads remain available for audit and
migration.

## Audit and transaction ownership

The record captures immutable creation time and actor. Adapters should append
an audit event in the same transaction as assignment creation where the
platform's audit/outbox infrastructure supports it. Audit history is
append-only and must not be reconstructed from mutable current state.

This contract intentionally does not introduce a second generic audit system,
tenant framework, database schema, or concrete persistence adapter. Adapters
own transaction boundaries, authorization enforcement, unique constraints,
concurrency handling, and integration with the platform's canonical audit
and outbox facilities.

## Compatibility and non-goals

- No Product aggregate, ProductType, or Product event changes.
- No automatic assignment migration or capability-version upgrade.
- No delete/replace operation; reassignment policy and audit semantics need a
  separate explicit design.
- No dependency from product-spi to product-application.
