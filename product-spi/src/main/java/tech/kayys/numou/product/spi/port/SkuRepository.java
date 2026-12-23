package tech.kayys.numou.product.spi.port;

import tech.kayys.numou.foundation.domain.repository.Repository;
import tech.kayys.numou.product.domain.product.ProductId;
import tech.kayys.numou.product.domain.sku.Sku;
import tech.kayys.numou.product.domain.sku.SkuId;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletionStage;

/**
 * Persistence port for stock keeping units.
 *
 * <p>{@link #existsByCode(String)} is a preflight/read convenience only. It
 * must never be treated as a concurrency-safe uniqueness guarantee. SKU code
 * ownership is tenant-scoped and must be claimed atomically through
 * {@link IdentifierUniquenessRepository#claimSkuCode(TenantScopedCodeKey, SkuId)}
 * in the same transaction as the SKU write. The tenant key must come from
 * trusted platform context, not from a request-body field.</p>
 */
public interface SkuRepository extends Repository<Sku, SkuId> {

    CompletionStage<Optional<Sku>> findByCode(String code);

    /**
     * Preflight lookup only; a false result does not reserve the code.
     */
    CompletionStage<Boolean> existsByCode(String code);

    CompletionStage<List<Sku>> findByProductId(ProductId productId);
}
