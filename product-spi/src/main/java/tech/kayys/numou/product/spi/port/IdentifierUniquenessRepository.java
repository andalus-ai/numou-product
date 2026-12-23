package tech.kayys.numou.product.spi.port;

import tech.kayys.numou.product.domain.product.ProductId;
import tech.kayys.numou.product.domain.sku.SkuId;
import java.util.concurrent.CompletionStage;

/**
 * Atomic uniqueness boundary for external identifiers and tenant-scoped codes.
 * Claims are linearizable: only one distinct owner may acquire a key; repeat
 * claims by the same owner are idempotent. Release is owner-checked. Durable
 * adapters must use unique constraints plus transactional insert/delete (or
 * an equivalent atomic claim store). Tenant/issuer context is trusted platform
 * context, never an untrusted request-body field.
 */
public interface IdentifierUniquenessRepository {
    CompletionStage<Boolean> existsProductIdentifier(IdentifierUniquenessKey key);
    CompletionStage<Boolean> existsSkuIdentifier(IdentifierUniquenessKey key);
    CompletionStage<Boolean> claimProductIdentifier(IdentifierUniquenessKey key, ProductId productId);
    CompletionStage<Boolean> releaseProductIdentifier(IdentifierUniquenessKey key, ProductId productId);
    CompletionStage<Boolean> claimSkuIdentifier(IdentifierUniquenessKey key, SkuId skuId);
    CompletionStage<Boolean> releaseSkuIdentifier(IdentifierUniquenessKey key, SkuId skuId);
    CompletionStage<Boolean> claimProductCode(TenantScopedCodeKey key, ProductId productId);
    CompletionStage<Boolean> releaseProductCode(TenantScopedCodeKey key, ProductId productId);
    CompletionStage<Boolean> claimSkuCode(TenantScopedCodeKey key, SkuId skuId);
    CompletionStage<Boolean> releaseSkuCode(TenantScopedCodeKey key, SkuId skuId);
}
