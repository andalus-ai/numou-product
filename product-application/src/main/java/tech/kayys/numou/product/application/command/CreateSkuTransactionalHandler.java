package tech.kayys.numou.product.application.command;

import io.smallrye.mutiny.Uni;
import tech.kayys.numou.foundation.application.command.CommandHandler;
import tech.kayys.numou.foundation.application.result.ApplicationError;
import tech.kayys.numou.foundation.application.result.Result;
import tech.kayys.numou.product.domain.sku.Sku;
import tech.kayys.numou.product.domain.sku.SkuId;
import tech.kayys.numou.product.spi.port.ProductExecutionContext;
import tech.kayys.numou.product.spi.port.ProductExecutionContextProvider;
import tech.kayys.numou.product.spi.port.ProductWriteSession;
import tech.kayys.numou.product.spi.port.ProductWriteUnitOfWork;
import tech.kayys.numou.product.spi.port.TenantScopedCodeKey;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/**
 * Creates a SKU through one trusted, tenant-scoped transaction.
 *
 * <p>Variant-bearing creation is deliberately rejected until variant
 * persistence is part of ProductWriteSession. The legacy handler remains
 * available for deployments that still use the variant repository.</p>
 */
public final class CreateSkuTransactionalHandler
        implements CommandHandler<CreateSkuCommand, Result<SkuId>> {

    private static final ApplicationError PRODUCT_NOT_FOUND =
            ApplicationError.of("PRODUCT_NOT_FOUND", "Product does not exist");
    private static final ApplicationError VARIANT_VALIDATION_UNAVAILABLE =
            ApplicationError.of(
                    "SKU_VARIANT_VALIDATION_UNAVAILABLE",
                    "Transactional SKU creation cannot validate variants yet");
    private static final ApplicationError CODE_ALREADY_EXISTS =
            ApplicationError.of(
                    "SKU_CODE_ALREADY_EXISTS",
                    "A SKU with this code already exists");

    private final ProductExecutionContextProvider executionContextProvider;
    private final ProductWriteUnitOfWork unitOfWork;

    public CreateSkuTransactionalHandler(
            ProductExecutionContextProvider executionContextProvider,
            ProductWriteUnitOfWork unitOfWork) {
        this.executionContextProvider = Objects.requireNonNull(
                executionContextProvider, "executionContextProvider cannot be null");
        this.unitOfWork = Objects.requireNonNull(unitOfWork, "unitOfWork cannot be null");
    }

    @Override
    public Uni<Result<SkuId>> handle(CreateSkuCommand command) {
        Objects.requireNonNull(command, "command cannot be null");
        CompletionStage<Result<SkuId>> result = executionContextProvider.current()
                .thenCompose(context -> execute(context, command));
        return Uni.createFrom().completionStage(result);
    }

    private CompletionStage<Result<SkuId>> execute(
            ProductExecutionContext context,
            CreateSkuCommand command) {
        Objects.requireNonNull(context, "execution context provider returned null");
        if (command.variantId() != null) {
            return CompletableFuture.completedFuture(
                    Result.failure(VARIANT_VALIDATION_UNAVAILABLE));
        }
        return unitOfWork.execute(context, session -> create(session, context, command));
    }

    private CompletionStage<Result<SkuId>> create(
            ProductWriteSession session,
            ProductExecutionContext context,
            CreateSkuCommand command) {
        return session.products().findById(command.productId()).thenCompose(product -> {
            if (product.isEmpty()) {
                return CompletableFuture.completedFuture(Result.failure(PRODUCT_NOT_FOUND));
            }

            Sku sku = Sku.create(
                    SkuId.generate(),
                    command.productId(),
                    null,
                    command.code(),
                    command.name());

            TenantScopedCodeKey codeKey =
                    new TenantScopedCodeKey(context.tenantId(), sku.code());

            return session.identifierClaims().claimSkuCode(codeKey, sku.id())
                    .thenCompose(claimed -> {
                        if (!claimed) {
                            return CompletableFuture.completedFuture(
                                    Result.failure(CODE_ALREADY_EXISTS));
                        }
                        return session.skus().save(sku)
                                .thenCompose(saved -> session.appendToOutbox(
                                                saved.pullDomainEvents())
                                        .thenApply(ignored -> Result.success(saved.id())));
                    });
        });
    }
}
