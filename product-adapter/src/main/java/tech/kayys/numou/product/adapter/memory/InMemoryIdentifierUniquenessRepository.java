package tech.kayys.numou.product.adapter.memory;

import tech.kayys.numou.product.domain.product.ProductId;
import tech.kayys.numou.product.domain.sku.SkuId;
import tech.kayys.numou.product.spi.port.IdentifierUniquenessKey;
import tech.kayys.numou.product.spi.port.IdentifierUniquenessRepository;
import tech.kayys.numou.product.spi.port.TenantScopedCodeKey;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/** Process-local atomic adapter for tests/demo only; not durable or multi-node safe. */
public final class InMemoryIdentifierUniquenessRepository implements IdentifierUniquenessRepository {
    private final ConcurrentMap<IdentifierUniquenessKey, ProductId> productClaims = new ConcurrentHashMap<>();
    private final ConcurrentMap<IdentifierUniquenessKey, SkuId> skuClaims = new ConcurrentHashMap<>();
    private final ConcurrentMap<TenantScopedCodeKey, ProductId> productCodeClaims = new ConcurrentHashMap<>();
    private final ConcurrentMap<TenantScopedCodeKey, SkuId> skuCodeClaims = new ConcurrentHashMap<>();

    @Override public CompletionStage<Boolean> existsProductIdentifier(IdentifierUniquenessKey key) { return completed(productClaims.containsKey(require(key))); }
    @Override public CompletionStage<Boolean> existsSkuIdentifier(IdentifierUniquenessKey key) { return completed(skuClaims.containsKey(require(key))); }
    @Override public CompletionStage<Boolean> claimProductIdentifier(IdentifierUniquenessKey key, ProductId owner) { return claim(productClaims, key, owner); }
    @Override public CompletionStage<Boolean> releaseProductIdentifier(IdentifierUniquenessKey key, ProductId owner) { return release(productClaims, key, owner); }
    @Override public CompletionStage<Boolean> claimSkuIdentifier(IdentifierUniquenessKey key, SkuId owner) { return claim(skuClaims, key, owner); }
    @Override public CompletionStage<Boolean> releaseSkuIdentifier(IdentifierUniquenessKey key, SkuId owner) { return release(skuClaims, key, owner); }
    @Override public CompletionStage<Boolean> claimProductCode(TenantScopedCodeKey key, ProductId owner) { return claim(productCodeClaims, key, owner); }
    @Override public CompletionStage<Boolean> releaseProductCode(TenantScopedCodeKey key, ProductId owner) { return release(productCodeClaims, key, owner); }
    @Override public CompletionStage<Boolean> claimSkuCode(TenantScopedCodeKey key, SkuId owner) { return claim(skuCodeClaims, key, owner); }
    @Override public CompletionStage<Boolean> releaseSkuCode(TenantScopedCodeKey key, SkuId owner) { return release(skuCodeClaims, key, owner); }

    private static <K, V> CompletionStage<Boolean> claim(ConcurrentMap<K, V> map, K key, V owner) {
        Objects.requireNonNull(key, "key cannot be null");
        Objects.requireNonNull(owner, "owner cannot be null");
        V existing = map.putIfAbsent(key, owner);
        return completed(existing == null || existing.equals(owner));
    }
    private static <K, V> CompletionStage<Boolean> release(ConcurrentMap<K, V> map, K key, V owner) {
        Objects.requireNonNull(key, "key cannot be null");
        Objects.requireNonNull(owner, "owner cannot be null");
        return completed(map.remove(key, owner));
    }
    private static IdentifierUniquenessKey require(IdentifierUniquenessKey key) {
        return Objects.requireNonNull(key, "identifier key cannot be null");
    }
    private static <T> CompletionStage<T> completed(T value) { return CompletableFuture.completedFuture(value); }
}
