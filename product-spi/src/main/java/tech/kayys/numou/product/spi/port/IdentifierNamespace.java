package tech.kayys.numou.product.spi.port;

import tech.kayys.numou.product.domain.identifier.ProductIdentifierScope;
import java.util.Objects;

/**
 * Trusted uniqueness namespace resolved by the application/platform boundary.
 * Tenant and issuer keys must never be copied from untrusted request fields.
 */
public record IdentifierNamespace(ProductIdentifierScope scope, String tenantId, String issuerId) {
    public IdentifierNamespace {
        Objects.requireNonNull(scope, "Identifier scope cannot be null");
        switch (scope) {
            case GLOBAL -> {
                if (tenantId != null || issuerId != null)
                    throw new IllegalArgumentException("Global namespace must not carry tenant or issuer");
            }
            case TENANT -> require(tenantId, "Tenant id");
            case SUPPLIER, MANUFACTURER, CUSTOM -> {
                require(tenantId, "Tenant id");
                require(issuerId, "Issuer id");
            }
        }
        tenantId = clean(tenantId);
        issuerId = clean(issuerId);
    }

    public static IdentifierNamespace global() {
        return new IdentifierNamespace(ProductIdentifierScope.GLOBAL, null, null);
    }

    public static IdentifierNamespace tenant(String tenantId) {
        return new IdentifierNamespace(ProductIdentifierScope.TENANT, tenantId, null);
    }

    public static IdentifierNamespace issuer(ProductIdentifierScope scope, String tenantId, String issuerId) {
        if (scope != ProductIdentifierScope.SUPPLIER
                && scope != ProductIdentifierScope.MANUFACTURER
                && scope != ProductIdentifierScope.CUSTOM)
            throw new IllegalArgumentException("Issuer namespace requires SUPPLIER, MANUFACTURER, or CUSTOM scope");
        return new IdentifierNamespace(scope, tenantId, issuerId);
    }

    private static String clean(String value) { return value == null ? null : value.trim(); }
    private static void require(String value, String field) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(field + " cannot be blank");
    }
}
