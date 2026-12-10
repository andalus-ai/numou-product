package tech.kayys.numou.product.domain.event;

import tech.kayys.numou.foundation.domain.event.DomainEvent;
import tech.kayys.numou.product.domain.variant.ProductVariantId;

import java.time.Instant;
import java.util.UUID;

/** Raised when an attribute is removed from a product variant. */
public record ProductVariantAttributeRemoved(
        UUID eventId,
        Instant occurredAt,
        ProductVariantId variantId,
        String code,
        String previousValue
) implements DomainEvent {
    @Override
    public String eventType() {
        return "product.product-variant-attribute-removed";
    }
}
