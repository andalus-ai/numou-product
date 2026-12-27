-- Optimistic-lock revision for tenant-scoped Product Variant updates.
-- Existing rows start at revision zero to preserve compatibility with
-- aggregates reconstituted before this migration.
ALTER TABLE numou_product_variant
    ADD COLUMN version bigint NOT NULL DEFAULT 0;

ALTER TABLE numou_product_variant
    ADD CONSTRAINT ck_numou_product_variant_version_nonnegative
    CHECK (version >= 0);
