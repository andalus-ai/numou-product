package tech.kayys.numou.product.domain.packaging;

/**
 * Trade-item level of a product packaging configuration.
 *
 * <p>This describes how a product is packaged for trade identification;
 * it is not an inventory unit, handling unit, shipment, or logistics SSCC.</p>
 */
public enum PackagingLevel {
    /** Lowest/base consumer or usage unit. */
    BASE_UNIT,
    /** A pack containing multiple base units. */
    INNER_PACK,
    /** A case/carton intended for trade or distribution. */
    CASE,
    /** A palletized trade item; logistics handling identity remains external. */
    PALLET,
    /** A valid trade-item level not represented by the common values above. */
    OTHER_TRADE_ITEM
}
