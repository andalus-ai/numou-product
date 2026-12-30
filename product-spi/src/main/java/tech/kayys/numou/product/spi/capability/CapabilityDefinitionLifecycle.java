package tech.kayys.numou.product.spi.capability;

import tech.kayys.numou.product.domain.capability.ProductCapabilityId;
import java.time.Instant;
import java.util.Objects;

/** Lifecycle metadata kept separate from the immutable definition contract. */
public record CapabilityDefinitionLifecycle(ProductCapabilityId id, CapabilityVersion version,
        CapabilityDefinitionStatus status, Instant changedAt) {
    public CapabilityDefinitionLifecycle {
        Objects.requireNonNull(id, "Capability id cannot be null");
        Objects.requireNonNull(version, "Capability version cannot be null");
        Objects.requireNonNull(status, "Lifecycle status cannot be null");
        Objects.requireNonNull(changedAt, "Lifecycle change time cannot be null");
    }

    public CapabilityDefinitionLifecycle transitionTo(CapabilityDefinitionStatus next, Instant at) {
        Objects.requireNonNull(next, "Next status cannot be null");
        Objects.requireNonNull(at, "Transition time cannot be null");
        if (at.isBefore(changedAt)) throw new IllegalArgumentException("Lifecycle transition time cannot move backwards");
        boolean allowed = switch (status) {
            case ACTIVE -> next == CapabilityDefinitionStatus.DEPRECATED || next == CapabilityDefinitionStatus.RETIRED;
            case DEPRECATED -> next == CapabilityDefinitionStatus.RETIRED;
            case RETIRED -> false;
        };
        if (!allowed) throw new IllegalStateException("Unsupported capability lifecycle transition: " + status + " -> " + next);
        return new CapabilityDefinitionLifecycle(id, version, next, at);
    }
}
