package tech.kayys.numou.product.adapter.memory;

import tech.kayys.numou.product.domain.product.ProductId;
import tech.kayys.numou.product.domain.sku.SkuId;
import tech.kayys.numou.product.spi.port.IdentifierUniquenessKey;
import tech.kayys.numou.product.spi.port.IdentifierUniquenessRepository;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * Process-local atomic implementation for tests and demo profiles only.
 * It is not durable, shared across instances, or suitable for production
 * multi-node deployments.
 */
public final class InMemoryIdentifierUniquenessRepository
        implements IdentifierUniquenessRepository {

    private final ConcurrentMap<IdentifierUniquenessKey, ProductId> productClaims =
            new ConcurrentHashMap<>();
    private final ConcurrentMap<IdentifierUniquenessKey, SkuId> skuClaims =
            new ConcurrentHashMap<>();

    @Override
    public CompletionStage<Boolean> existsProductIdentifier(IdentifierUniquenessKey key) {
        return completed(productClaims.containsKey(requireKey(key)));
    }

    @Override
    public CompletionStage<Boolean> existsSkuIdentifier(IdentifierUniquenessKey key) {
        return completed(skuClaims.containsKey(requireKey(key)));
    }

    @Override
    public CompletionStage<Boolean> claimProductIdentifier(
            IdentifierUniquenessKey key, ProductId productId) {
        Objects.requireNonNull(productId, "productId cannot be null");
        ProductId existing = productClaims.putIfAbsent(requireKey(key), productId);
        return completed(existing == null || existing.equals(productId));
    }

    @Override
    public CompletionStage<Boolean> releaseProductIdentifier(
            IdentifierUniquenessKey key, ProductId productId) {
        Objects.requireNonNull(productId, "productId cannot be null");
        return completed(productClaims.remove(requireKey(key), productId));
    }

    @Override
    public CompletionStage<Boolean> claimSkuIdentifier(
            IdentifierUniquenessKey key, SkuId skuId) {
        Objects.requireNonNull(skuId, "skuId cannot be null");
        SkuId existing = skuClaims.putIfAbsent(requireKey(key), skuId);
        return completed(existing == null || existing.equals(skuId));
    }

    @Override
    public CompletionStage<Boolean> releaseSkuIdentifier(
            IdentifierUniquenessKey key, SkuId skuId) {
        Objects.requireNonNull(skuId, "skuId cannot be null");
        return completed(skuClaims.remove(requireKey(key), skuId));
    }

    private static IdentifierUniquenessKey requireKey(IdentifierUniquenessKey key) {
        return Objects.requireNonNull(key, "identifier key cannot be null");
    }

    private static <T> CompletionStage<T> completed(T value) {
        return CompletableFuture.completedFuture(value);
    }
}
