# PostgreSQL write-session integration tests

`PostgresProductWriteSessionIntegrationTest` exercises the production composition rather than issuing only raw SQL:

- `JdbcProductWriteUnitOfWork`
- `PostgresJdbcProductWriteSessionFactory`
- tenant-bound Product, SKU and Variant repositories
- `PostgresProductOutboxAppender`
- the host-supplied event mapper contract

It verifies a successful transaction persists Product, Variant, Variant attributes, and their outbox records. A second test deliberately supplies invalid JSON for a later Variant event after the Product event has already been appended; PostgreSQL rejects the later outbox statement and the unit of work must roll back all aggregate, attribute, and earlier outbox writes.

The suite uses the same opt-in environment as `PostgresVariantSchemaIntegrationTest`: `NUMOU_PRODUCT_PG_URL` is required, while `NUMOU_PRODUCT_PG_USER` and `NUMOU_PRODUCT_PG_PASSWORD` are optional. A PostgreSQL JDBC driver must be supplied by the test runtime. Each test class creates and drops a private schema and applies V1–V6.

Run both integration suites with:

```bash
mvn -pl product-adapter -am -Dtest='Postgres*IntegrationTest' -Dsurefire.failIfNoSpecifiedTests=false test
```

The tests have been added but not executed in this change environment. They must run against a real PostgreSQL instance before the adapter transaction boundary is considered verified.

## Product and SKU optimistic-lock coverage (V6)

The integration schema applies `V6__product_sku_optimistic_locking.sql` after V5. The PostgreSQL write-session suite covers:

- persistence markers remain unadvanced when a transaction rolls back;
- new Product and SKU rows are inserted strictly;
- successful commits advance their persistence metadata;
- two independently reconstituted copies cannot both update from the same revision;
- stale Product and SKU updates fail rather than silently overwriting the committed state.

The test requires `NUMOU_PRODUCT_PG_URL` and a PostgreSQL JDBC driver on the test classpath. These cases are test contracts until run against a configured PostgreSQL instance.
