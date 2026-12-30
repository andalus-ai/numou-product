package tech.kayys.numou.product.application.command;

import tech.kayys.numou.foundation.domain.entity.AbstractAggregateRoot;
import tech.kayys.numou.foundation.domain.event.DomainEvent;
import tech.kayys.numou.product.spi.port.ProductWriteSession;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletionStage;

/**
 * Appends a stable aggregate-event snapshot to the transactional outbox and
 * acknowledges exactly that snapshot only after the enclosing transaction commits.
 */
final class TransactionalDomainEvents {
    private TransactionalDomainEvents() { }

    static CompletionStage<Void> append(
            ProductWriteSession session,
            AbstractAggregateRoot<?> aggregate) {
        Objects.requireNonNull(session, "session cannot be null");
        Objects.requireNonNull(aggregate, "aggregate cannot be null");

        List<DomainEvent> snapshot = aggregate.pendingDomainEvents();
        if (snapshot.isEmpty()) {
            return java.util.concurrent.CompletableFuture.completedFuture(null);
        }

        return session.appendToOutbox(snapshot).thenRun(() ->
                session.synchronization().afterCommit(
                        () -> aggregate.acknowledgeDomainEvents(snapshot)));
    }
}
