package tech.kayys.numou.product.spi.port;

import tech.kayys.numou.product.domain.product.ProductId;
import tech.kayys.numou.product.domain.sku.SkuId;

import java.util.concurrent.CompletionStage;

/**
 * Atomic uniqueness boundary for external Product and SKU identifiers.
 *
 * <p>Claim must be linearizable for a given key: exactly one distinct owner
 * may acquire it. Repeating a claim by the same owner is idempotent. Release
 * must only remove a claim owned by the supplied aggregate ID. Durable
 * implementations must enforce this with a database unique constraint and
 * transaction-aware insert/delete (or an equivalent atomic claim store).
 *
 * <p>Tenant and issuer dimensions are resolved by the trusted platform
 * boundary and represented in {@link IdentifierUniquenessKey}.
 */
public interface IdentifierUniquenessRepository {

    CompletionStage<Boolean> existsProductIdentifier(IdentifierUniquenessKey key);

    CompletionStage<Boolean> existsSkuIdentifier(IdentifierUniquenessKey key);

    /** Returns true when claimed or already owned by {@code productId}. */
    CompletionStage<Boolean> claimProductIdentifier(
            IdentifierUniquenessKey key, ProductId productId);

    /** Returns true only when the matching claim was owned and released. */
    CompletionStage<Boolean> releaseProductIdentifier(
            IdentifierUniquenessKey key, ProductId productId);

    /** Returns true when claimed or already owned by {@code skuId}. */
    CompletionStage<Boolean> claimSkuIdentifier(
            IdentifierUniquenessKey key, SkuId skuId);

    /** Returns true only when the matching claim was owned and released. */
    CompletionStage<Boolean> releaseSkuIdentifier(
            IdentifierUniquenessKey key, SkuId skuId);
}
