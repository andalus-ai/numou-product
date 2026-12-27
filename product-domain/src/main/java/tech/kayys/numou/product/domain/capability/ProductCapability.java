package tech.kayys.numou.product.domain.capability;

import java.util.Objects;

/**
 * A capability assertion at a defined product-model scope.
 *
 * <p>This value object records the semantic assertion only. Capability
 * definitions, schemas, validation policies, configuration, and handlers
 * belong to extension/application services rather than the product domain.</p>
 */
public record ProductCapability(
        ProductCapabilityId id,
        CapabilityScope scope
) {
    public ProductCapability {
        Objects.requireNonNull(id, "Capability id cannot be null");
        Objects.requireNonNull(scope, "Capability scope cannot be null");
    }
}
