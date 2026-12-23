package tech.kayys.numou.product.spi.port;

import tech.kayys.numou.product.domain.identifier.ProductIdentifierScope;
import java.util.Objects;

/**
 * Persistence-boundary key for cross-aggregate identifier uniqueness.
 * Values must already be canonicalized and validated by the application.
 * Tenant and issuer identifiers are platform-owned opaque keys and do not
 * belong in the pure Product domain.
 */
public record IdentifierUniquenessKey(
        String identifierType,
        String normalizedValue,
        ProductIdentifierScope scope,
        String tenantId,
        String issuerId
) {
    public IdentifierUniquenessKey {
        if (identifierType == null || identifierType.isBlank()) {
            throw new IllegalArgumentException("Identifier type cannot be blank");
        }
        if (normalizedValue == null || normalizedValue.isBlank()) {
            throw new IllegalArgumentException("Normalized identifier cannot be blank");
        }
        Objects.requireNonNull(scope, "Identifier scope cannot be null");
        identifierType = identifierType.trim();
        normalizedValue = normalizedValue.trim();
        switch (scope) {
            case GLOBAL -> { }
            case TENANT -> require(tenantId, "Tenant id");
            case SUPPLIER, MANUFACTURER, CUSTOM -> {
                require(tenantId, "Tenant id");
                require(issuerId, "Issuer id");
            }
        }
    }
    private static void require(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " cannot be blank for this identifier scope");
        }
    }
}
