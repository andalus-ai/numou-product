# PostgreSQL Product Variant persistence

## Ownership and transaction boundary

Product variants are first-class Product-domain aggregates. The PostgreSQL
adapter stores them in `numou_product_variant` and their selected descriptive
attributes in `numou_product_variant_attribute`.

Every query is tenant-predicated using the trusted tenant supplied when the
repository is composed. The repository receives the connection owned by
`JdbcProductWriteUnitOfWork`; it never opens, commits, rolls back, or closes
that connection. Variant writes, SKU writes, identifier claims, and outbox
appends therefore share the same transaction when accessed through
`ProductWriteSession`.

## Referential integrity

- A variant has a composite foreign key to its owning Product.
- A SKU's optional variant reference uses a composite foreign key containing
  tenant and product IDs. A SKU cannot reference a variant from another
  tenant or another Product.
- Variant attributes are persisted as rows keyed by tenant, variant, and
  attribute code.
- Deleting a Product cascades to its variants; deleting a variant referenced
  by a SKU is restricted by the SKU foreign key. The lifecycle should normally
  use DISCONTINUED/ARCHIVED rather than physical deletion.

## Hydration

`ProductVariant.reconstitute` restores lifecycle state and attributes without
raising a creation or mutation event. Repository hydration is not a domain
command and must not create outbox records.

## Runtime constraints

The implementation uses synchronous JDBC and wraps results in
`CompletionStage`, consistent with the existing PostgreSQL repositories.
Invoke it on a bounded blocking worker, never an event-loop thread. Do not
share a transaction-bound repository/session concurrently or retain it after
the unit-of-work callback completes.

## Migration

Apply V3 after V1 and V2. Existing SKU rows with non-null `variant_id` must
have a matching variant row before V3 is applied; otherwise the new foreign
key will correctly reject the migration. The migration intentionally does
not synthesize variants from dangling UUID references. Reconcile such rows
before rollout.
