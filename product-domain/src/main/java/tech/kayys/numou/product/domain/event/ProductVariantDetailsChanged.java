package tech.kayys.numou.product.domain.event;

import tech.kayys.numou.foundation.domain.event.DomainEvent;
import tech.kayys.numou.product.domain.variant.ProductVariantId;

import java.time.Instant;
import java.util.UUID;

/** Raised when the canonical code or display name of a variant changes. */
public record ProductVariantDetailsChanged(
        UUID eventId,
        Instant occurredAt,
        ProductVariantId variantId,
        String previousCode,
        String newCode,
        String previousName,
        String newName
) implements DomainEvent {
    @Override
    public String eventType() {
        return "product.product-variant-details-changed";
    }
}
