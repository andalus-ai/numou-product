package tech.kayys.numou.product.spi.port;

/**
 * Canonical tenant-scoped Product/SKU code key. The application must normalize
 * the code before constructing this value and resolve tenantId from trusted
 * platform context, never directly from an untrusted request body.
 */
public record TenantScopedCodeKey(String tenantId, String normalizedCode) {
    public TenantScopedCodeKey {
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("Tenant id cannot be blank");
        }
        if (normalizedCode == null || normalizedCode.isBlank()) {
            throw new IllegalArgumentException("Normalized code cannot be blank");
        }
        tenantId = tenantId.trim();
        normalizedCode = normalizedCode.trim();
    }
}
