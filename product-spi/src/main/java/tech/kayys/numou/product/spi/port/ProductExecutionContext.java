package tech.kayys.numou.product.spi.port;

import java.util.Objects;

/**
 * Trusted execution scope resolved by the hosting platform.
 *
 * <p>This value must be created by an authenticated platform adapter. It must
 * never be populated from a Product command, request body, query parameter, or
 * caller-controlled metadata. Product domain objects remain tenant-agnostic;
 * this context is used only at application/persistence boundaries.</p>
 */
public record ProductExecutionContext(String tenantId, String issuerId) {

    public ProductExecutionContext {
        tenantId = requireNonBlank(tenantId, "tenantId");
        issuerId = issuerId == null ? null : requireNonBlank(issuerId, "issuerId");
    }

    public ProductExecutionContext(String tenantId) {
        this(tenantId, null);
    }

    private static String requireNonBlank(String value, String name) {
        Objects.requireNonNull(value, name + " cannot be null");
        String normalized = value.trim();
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException(name + " cannot be blank");
        }
        return normalized;
    }
}
