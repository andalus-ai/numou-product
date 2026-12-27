package tech.kayys.numou.product.domain.capability;

/**
 * The level at which a capability is asserted.
 *
 * <p>Scope is explicit so consumers do not accidentally treat a capability
 * assigned to one SKU or variant as a fact about every product variant.</p>
 */
public enum CapabilityScope {
    PRODUCT,
    VARIANT,
    SKU
}
