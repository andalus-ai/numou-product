# PostgreSQL integration verification

## Running the opt-in schema contract suite

The adapter module includes an opt-in JUnit suite that applies PostgreSQL migrations V1–V5 into a private schema and verifies the database contracts needed by Product Variant persistence.

The suite deliberately does not add a PostgreSQL driver or Testcontainers dependency to the reusable adapter module. The host/build environment supplies the PostgreSQL JDBC driver and a disposable PostgreSQL database.

Environment:

- `NUMOU_PRODUCT_PG_URL` (required to enable the suite)
- `NUMOU_PRODUCT_PG_USER` (optional; defaults to the empty string)
- `NUMOU_PRODUCT_PG_PASSWORD` (optional; defaults to the empty string)

Provide the PostgreSQL JDBC driver on the test runtime classpath, then run:

```bash
mvn -pl product-adapter -am -Dtest=PostgresVariantSchemaIntegrationTest -Dsurefire.failIfNoSpecifiedTests=false test
```

Without `NUMOU_PRODUCT_PG_URL`, JUnit aborts the integration-test class through an assumption. This is intentional: a regular unit-test run must not require a database.

The suite currently verifies:

1. V1–V5 apply in order to a clean PostgreSQL schema.
2. The V4 named case-insensitive unique index rejects equivalent codes with SQLSTATE `23505`.
3. The V5 revision predicate admits one writer and rejects a stale writer.
4. Two concurrent inserts for the same tenant/Product/code have exactly one winner.
5. Variant, attribute, and outbox writes roll back together when issued on one transaction connection.

## Important scope boundary

These are database contract tests, not a substitute for full adapter/UoW integration tests. They exercise PostgreSQL DDL and transaction semantics directly; they do not yet instantiate `PostgresProductVariantRepository`, the composed write-session factory, or the application command handlers. In particular, test 5 proves same-connection rollback semantics but does not prove that every production adapter path uses that connection. The next verification slice should wire the actual adapter composition to this disposable database and assert end-to-end rollback/outbox behavior.

The suite has not been executed in this change environment. A successful Maven run with a real PostgreSQL instance and JDBC driver is required before treating the migration and concurrency behavior as verified.
