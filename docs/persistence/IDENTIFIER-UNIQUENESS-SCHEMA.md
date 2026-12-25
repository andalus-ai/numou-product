# Identifier uniqueness persistence contract

Status: reference contract. The initial PostgreSQL migration is at `product-adapter/src/main/resources/db/postgresql/V1__product_claims_and_outbox.sql`; no production SQL adapter is implemented yet. See `docs/persistence/POSTGRESQL-ADAPTER.md` for transaction and outbox obligations.

## Claim semantics

The SPI claim operation must be atomic and linearizable per key:

- First owner inserts the claim and receives `true`.
- Repeating the claim for the same owner is idempotent and receives `true`.
- A different owner receives `false`.
- Release succeeds only when the supplied owner matches the current owner.
- Claim/release must participate in the same database transaction as the aggregate write and outbox record. Do not publish integration events before commit.

The in-memory adapter uses `ConcurrentHashMap.putIfAbsent` and conditional `remove(key, owner)`. It is process-local and intended only for tests/demo. It is not a production substitute.

## PostgreSQL reference schema

The following schema is a reference for a future PostgreSQL adapter. Empty strings represent dimensions that do not apply, avoiding nullable-column uniqueness ambiguity. Validate the scope/dimension relationship in the adapter as well as at the key constructor.

```sql
CREATE TABLE product_identifier_claim (
    scope             varchar(24)  NOT NULL,
    tenant_key        varchar(128) NOT NULL DEFAULT '',
    issuer_key        varchar(128) NOT NULL DEFAULT '',
    identifier_type   varchar(48)  NOT NULL,
    normalized_value  varchar(512) NOT NULL,
    product_id        uuid         NOT NULL,
    created_at        timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT pk_product_identifier_claim PRIMARY KEY
      (scope, tenant_key, issuer_key, identifier_type, normalized_value),
    CONSTRAINT uq_product_identifier_owner UNIQUE (product_id, scope, identifier_type, normalized_value),
    CONSTRAINT ck_product_identifier_scope CHECK (
      (scope = 'GLOBAL' AND tenant_key = '' AND issuer_key = '') OR
      (scope = 'TENANT' AND tenant_key <> '' AND issuer_key = '') OR
      (scope IN ('SUPPLIER', 'MANUFACTURER', 'CUSTOM') AND tenant_key <> '' AND issuer_key <> '')
    )
);

CREATE TABLE sku_identifier_claim (
    scope             varchar(24)  NOT NULL,
    tenant_key        varchar(128) NOT NULL DEFAULT '',
    issuer_key        varchar(128) NOT NULL DEFAULT '',
    identifier_type   varchar(48)  NOT NULL,
    normalized_value  varchar(512) NOT NULL,
    sku_id            uuid         NOT NULL,
    created_at        timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT pk_sku_identifier_claim PRIMARY KEY
      (scope, tenant_key, issuer_key, identifier_type, normalized_value),
    CONSTRAINT uq_sku_identifier_owner UNIQUE (sku_id, scope, identifier_type, normalized_value),
    CONSTRAINT ck_sku_identifier_scope CHECK (
      (scope = 'GLOBAL' AND tenant_key = '' AND issuer_key = '') OR
      (scope = 'TENANT' AND tenant_key <> '' AND issuer_key = '') OR
      (scope IN ('SUPPLIER', 'MANUFACTURER', 'CUSTOM') AND tenant_key <> '' AND issuer_key <> '')
    )
);

CREATE TABLE product_code_claim (
    tenant_id       varchar(128) NOT NULL,
    normalized_code varchar(256) NOT NULL,
    product_id      uuid NOT NULL,
    CONSTRAINT pk_product_code_claim PRIMARY KEY (tenant_id, normalized_code)
);

CREATE TABLE sku_code_claim (
    tenant_id       varchar(128) NOT NULL,
    normalized_code varchar(256) NOT NULL,
    sku_id          uuid NOT NULL,
    CONSTRAINT pk_sku_code_claim PRIMARY KEY (tenant_id, normalized_code)
);
```

## Atomic claim algorithm

Use one transaction for the claim and aggregate mutation. For PostgreSQL, an adapter can use `INSERT ... ON CONFLICT DO NOTHING RETURNING owner_id`; if no row is returned, read the existing owner in the same transaction and return true only when it equals the requested owner. Release uses `DELETE ... WHERE key = ... AND owner_id = ... RETURNING owner_id`. The primary key is the final race guard; a preceding `SELECT` is only a UX preflight.

On aggregate update/removal, synchronize claim rows in the same transaction. For identifier replacement, claim the new key before releasing the old key so a failed new claim leaves the previous identifier intact. On transaction rollback, both aggregate and claim changes roll back.

## Operational requirements

- Resolve tenant and issuer IDs from authenticated platform context.
- Canonicalize identifiers and codes before constructing keys.
- Keep Product and SKU identifier namespaces separate.
- Do not use process-local locks as a cross-node correctness mechanism.
- Translate unique-key conflicts into stable `IDENTIFIER_ALREADY_CLAIMED` or `PRODUCT_CODE_ALREADY_CLAIMED` / `SKU_CODE_ALREADY_CLAIMED` application errors.
- Add integration tests against the actual database adapter with parallel transactions, rollback, owner-safe release, and tenant/issuer scope cases before declaring production enforcement complete.
