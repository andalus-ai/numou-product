package tech.kayys.numou.product.application.command;

import io.smallrye.mutiny.Uni;
import tech.kayys.numou.foundation.application.command.CommandHandler;
import tech.kayys.numou.foundation.application.result.ApplicationError;
import tech.kayys.numou.foundation.application.result.Result;
import tech.kayys.numou.product.domain.variant.ProductVariant;
import tech.kayys.numou.product.domain.product.ProductStatus;
import tech.kayys.numou.product.domain.variant.ProductVariantId;
import tech.kayys.numou.product.spi.port.ProductExecutionContextProvider;
import tech.kayys.numou.product.spi.port.ProductWriteSession;
import tech.kayys.numou.product.spi.port.ProductWriteUnitOfWork;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import tech.kayys.numou.product.spi.exception.ProductVariantCodeAlreadyExistsException;

public final class CreateVariantTransactionalHandler
        implements CommandHandler<CreateVariantCommand, Result<ProductVariantId>> {
    private static final ApplicationError PRODUCT_NOT_FOUND =
            ApplicationError.of("PRODUCT_NOT_FOUND", "Product does not exist");
    private static final ApplicationError PRODUCT_NOT_AVAILABLE =
            ApplicationError.of("PRODUCT_NOT_AVAILABLE",
                    "A discontinued or archived Product cannot receive new variants");
    private static final ApplicationError CODE_EXISTS =
            ApplicationError.of("PRODUCT_VARIANT_CODE_ALREADY_EXISTS",
                    "A variant with this code already exists for the Product");

    private final ProductExecutionContextProvider contexts;
    private final ProductWriteUnitOfWork unitOfWork;

    public CreateVariantTransactionalHandler(
            ProductExecutionContextProvider contexts, ProductWriteUnitOfWork unitOfWork) {
        this.contexts = Objects.requireNonNull(contexts);
        this.unitOfWork = Objects.requireNonNull(unitOfWork);
    }

    @Override
    public Uni<Result<ProductVariantId>> handle(CreateVariantCommand command) {
        Objects.requireNonNull(command);
        return Uni.createFrom().completionStage(contexts.current().thenCompose(context ->
                unitOfWork.execute(context, session -> create(session, command))
                        .exceptionally(failure -> {
                            Throwable cause = failure;
                            while (cause instanceof CompletionException && cause.getCause() != null) {
                                cause = cause.getCause();
                            }
                            if (cause instanceof ProductVariantCodeAlreadyExistsException) {
                                return Result.failure(CODE_EXISTS);
                            }
                            throw new CompletionException(cause);
                        })));
    }

    private java.util.concurrent.CompletionStage<Result<ProductVariantId>> create(
            ProductWriteSession session, CreateVariantCommand command) {
        return session.products().findById(command.productId()).thenCompose(product -> {
            if (product.isEmpty()) {
                return CompletableFuture.completedFuture(Result.failure(PRODUCT_NOT_FOUND));
            }
            if (product.get().status() == ProductStatus.DISCONTINUED
                    || product.get().status() == ProductStatus.ARCHIVED) {
                return CompletableFuture.completedFuture(Result.failure(PRODUCT_NOT_AVAILABLE));
            }
            return session.variants().findByProductId(command.productId()).thenCompose(existing -> {
                boolean duplicate = existing.stream()
                        .anyMatch(v -> v.code().equalsIgnoreCase(command.code().trim()));
                if (duplicate) {
                    return CompletableFuture.completedFuture(Result.failure(CODE_EXISTS));
                }
                ProductVariant variant = ProductVariant.create(
                        ProductVariantId.generate(), command.productId(), command.code(), command.name());
                return session.variants().save(variant).thenCompose(saved ->
                        session.appendToOutbox(saved.pullDomainEvents())
                                .thenApply(ignored -> Result.success(saved.id())));
            });
        });
    }
}
