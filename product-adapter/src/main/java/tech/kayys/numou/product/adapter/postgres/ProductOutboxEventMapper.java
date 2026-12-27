package tech.kayys.numou.product.adapter.postgres;
import tech.kayys.numou.foundation.domain.event.DomainEvent;
/**
 * Explicit host-provided mapping from a domain event to aggregate identity,
 * schema version, and a JSON payload. Implementations must use a stable,
 * allow-listed serializer; never use toString(), Java serialization, arbitrary
 * reflection, or class names supplied by event payloads.
 */
@FunctionalInterface
public interface ProductOutboxEventMapper {
    ProductOutboxEventDescriptor describe(DomainEvent event);
}
