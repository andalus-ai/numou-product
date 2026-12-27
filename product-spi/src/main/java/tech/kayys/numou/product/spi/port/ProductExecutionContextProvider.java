package tech.kayys.numou.product.spi.port;

import java.util.concurrent.CompletionStage;

/**
 * Resolves the trusted Product execution scope from the active authenticated
 * platform context. Implementations must not read tenant or issuer identifiers
 * from command payloads or untrusted request metadata.
 */
@FunctionalInterface
public interface ProductExecutionContextProvider {

    CompletionStage<ProductExecutionContext> current();
}
