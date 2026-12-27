package tech.kayys.numou.product.application.command;

import io.smallrye.mutiny.Uni;
import tech.kayys.numou.foundation.application.command.CommandHandler;
import tech.kayys.numou.foundation.application.result.ApplicationError;
import tech.kayys.numou.foundation.application.result.Result;
import tech.kayys.numou.product.domain.product.Product;
import tech.kayys.numou.product.domain.product.ProductId;
import tech.kayys.numou.product.spi.port.ProductExecutionContext;
import tech.kayys.numou.product.spi.port.ProductExecutionContextProvider;
import tech.kayys.numou.product.spi.port.ProductWriteSession;
import tech.kayys.numou.product.spi.port.ProductWriteUnitOfWork;
import tech.kayys.numou.product.spi.port.TenantScopedCodeKey;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/**
 * Creates a Product using the trusted execution context and one atomic write
 * session. Aggregate persistence, code reservation and outbox append therefore
 * share the same transaction.
 *
 * <p>This handler intentionally does not publish events directly. The
 * transaction's outbox is the only event hand-off on this path.</p>
 */
public final class CreateProductTransactionalHandler
        implements CommandHandler<CreateProductCommand, Result<ProductId>> {

    private static final ApplicationError CODE_ALREADY_EXISTS =
            ApplicationError.of(
                    "PRODUCT_CODE_ALREADY_EXISTS",
                    "A product with this code already exists"
            );

    private final ProductExecutionContextProvider executionContextProvider;
    private final ProductWriteUnitOfWork unitOfWork;

    public CreateProductTransactionalHandler(
            ProductExecutionContextProvider executionContextProvider,
            ProductWriteUnitOfWork unitOfWork
    ) {
        this.executionContextProvider = Objects.requireNonNull(
                executionContextProvider, "executionContextProvider cannot be null");
        this.unitOfWork = Objects.requireNonNull(unitOfWork, "unitOfWork cannot be null");
    }

    @Override
    public Uni<Result<ProductId>> handle(CreateProductCommand command) {
        Objects.requireNonNull(command, "command cannot be null");
        CompletionStage<Result<ProductId>> result = executionContextProvider.current()
                .thenCompose(context -> execute(context, command));
        return Uni.createFrom().completionStage(result);
    }

    private CompletionStage<Result<ProductId>> execute(
            ProductExecutionContext context,
            CreateProductCommand command
    ) {
        Objects.requireNonNull(context, "execution context provider returned null");
        return unitOfWork.execute(context, session -> create(session, context, command));
    }

    private CompletionStage<Result<ProductId>> create(
            ProductWriteSession session,
            ProductExecutionContext context,
            CreateProductCommand command
    ) {
        Product product = Product.create(
                ProductId.generate(),
                command.code(),
                command.name(),
                command.description(),
                command.type()
        );

        TenantScopedCodeKey codeKey = new TenantScopedCodeKey(
                context.tenantId(), product.code());

        return session.identifierClaims()
                .claimProductCode(codeKey, product.id())
                .thenCompose(claimed -> {
                    if (!claimed) {
                        return CompletableFuture.completedFuture(
                                Result.failure(CODE_ALREADY_EXISTS));
                    }
                    return session.products().save(product)
                            .thenCompose(saved -> session.appendToOutbox(saved.pullDomainEvents())
                                    .thenApply(ignored -> Result.success(saved.id())));
                });
    }
}
