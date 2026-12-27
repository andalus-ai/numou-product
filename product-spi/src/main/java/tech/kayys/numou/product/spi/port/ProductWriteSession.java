package tech.kayys.numou.product.spi.port;

import tech.kayys.numou.foundation.domain.event.DomainEvent;
import java.util.List;
import java.util.concurrent.CompletionStage;

/** Transaction-bound Product write capabilities. */
public interface ProductWriteSession {
    ProductRepository products();
    SkuRepository skus();
    ProductVariantRepository variants();
    IdentifierUniquenessRepository identifierClaims();

    /** Callbacks are scoped to this write transaction and must not be retained. */
    ProductTransactionSynchronization synchronization();

    /** Appends events to the transactional outbox; does not publish them. */
    CompletionStage<Void> appendToOutbox(List<DomainEvent> events);
}
