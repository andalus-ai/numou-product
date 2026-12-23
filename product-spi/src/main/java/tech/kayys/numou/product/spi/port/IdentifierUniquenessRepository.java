package tech.kayys.numou.product.spi.port;

import java.util.concurrent.CompletionStage;

/**
 * Preflight lookup port for external Product and SKU identifier uniqueness.
 * These reads improve validation feedback but are not a concurrency guard.
 * Durable adapters must also enforce the documented key dimensions with
 * database unique constraints or an equivalent atomic write/claim operation.
 * Tenant and issuer context must be resolved by the trusted platform boundary.
 */
public interface IdentifierUniquenessRepository {
    CompletionStage<Boolean> existsProductIdentifier(IdentifierUniquenessKey key);
    CompletionStage<Boolean> existsSkuIdentifier(IdentifierUniquenessKey key);
}
