package tech.kayys.numou.product.domain.event;

import tech.kayys.numou.foundation.domain.event.DomainEvent;
import tech.kayys.numou.product.domain.classification.ClassificationNodeId;

import java.time.Instant;
import java.util.UUID;

/** Raised when a classification node's sibling ordering changes. */
public record ClassificationNodeSortOrderChanged(
        UUID eventId,
        Instant occurredAt,
        ClassificationNodeId nodeId,
        int oldSortOrder,
        int newSortOrder
) implements DomainEvent {
    @Override
    public String eventType() {
        return "product.classification-node-sort-order-changed";
    }
}
