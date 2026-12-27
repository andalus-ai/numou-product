-- V3__product_variants.sql
-- Product variants are tenant-owned aggregates and must belong to a Product
-- in the same tenant. SKU variant references are constrained to the same
-- Product, preventing cross-product variant assignment at the database edge.

CREATE TABLE numou_product_variant (
    tenant_id   varchar(128) NOT NULL,
    id          uuid NOT NULL,
    product_id  uuid NOT NULL,
    code        varchar(256) NOT NULL,
    name        varchar(512) NOT NULL,
    status      varchar(24) NOT NULL,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT pk_numou_product_variant PRIMARY KEY (tenant_id, id),
    CONSTRAINT uq_numou_product_variant_product_ref
        UNIQUE (tenant_id, product_id, id),
    CONSTRAINT uq_numou_product_variant_product_code
        UNIQUE (tenant_id, product_id, code),
    CONSTRAINT fk_numou_product_variant_product
        FOREIGN KEY (tenant_id, product_id)
        REFERENCES numou_product (tenant_id, id) ON DELETE CASCADE,
    CONSTRAINT ck_numou_product_variant_status
        CHECK (status IN ('DRAFT', 'ACTIVE', 'DISCONTINUED', 'ARCHIVED'))
);

CREATE INDEX idx_numou_product_variant_product
    ON numou_product_variant (tenant_id, product_id);

CREATE TABLE numou_product_variant_attribute (
    tenant_id       varchar(128) NOT NULL,
    variant_id      uuid NOT NULL,
    attribute_code  varchar(128) NOT NULL,
    attribute_value varchar(512) NOT NULL,
    CONSTRAINT pk_numou_product_variant_attribute
        PRIMARY KEY (tenant_id, variant_id, attribute_code),
    CONSTRAINT fk_numou_product_variant_attribute_variant
        FOREIGN KEY (tenant_id, variant_id)
        REFERENCES numou_product_variant (tenant_id, id) ON DELETE CASCADE
);

ALTER TABLE numou_sku
    ADD CONSTRAINT fk_numou_sku_product_variant
    FOREIGN KEY (tenant_id, product_id, variant_id)
    REFERENCES numou_product_variant (tenant_id, product_id, id);
