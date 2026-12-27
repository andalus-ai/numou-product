package tech.kayys.numou.product.spi.port;

import java.util.Objects;
import java.util.UUID;

/**
 * Lightweight owner reference returned by identifier resolution.
 * The lookup boundary deliberately returns identity only, not an aggregate graph.
 */
public record IdentifierOwnerReference(IdentifierOwnerType ownerType, UUID ownerId) {
    public IdentifierOwnerReference {
        Objects.requireNonNull(ownerType, "ownerType cannot be null");
        Objects.requireNonNull(ownerId, "ownerId cannot be null");
    }
}
