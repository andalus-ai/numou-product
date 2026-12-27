package tech.kayys.numou.product.application.capability;

import tech.kayys.numou.product.domain.capability.CapabilityScope;
import tech.kayys.numou.product.domain.capability.ProductCapabilityId;
import tech.kayys.numou.product.spi.capability.CapabilityVersion;
import java.util.Objects;

/** A version-pinned capability assignment to one product-model target. */
public record CapabilityAssignment(
        String targetReference,
        ProductCapabilityId capabilityId,
        CapabilityVersion version,
        CapabilityScope scope
) {
    public CapabilityAssignment {
        targetReference = Objects.requireNonNull(targetReference, "Target reference cannot be null").trim();
        if (targetReference.isEmpty()) throw new IllegalArgumentException("Target reference cannot be blank");
        Objects.requireNonNull(capabilityId, "Capability id cannot be null");
        Objects.requireNonNull(version, "Capability version cannot be null");
        Objects.requireNonNull(scope, "Capability scope cannot be null");
    }

    /** Version is excluded so one target cannot carry parallel versions at one scope. */
    public CapabilityAssignmentKey key() {
        return new CapabilityAssignmentKey(targetReference, capabilityId, scope);
    }
}
