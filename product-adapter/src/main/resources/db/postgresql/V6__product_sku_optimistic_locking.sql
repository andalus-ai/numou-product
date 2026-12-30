-- V6__product_sku_optimistic_locking.sql
-- Add tenant-local optimistic-lock revisions for Product and SKU aggregates.
ALTER TABLE numou_product
    ADD COLUMN version bigint NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_numou_product_version_non_negative CHECK (version >= 0);

ALTER TABLE numou_sku
    ADD COLUMN version bigint NOT NULL DEFAULT 0,
    ADD CONSTRAINT ck_numou_sku_version_non_negative CHECK (version >= 0);
