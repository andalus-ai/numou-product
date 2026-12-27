# PostgreSQL adapter schema baseline

Status: migration baseline only. No PostgreSQL repository, transaction adapter,
or outbox dispatcher is implemented by this change.

## Migration

The reference migration is
`product-adapter/src/main/resources/db/postgresql/V1__product_claims_and_outbox.sql`.
It is kept in the adapter module's resources, but is not currently bound to
Flyway or any runtime. The legacy `product-runtime` module is a pre-existing
Quarkus prototype, excluded from the Maven reactor because it contains a
duplicate `com.saas.product.*` model. Do not wire this schema into that
prototype.

The migration creates separate Product and SKU identifier-claim namespaces,
separate tenant-scoped Product and SKU code claims, and a Product-owned
transactional outbox table. Product and SKU owner columns use UUID because
`ProductId` and `SkuId` are UUID-backed domain IDs.

## Atomic claim SQL contract

The adapter must execute each claim within the same physical transaction as
aggregate persistence and outbox append. The primary key is the race guard:

```sql
INSERT INTO product_code_claim (tenant_id, normalized_code, product_id)
VALUES (:tenant_id, :normalized_code, :product_id)
ON CONFLICT (tenant_id, normalized_code) DO NOTHING;
```

After the insert, the adapter determines ownership by selecting the row for
the same key in the current transaction. Return success only if its owner is
the requested aggregate. Apply the same pattern to SKU codes and identifier
claims. Never implement claim as SELECT-then-INSERT.

Owner-checked release:

```sql
DELETE FROM product_code_claim
WHERE tenant_id = :tenant_id
  AND normalized_code = :normalized_code
  AND product_id = :product_id;
```

The identifier release statements use all five key dimensions plus the
matching Product/SKU owner column. A release affecting zero rows is not
permission to delete another owner's claim.

## Outbox delivery contract

The application appends outbox rows inside the aggregate transaction. A
separate dispatcher claims ready rows using a lease (for example
`FOR UPDATE SKIP LOCKED`), publishes after commit, and marks delivery only
after broker acknowledgement. Delivery is at-least-once: consumers must
deduplicate by outbox event ID. Expired leases are retryable; failed delivery
increments `attempt_count`, sets `available_at` with backoff, and records a
bounded diagnostic in `last_error`.

## Explicit non-goals

- This migration does not make existing handlers transactional.
- It does not provide a PostgreSQL adapter or implement
  `ProductWriteUnitOfWork`.
- It does not establish a broker, event envelope, or dispatcher schedule.
- It does not turn the legacy runtime's old `product_outbox` table into the
  canonical outbox.

## Required follow-up before production

1. Implement JDBC/JPA adapters against this schema using the host platform's
   transaction manager; all session ports must share one physical transaction.
2. Bind trusted `ProductExecutionContext` to tenant predicates and claims.
3. Implement transactional `appendToOutbox` and a lease-based dispatcher.
4. Add PostgreSQL integration tests for parallel claims, tenant isolation,
   issuer scope, owner-safe release, aggregate/outbox rollback, and retry
   behavior.
5. Only then integrate create/update/identifier handlers through
   `ProductWriteUnitOfWork`.
