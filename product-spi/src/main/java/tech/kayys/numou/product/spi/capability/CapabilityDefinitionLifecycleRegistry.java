package tech.kayys.numou.product.spi.capability;
import tech.kayys.numou.product.domain.capability.ProductCapabilityId;
import java.util.Optional;
/** Read port for lifecycle metadata associated with an exact capability version. */
public interface CapabilityDefinitionLifecycleRegistry {
    Optional<CapabilityDefinitionLifecycle> find(ProductCapabilityId id, CapabilityVersion version);
}
