package tech.kayys.numou.product.spi.port;

import tech.kayys.numou.foundation.domain.event.DomainEvent;

import java.util.List;
import java.util.concurrent.CompletionStage;

/**
 * Transaction-bound Product write capabilities.
 *
 * <p>Every returned repository and the uniqueness port must participate in the
 * same physical transaction represented by the enclosing
 * {@link ProductWriteUnitOfWork}. Implementations must reject use after the
 * transaction completes. Outbox append is durable but does not publish events
 * to external consumers.</p>
 */
public interface ProductWriteSession {

    ProductRepository products();

    SkuRepository skus();

    ProductVariantRepository variants();

    IdentifierUniquenessRepository identifierClaims();

    /**
     * Appends events to the transactional outbox. The append must commit or
     * roll back with aggregate writes and identifier claims.
     */
    CompletionStage<Void> appendToOutbox(List<DomainEvent> events);
}
