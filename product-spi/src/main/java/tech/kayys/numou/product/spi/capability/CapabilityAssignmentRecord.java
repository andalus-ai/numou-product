package tech.kayys.numou.product.spi.capability;

import java.time.Instant;
import java.util.Objects;
import tech.kayys.numou.product.domain.capability.CapabilityScope;
import tech.kayys.numou.product.domain.capability.ProductCapabilityId;

/**
 * Immutable persistence representation of a capability assignment.
 *
 * <p>Tenant identity is explicit at the persistence boundary. It must never
 * be inferred from targetReference because target references are not globally
 * unique across tenants.</p>
 */
public record CapabilityAssignmentRecord(
        String tenantId,
        String targetReference,
        ProductCapabilityId capabilityId,
        CapabilityVersion version,
        CapabilityScope scope,
        Instant createdAt,
        String createdBy
) {
    public CapabilityAssignmentRecord {
        tenantId = requireText(tenantId, "Tenant id");
        targetReference = requireText(targetReference, "Target reference");
        Objects.requireNonNull(capabilityId, "Capability id cannot be null");
        Objects.requireNonNull(version, "Capability version cannot be null");
        Objects.requireNonNull(scope, "Capability scope cannot be null");
        Objects.requireNonNull(createdAt, "Created at cannot be null");
        createdBy = requireText(createdBy, "Created by");
    }

    private static String requireText(String value, String name) {
        String normalized = Objects.requireNonNull(value, name + " cannot be null").trim();
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException(name + " cannot be blank");
        }
        return normalized;
    }
}
