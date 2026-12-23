package tech.kayys.numou.product.spi.port;

import java.util.concurrent.CompletionStage;

/**
 * Atomic uniqueness boundary for external Product and SKU identifiers.
 * Implementations must back these checks with database uniqueness constraints
 * or an equivalent atomic claim operation. A separate exists-check and save
 * are not sufficient protection against concurrent requests. Tenant and
 * issuer context must be resolved by the trusted platform boundary.
 */
public interface IdentifierUniquenessRepository {
    CompletionStage<Boolean> existsProductIdentifier(IdentifierUniquenessKey key);
    CompletionStage<Boolean> existsSkuIdentifier(IdentifierUniquenessKey key);
}
