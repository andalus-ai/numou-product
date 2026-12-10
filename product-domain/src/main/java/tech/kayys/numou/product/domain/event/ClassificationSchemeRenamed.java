package tech.kayys.numou.product.domain.event;

import tech.kayys.numou.foundation.domain.event.DomainEvent;
import tech.kayys.numou.product.domain.classification.ClassificationSchemeId;

import java.time.Instant;
import java.util.UUID;

/** Raised when a classification scheme display name changes. */
public record ClassificationSchemeRenamed(
        UUID eventId,
        Instant occurredAt,
        ClassificationSchemeId schemeId,
        String oldName,
        String newName
) implements DomainEvent {
    @Override
    public String eventType() {
        return "product.classification-scheme-renamed";
    }
}
