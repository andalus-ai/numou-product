package tech.kayys.numou.product.adapter.postgres;
import java.util.Objects;
import java.util.UUID;
/** Persistence metadata supplied by the host's explicit domain-event mapping. */
public record ProductOutboxEventDescriptor(String aggregateType, UUID aggregateId, int eventVersion, String payloadJson) {
    public ProductOutboxEventDescriptor {
        aggregateType = requireText(aggregateType, "aggregateType");
        aggregateId = Objects.requireNonNull(aggregateId, "aggregateId cannot be null");
        if (eventVersion < 1) throw new IllegalArgumentException("eventVersion must be positive");
        payloadJson = requireText(payloadJson, "payloadJson");
    }
    private static String requireText(String value, String name) {
        Objects.requireNonNull(value, name + " cannot be null");
        String normalized = value.trim();
        if (normalized.isEmpty()) throw new IllegalArgumentException(name + " cannot be blank");
        return normalized;
    }
}
