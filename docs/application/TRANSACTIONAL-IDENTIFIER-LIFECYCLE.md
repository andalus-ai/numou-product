# Transactional Product and SKU identifier lifecycle

This slice adds durable write handlers for adding and removing external
identifiers from Product and SKU aggregates. The existing non-transactional
handlers remain available for legacy wiring; production wiring should select
the transactional variants with a trusted execution-context provider and a
configured ProductWriteUnitOfWork.

## Atomic add

1. Resolve tenant and optional issuer from trusted platform context.
2. Normalize and validate the identifier with the same domain normalizer and
   validator used by the existing handlers.
3. Load the aggregate through the tenant-bound write session.
4. Apply the aggregate invariant and atomically claim the identifier key.
5. Save the aggregate and append its domain events to the transaction outbox.
6. Return success only after the unit of work commits.

A claim conflict returns `BUSINESS_RULE_VIOLATION`. No aggregate save or outbox
append occurs on that path.

## Atomic remove

1. Normalize the supplied identifier so removal uses the canonical value.
2. Load the aggregate and remove the identifier using its domain invariant.
3. Release the matching uniqueness claim with owner checking.
4. Save the aggregate and append removal events in the same transaction.

If the claim is absent or owned by another aggregate, the handler returns
`IDENTIFIER_CLAIM_NOT_FOUND`; the unit of work must not commit the in-memory
aggregate change. A persistence or outbox failure rolls back the claim release
and aggregate write together.

## Scope mapping

Product identifiers use their explicit `ProductIdentifier.scope()`:

- GLOBAL: no tenant or issuer component in the uniqueness key.
- TENANT: tenant-scoped.
- SUPPLIER / MANUFACTURER / CUSTOM: tenant and trusted issuer-scoped.

SKU identifiers have no explicit scope field. The application mapping is
therefore centralized in `TransactionalIdentifierSupport`:

- EAN, UPC, GTIN, ISBN: GLOBAL.
- SUPPLIER_CODE: SUPPLIER.
- MANUFACTURER_CODE: MANUFACTURER.
- LEGACY_CODE: TENANT.
- CUSTOM: CUSTOM.

Supplier, manufacturer and custom scopes require a trusted issuer in the
execution context. Request DTOs never supply tenant or issuer values.

## Rollout and limitations

- Wire the transactional handlers explicitly; do not silently replace legacy
  registrations until the host has a working JDBC write-session factory and
  outbox event mapper.
- Identifier claim rows, aggregate rows and outbox rows must use the same
  physical transaction.
- The SKU scope mapping is an application policy because the SKU identifier
  value object does not currently carry scope. If future SKU identifiers need
  caller-selectable scope, evolve the domain contract rather than accepting
  tenant/issuer data from commands.
- Add PostgreSQL integration tests for global uniqueness across tenants,
  tenant/issuer isolation, owner-safe release, concurrent claims, and rollback
  after aggregate-save or outbox failure.
