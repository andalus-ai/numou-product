package tech.kayys.numou.product.spi.port;

import java.util.List;
import java.util.concurrent.CompletionStage;

/**
 * Resolves a validated, namespace-qualified identifier to its owning Product
 * and/or SKU identities. Implementations must use the same canonical key
 * semantics as IdentifierUniquenessRepository.
 */
@FunctionalInterface
public interface IdentifierLookupRepository {
    CompletionStage<List<IdentifierOwnerReference>> findOwners(IdentifierUniquenessKey key);
}
