package tech.kayys.numou.product.domain.event;

import tech.kayys.numou.foundation.domain.event.DomainEvent;
import tech.kayys.numou.product.domain.variant.ProductVariantId;

import java.time.Instant;
import java.util.UUID;

/** Raised when a variant attribute is added or its value changes. */
public record ProductVariantAttributeChanged(
        UUID eventId,
        Instant occurredAt,
        ProductVariantId variantId,
        String code,
        String previousValue,
        String newValue
) implements DomainEvent {
    @Override
    public String eventType() {
        return "product.product-variant-attribute-changed";
    }
}
