package tech.kayys.numou.product.application.command;

import io.smallrye.mutiny.Uni;
import tech.kayys.numou.foundation.application.command.CommandHandler;
import tech.kayys.numou.foundation.application.result.ApplicationError;
import tech.kayys.numou.foundation.application.result.Result;
import tech.kayys.numou.product.domain.sku.Sku;
import tech.kayys.numou.product.domain.sku.SkuId;
import tech.kayys.numou.product.domain.product.ProductStatus;
import tech.kayys.numou.product.domain.variant.VariantStatus;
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
 * <p>Optional variants are resolved through the same tenant-bound write
 * session and must belong to the Product named by the command.</p>
 */
public final class CreateSkuTransactionalHandler
        implements CommandHandler<CreateSkuCommand, Result<SkuId>> {

    private static final ApplicationError PRODUCT_NOT_FOUND =
            ApplicationError.of("PRODUCT_NOT_FOUND", "Product does not exist");
    private static final ApplicationError VARIANT_NOT_FOUND =
            ApplicationError.of("PRODUCT_VARIANT_NOT_FOUND", "Variant does not exist for this product");
    private static final ApplicationError PRODUCT_NOT_AVAILABLE =
            ApplicationError.of("PRODUCT_NOT_AVAILABLE",
                    "A discontinued or archived Product cannot receive new SKUs");
    private static final ApplicationError VARIANT_NOT_AVAILABLE =
            ApplicationError.of("PRODUCT_VARIANT_NOT_AVAILABLE",
                    "A discontinued or archived Product Variant cannot receive new SKUs");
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
            if (product.get().status() == ProductStatus.DISCONTINUED
                    || product.get().status() == ProductStatus.ARCHIVED) {
                return CompletableFuture.completedFuture(Result.failure(PRODUCT_NOT_AVAILABLE));
            }

            CompletionStage<Boolean> variantValid;
            if (command.variantId() == null) {
                variantValid = CompletableFuture.completedFuture(true);
            } else {
                variantValid = session.variants().findById(command.variantId())
                        .thenApply(found -> found.isPresent()
                                && found.get().productId().equals(command.productId())
                                && found.get().status() != VariantStatus.DISCONTINUED
                                && found.get().status() != VariantStatus.ARCHIVED);
            }
            return variantValid.thenCompose(valid -> {
                if (!valid) {
                    return session.variants().findById(command.variantId())
                            .thenApply(found -> found.isPresent()
                                    && found.get().productId().equals(command.productId())
                                    ? Result.failure(VARIANT_NOT_AVAILABLE)
                                    : Result.failure(VARIANT_NOT_FOUND));
                }
                Sku sku = Sku.create(
                        SkuId.generate(),
                        command.productId(),
                        command.variantId(),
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
        });
    }
}
