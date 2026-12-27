package tech.kayys.numou.product.spi.exception;

/**
 * Raised when a Product Variant write is based on a stale persistence revision.
 * Application boundaries should translate this to
 * PRODUCT_VARIANT_CONCURRENT_MODIFICATION.
 */
public final class ProductVariantConcurrentModificationException extends RuntimeException {
    public ProductVariantConcurrentModificationException(String message) {
        super(message);
    }
}
