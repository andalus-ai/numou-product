package tech.kayys.numou.product.domain.product;

/**
 * Describes what a product fundamentally is, independently of how it is
 * packaged, priced, sold, billed, or delivered.
 *
 * <p>This is deliberately smaller in scope than the legacy {@link ProductType}.
 * In particular, subscription and fee are commercial concepts, while bundle
 * describes composition; none is a product nature.</p>
 */
public enum ProductNature {
    PHYSICAL,
    DIGITAL,
    SERVICE
}
