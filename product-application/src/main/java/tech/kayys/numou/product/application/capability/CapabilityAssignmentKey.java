package tech.kayys.numou.product.application.capability;

import tech.kayys.numou.product.domain.capability.CapabilityScope;
import tech.kayys.numou.product.domain.capability.ProductCapabilityId;
import java.util.Objects;

/** Natural uniqueness key; durable adapters must enforce it atomically. */
public record CapabilityAssignmentKey(
        String targetReference,
        ProductCapabilityId capabilityId,
        CapabilityScope scope
) {
    public CapabilityAssignmentKey {
        targetReference = Objects.requireNonNull(targetReference, "Target reference cannot be null").trim();
        if (targetReference.isEmpty()) throw new IllegalArgumentException("Target reference cannot be blank");
        Objects.requireNonNull(capabilityId, "Capability id cannot be null");
        Objects.requireNonNull(scope, "Capability scope cannot be null");
    }
}
