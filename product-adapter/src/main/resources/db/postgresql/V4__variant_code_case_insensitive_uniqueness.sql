-- Enforce case-insensitive variant code uniqueness within a Product.
-- Resolve existing case-folded duplicates before applying this migration.
ALTER TABLE numou_product_variant
    DROP CONSTRAINT uq_numou_product_variant_product_code;

CREATE UNIQUE INDEX uq_numou_product_variant_product_code_ci
    ON numou_product_variant (tenant_id, product_id, lower(code));
