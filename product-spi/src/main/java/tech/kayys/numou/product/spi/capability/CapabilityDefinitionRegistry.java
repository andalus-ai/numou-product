package tech.kayys.numou.product.spi.capability;

import tech.kayys.numou.product.domain.capability.ProductCapabilityId;

import java.util.List;
import java.util.Optional;

/**
 * Port for resolving and registering versioned capability definitions.
 *
 * <p>Implementations own persistence, tenant/global visibility, authorization,
 * concurrency, and audit policy. Registration of an identical definition
 * should be idempotent; a different definition at the same id and version
 * must be rejected rather than silently overwritten.</p>
 */
public interface CapabilityDefinitionRegistry {

    Optional<CapabilityDefinition> find(
            ProductCapabilityId id,
            CapabilityVersion version
    );

    List<CapabilityDefinition> findAll(ProductCapabilityId id);

    void register(CapabilityDefinition definition);
}
