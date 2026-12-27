package tech.kayys.numou.product.spi.port;

import tech.kayys.numou.product.domain.identifier.IdentifierValue;
import java.util.Objects;

/** Builds persistence uniqueness keys from validated values and trusted namespace context. */
public final class IdentifierUniquenessKeyFactory {
    private IdentifierUniquenessKeyFactory() { }

    public static IdentifierUniquenessKey create(IdentifierValue value, IdentifierNamespace namespace) {
        Objects.requireNonNull(value, "Identifier value cannot be null");
        Objects.requireNonNull(namespace, "Identifier namespace cannot be null");
        return new IdentifierUniquenessKey(value.scheme().name(), value.normalizedValue(),
                namespace.scope(), namespace.tenantId(), namespace.issuerId());
    }
}
