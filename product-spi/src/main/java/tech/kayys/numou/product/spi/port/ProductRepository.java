package tech.kayys.numou.product.spi.port;

import tech.kayys.numou.foundation.domain.repository.Repository;
import tech.kayys.numou.product.domain.product.Product;
import tech.kayys.numou.product.domain.product.ProductId;

import java.util.Optional;
import java.util.concurrent.CompletionStage;

/**
 * Persistence port for Products.
 *
 * <p>{@link #existsByCode(String)} is a preflight/read convenience only. It
 * must never be treated as a concurrency-safe uniqueness guarantee. Product
 * code ownership is tenant-scoped and must be claimed atomically through
 * {@link IdentifierUniquenessRepository#claimProductCode(TenantScopedCodeKey, ProductId)}
 * in the same transaction as the Product write. The tenant key must come from
 * trusted platform context, not from a request-body field.</p>
 */
public interface ProductRepository extends Repository<Product, ProductId> {

    CompletionStage<Optional<Product>> findByCode(String code);

    /**
     * Preflight lookup only; a false result does not reserve the code.
     */
    CompletionStage<Boolean> existsByCode(String code);
}
