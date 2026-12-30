package tech.kayys.numou.product.application.command;

import io.smallrye.mutiny.Uni;
import tech.kayys.numou.foundation.application.result.ApplicationError;
import tech.kayys.numou.foundation.application.result.Result;
import tech.kayys.numou.product.domain.variant.ProductVariant;
import tech.kayys.numou.product.domain.variant.ProductVariantId;
import tech.kayys.numou.product.spi.exception.ProductVariantConcurrentModificationException;
import tech.kayys.numou.product.spi.exception.ProductVariantCodeAlreadyExistsException;
import tech.kayys.numou.product.spi.port.ProductExecutionContextProvider;
import tech.kayys.numou.product.spi.port.ProductWriteUnitOfWork;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Consumer;

/** Shared transaction/outbox boundary for Product Variant mutations. */
final class TransactionalVariantMutation {
    private static final ApplicationError NOT_FOUND =
            ApplicationError.of("PRODUCT_VARIANT_NOT_FOUND", "Product variant does not exist");
    private static final ApplicationError INVALID_STATE =
            ApplicationError.of("PRODUCT_VARIANT_INVALID_STATE", "Product variant transition is invalid");
    private static final ApplicationError CONCURRENT_MODIFICATION =
            ApplicationError.of("PRODUCT_VARIANT_CONCURRENT_MODIFICATION",
                    "Product variant changed during this operation; reload and retry");
    private static final ApplicationError CODE_ALREADY_EXISTS =
            ApplicationError.of("PRODUCT_VARIANT_CODE_ALREADY_EXISTS",
                    "A variant with this code already exists for the Product");

    private TransactionalVariantMutation() { }

    static Uni<Result<ProductVariantId>> execute(
            ProductVariantId id,
            ProductExecutionContextProvider contexts,
            ProductWriteUnitOfWork unitOfWork,
            Consumer<ProductVariant> mutation) {
        Objects.requireNonNull(id, "variantId cannot be null");
        return Uni.createFrom().completionStage(contexts.current().thenCompose(context ->
                unitOfWork.execute(context, session -> session.variants().findById(id)
                        .thenCompose(found -> {
                            if (found.isEmpty()) {
                                return CompletableFuture.completedFuture(Result.failure(NOT_FOUND));
                            }
                            ProductVariant variant = found.get();
                            try {
                                mutation.accept(variant);
                            } catch (RuntimeException invalid) {
                                return CompletableFuture.completedFuture(Result.failure(INVALID_STATE));
                            }
                            return session.variants().save(variant).thenCompose(saved ->
                                    TransactionalDomainEvents.append(session, saved)
                                            .thenApply(ignored -> Result.success(saved.id())));
                        })).exceptionally(failure -> {
                            Throwable cause = failure;
                            while (cause instanceof CompletionException && cause.getCause() != null) {
                                cause = cause.getCause();
                            }
                            if (cause instanceof ProductVariantConcurrentModificationException) {
                                return Result.failure(CONCURRENT_MODIFICATION);
                            }
                            if (cause instanceof ProductVariantCodeAlreadyExistsException) {
                                return Result.failure(CODE_ALREADY_EXISTS);
                            }
                            throw new CompletionException(cause);
                        })));
    }
}
