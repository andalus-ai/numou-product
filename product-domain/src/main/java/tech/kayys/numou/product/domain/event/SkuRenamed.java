package tech.kayys.numou.product.domain.event;

import tech.kayys.numou.foundation.domain.event.DomainEvent;
import tech.kayys.numou.product.domain.sku.SkuId;

import java.time.Instant;
import java.util.UUID;

/** Raised when a SKU's display name changes. */
public record SkuRenamed(
        UUID eventId,
        Instant occurredAt,
        SkuId skuId,
        String previousName,
        String newName
) implements DomainEvent {

    @Override
    public String eventType() {
        return "product.sku-renamed";
    }
}
