package tech.kayys.numou.product.domain.identifier;

/** Additive compatibility mapping from the established ProductIdentifierType. */
public final class IdentifierSchemeMapping {
    private IdentifierSchemeMapping() { }

    public static IdentifierScheme from(ProductIdentifierType type) {
        if (type == null) throw new IllegalArgumentException("Product identifier type cannot be null");
        return switch (type) {
            case INTERNAL_CODE -> IdentifierScheme.INTERNAL_CODE;
            case GTIN -> IdentifierScheme.GTIN_14;
            case EAN -> IdentifierScheme.GTIN_13;
            case UPC -> IdentifierScheme.GTIN_12;
            case ISBN -> IdentifierScheme.ISBN_13;
            case MANUFACTURER_CODE -> IdentifierScheme.MANUFACTURER_PART_NUMBER;
            case SUPPLIER_CODE -> IdentifierScheme.SUPPLIER_CODE;
            case LEGACY_CODE -> IdentifierScheme.LEGACY_CODE;
            case EXTERNAL_CODE -> IdentifierScheme.EXTERNAL_CODE;
            case CUSTOM -> IdentifierScheme.CUSTOM;
        };
    }
}
