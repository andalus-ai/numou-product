package tech.kayys.numou.product.domain.packaging;

import tech.kayys.numou.product.domain.identifier.IdentifierScheme;
import tech.kayys.numou.product.domain.identifier.IdentifierValue;
import tech.kayys.numou.product.domain.product.ProductId;

import java.util.Objects;

/**
 * A GTIN assignment to one product packaging configuration.
 *
 * <p>The packaging code is scoped by ProductId and identifies the existing
 * Packaging value within that Product's definition. This is an association
 * value object, not a new aggregate or stock/handling-unit identity.</p>
 */
public record PackagingIdentifier(
        ProductId productId,
        String packagingCode,
        PackagingLevel level,
        IdentifierValue identifier
) {
    public PackagingIdentifier {
        Objects.requireNonNull(productId, "productId cannot be null");
        Objects.requireNonNull(level, "level cannot be null");
        Objects.requireNonNull(identifier, "identifier cannot be null");
        if (packagingCode == null || packagingCode.isBlank()) {
            throw new IllegalArgumentException("Packaging code cannot be blank");
        }
        packagingCode = packagingCode.trim();
        if (!isGtin(identifier.scheme())) {
            throw new IllegalArgumentException("Packaging trade-item identifiers must use a GTIN scheme");
        }
    }

    private static boolean isGtin(IdentifierScheme scheme) {
        return switch (scheme) {
            case GTIN, GTIN_8, GTIN_12, GTIN_13, GTIN_14 -> true;
            default -> false;
        };
    }
}
