package tech.kayys.numou.product.adapter.postgres;

import tech.kayys.numou.foundation.domain.event.DomainEvent;
import tech.kayys.numou.product.spi.port.IdentifierUniquenessRepository;
import tech.kayys.numou.product.spi.port.ProductRepository;
import tech.kayys.numou.product.spi.port.ProductTransactionSynchronization;
import tech.kayys.numou.product.spi.port.ProductVariantRepository;
import tech.kayys.numou.product.spi.port.ProductWriteSession;
import tech.kayys.numou.product.spi.port.SkuRepository;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/** One transaction-scoped composition of all PostgreSQL Product write ports. */
public final class PostgresProductWriteSession implements ProductWriteSession {
    private final ProductRepository products;
    private final SkuRepository skus;
    private final ProductVariantRepository variants;
    private final IdentifierUniquenessRepository identifierClaims;
    private final PostgresProductOutboxAppender outbox;
    private final ProductTransactionSynchronization synchronization;

    PostgresProductWriteSession(ProductRepository products, SkuRepository skus,
            ProductVariantRepository variants, IdentifierUniquenessRepository identifierClaims,
            PostgresProductOutboxAppender outbox,
            ProductTransactionSynchronization synchronization) {
        this.products = Objects.requireNonNull(products, "products cannot be null");
        this.skus = Objects.requireNonNull(skus, "skus cannot be null");
        this.variants = Objects.requireNonNull(variants, "variants cannot be null");
        this.identifierClaims = Objects.requireNonNull(identifierClaims, "identifierClaims cannot be null");
        this.outbox = Objects.requireNonNull(outbox, "outbox cannot be null");
        this.synchronization = Objects.requireNonNull(synchronization, "synchronization cannot be null");
    }
    @Override public ProductRepository products() { return products; }
    @Override public SkuRepository skus() { return skus; }
    @Override public ProductVariantRepository variants() { return variants; }
    @Override public IdentifierUniquenessRepository identifierClaims() { return identifierClaims; }
    @Override public ProductTransactionSynchronization synchronization() { return synchronization; }

    @Override public CompletionStage<Void> appendToOutbox(List<DomainEvent> events) {
        try {
            outbox.append(List.copyOf(Objects.requireNonNull(events, "events cannot be null")));
            return CompletableFuture.completedFuture(null);
        } catch (SQLException | RuntimeException failure) {
            return CompletableFuture.failedFuture(failure);
        }
    }
}
