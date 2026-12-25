-- V1__product_claims_and_outbox.sql
-- PostgreSQL 15+. Schema baseline for the Product SPI write boundary.
-- This migration is deliberately not wired into the legacy product-runtime:
-- that Quarkus prototype is excluded from the Maven reactor.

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
    CONSTRAINT ck_product_identifier_scope CHECK (
        (scope = 'GLOBAL' AND tenant_key = '' AND issuer_key = '') OR
        (scope = 'TENANT' AND tenant_key <> '' AND issuer_key = '') OR
        (scope IN ('SUPPLIER', 'MANUFACTURER', 'CUSTOM')
            AND tenant_key <> '' AND issuer_key <> '')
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
    CONSTRAINT ck_sku_identifier_scope CHECK (
        (scope = 'GLOBAL' AND tenant_key = '' AND issuer_key = '') OR
        (scope = 'TENANT' AND tenant_key <> '' AND issuer_key = '') OR
        (scope IN ('SUPPLIER', 'MANUFACTURER', 'CUSTOM')
            AND tenant_key <> '' AND issuer_key <> '')
    )
);

CREATE TABLE product_code_claim (
    tenant_id       varchar(128) NOT NULL,
    normalized_code varchar(256) NOT NULL,
    product_id      uuid NOT NULL,
    created_at      timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT pk_product_code_claim PRIMARY KEY (tenant_id, normalized_code)
);

CREATE TABLE sku_code_claim (
    tenant_id       varchar(128) NOT NULL,
    normalized_code varchar(256) NOT NULL,
    sku_id          uuid NOT NULL,
    created_at      timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT pk_sku_code_claim PRIMARY KEY (tenant_id, normalized_code)
);

-- A generic, durable outbox owned by this bounded context. It intentionally
-- stores an opaque JSON payload so transport/broker schemas remain outside
-- the Product domain.
CREATE TABLE numou_product_outbox (
    id              uuid         NOT NULL,
    tenant_id       varchar(128) NOT NULL,
    aggregate_type  varchar(64)  NOT NULL,
    aggregate_id    uuid         NOT NULL,
    event_type      varchar(192) NOT NULL,
    event_version  integer      NOT NULL DEFAULT 1,
    payload         jsonb        NOT NULL,
    occurred_at     timestamptz  NOT NULL,
    available_at    timestamptz  NOT NULL DEFAULT now(),
    published_at    timestamptz,
    attempt_count   integer      NOT NULL DEFAULT 0,
    locked_until    timestamptz,
    lock_owner      varchar(128),
    last_error      varchar(2048),
    CONSTRAINT pk_numou_product_outbox PRIMARY KEY (id),
    CONSTRAINT ck_numou_product_outbox_attempts CHECK (attempt_count >= 0),
    CONSTRAINT ck_numou_product_outbox_version CHECK (event_version > 0)
);

CREATE INDEX idx_product_outbox_ready
    ON numou_product_outbox (available_at, occurred_at)
    WHERE published_at IS NULL;

CREATE INDEX idx_product_outbox_aggregate
    ON numou_product_outbox (aggregate_type, aggregate_id, occurred_at);
