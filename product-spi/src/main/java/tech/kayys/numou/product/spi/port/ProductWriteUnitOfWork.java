package tech.kayys.numou.product.spi.port;

import java.util.concurrent.CompletionStage;
import java.util.function.Function;

/**
 * Executes a Product write operation as one atomic unit.
 *
 * <p>The implementation must bind all {@link ProductWriteSession} operations
 * to one transaction. A successful returned stage commits. A failed stage,
 * synchronous exception, or failed outbox append rolls back aggregate writes,
 * identifier claims/releases, and outbox records together. The implementation
 * must not report success until commit has completed.</p>
 *
 * <p>The supplied execution context must have been resolved by a trusted
 * {@link ProductExecutionContextProvider}. Durable adapters must enforce
 * tenant scoping at the persistence boundary and use database constraints as
 * the final uniqueness guard.</p>
 */
@FunctionalInterface
public interface ProductWriteUnitOfWork {

    <T> CompletionStage<T> execute(
            ProductExecutionContext context,
            Function<ProductWriteSession, CompletionStage<T>> work
    );
}
