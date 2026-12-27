-- V2__product_and_sku_aggregates.sql
-- Tenant-owned Product and SKU aggregate persistence tables.
-- Product identity remains domain-neutral; tenant scope is enforced at the adapter boundary.

CREATE TABLE numou_product (
    tenant_id   varchar(128) NOT NULL,
    id          uuid NOT NULL,
    code        varchar(256) NOT NULL,
    name        varchar(512) NOT NULL,
    description varchar(10000),
    product_type varchar(32) NOT NULL,
    status      varchar(24) NOT NULL,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT pk_numou_product PRIMARY KEY (tenant_id, id),
    CONSTRAINT ck_numou_product_status CHECK (status IN ('DRAFT', 'ACTIVE', 'DISCONTINUED', 'ARCHIVED'))
);

CREATE INDEX idx_numou_product_tenant_code ON numou_product (tenant_id, code);
CREATE INDEX idx_numou_product_tenant_name ON numou_product (tenant_id, name);

CREATE TABLE numou_product_identifier (
    tenant_id        varchar(128) NOT NULL,
    product_id       uuid NOT NULL,
    identifier_type  varchar(48) NOT NULL,
    identifier_value varchar(512) NOT NULL,
    identifier_scope varchar(24) NOT NULL,
    CONSTRAINT pk_numou_product_identifier PRIMARY KEY
        (tenant_id, product_id, identifier_type, identifier_value, identifier_scope),
    CONSTRAINT fk_numou_product_identifier_product FOREIGN KEY (tenant_id, product_id)
        REFERENCES numou_product (tenant_id, id) ON DELETE CASCADE
);

CREATE TABLE numou_sku (
    tenant_id   varchar(128) NOT NULL,
    id          uuid NOT NULL,
    product_id  uuid NOT NULL,
    variant_id  uuid,
    code        varchar(256) NOT NULL,
    name        varchar(512) NOT NULL,
    status      varchar(24) NOT NULL,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT pk_numou_sku PRIMARY KEY (tenant_id, id),
    CONSTRAINT fk_numou_sku_product FOREIGN KEY (tenant_id, product_id)
        REFERENCES numou_product (tenant_id, id),
    CONSTRAINT ck_numou_sku_status CHECK (status IN ('DRAFT', 'ACTIVE', 'DISCONTINUED', 'ARCHIVED'))
);

CREATE INDEX idx_numou_sku_tenant_product ON numou_sku (tenant_id, product_id);
CREATE INDEX idx_numou_sku_tenant_code ON numou_sku (tenant_id, code);

CREATE TABLE numou_sku_identifier (
    tenant_id        varchar(128) NOT NULL,
    sku_id           uuid NOT NULL,
    identifier_type  varchar(48) NOT NULL,
    identifier_value varchar(512) NOT NULL,
    CONSTRAINT pk_numou_sku_identifier PRIMARY KEY
        (tenant_id, sku_id, identifier_type, identifier_value),
    CONSTRAINT fk_numou_sku_identifier_sku FOREIGN KEY (tenant_id, sku_id)
        REFERENCES numou_sku (tenant_id, id) ON DELETE CASCADE
);
