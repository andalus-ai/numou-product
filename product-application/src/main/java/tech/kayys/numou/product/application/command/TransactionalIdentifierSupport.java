package tech.kayys.numou.product.application.command;

import tech.kayys.numou.product.domain.identifier.DefaultIdentifierNormalizer;
import tech.kayys.numou.product.domain.identifier.DefaultIdentifierValidator;
import tech.kayys.numou.product.domain.identifier.ProductIdentifier;
import tech.kayys.numou.product.domain.identifier.ProductIdentifierScope;
import tech.kayys.numou.product.domain.sku.SkuIdentifier;
import tech.kayys.numou.product.domain.sku.SkuIdentifierType;
import tech.kayys.numou.product.spi.port.IdentifierUniquenessKey;
import tech.kayys.numou.product.spi.port.ProductExecutionContext;

final class TransactionalIdentifierSupport {
    private static final DefaultIdentifierNormalizer NORMALIZER =
            new DefaultIdentifierNormalizer();
    private static final DefaultIdentifierValidator VALIDATOR =
            new DefaultIdentifierValidator();

    private TransactionalIdentifierSupport() { }

    static ProductIdentifier normalize(ProductIdentifier identifier) {
        ProductIdentifier normalized = new ProductIdentifier(
                identifier.type(),
                NORMALIZER.normalize(identifier.type(), identifier.value()),
                identifier.scope());
        VALIDATOR.validate(normalized);
        return normalized;
    }

    static SkuIdentifier normalize(SkuIdentifier identifier) {
        SkuIdentifier normalized = new SkuIdentifier(
                identifier.type(),
                NORMALIZER.normalize(identifier.type(), identifier.value()));
        VALIDATOR.validate(normalized);
        return normalized;
    }

    static IdentifierUniquenessKey key(
            ProductIdentifier identifier, ProductExecutionContext context) {
        return new IdentifierUniquenessKey(
                identifier.type().name(), identifier.value(), identifier.scope(),
                context.tenantId(), context.issuerId());
    }

    static IdentifierUniquenessKey key(
            SkuIdentifier identifier, ProductExecutionContext context) {
        ProductIdentifierScope scope = switch (identifier.type()) {
            case EAN, UPC, GTIN, ISBN -> ProductIdentifierScope.GLOBAL;
            case SUPPLIER_CODE -> ProductIdentifierScope.SUPPLIER;
            case MANUFACTURER_CODE -> ProductIdentifierScope.MANUFACTURER;
            case CUSTOM -> ProductIdentifierScope.CUSTOM;
            case LEGACY_CODE -> ProductIdentifierScope.TENANT;
        };
        return new IdentifierUniquenessKey(
                identifier.type().name(), identifier.value(), scope,
                context.tenantId(), context.issuerId());
    }
}
