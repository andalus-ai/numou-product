package tech.kayys.numou.product.application.command;

import io.smallrye.mutiny.Uni;
import tech.kayys.numou.foundation.application.command.CommandHandler;
import tech.kayys.numou.foundation.application.result.ApplicationError;
import tech.kayys.numou.foundation.application.result.Result;
import tech.kayys.numou.foundation.domain.exception.BusinessRuleViolation;
import tech.kayys.numou.product.domain.product.ProductId;
import tech.kayys.numou.product.spi.port.*;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

public final class AddProductIdentifierTransactionalHandler
        implements CommandHandler<AddProductIdentifierCommand, Result<ProductId>> {
    private static final ApplicationError NOT_FOUND =
            ApplicationError.of("PRODUCT_NOT_FOUND", "Product does not exist");
    private static final ApplicationError INVALID =
            ApplicationError.of("BUSINESS_RULE_VIOLATION", "Identifier is invalid or already exists");
    private final ProductExecutionContextProvider contexts;
    private final ProductWriteUnitOfWork unitOfWork;

    public AddProductIdentifierTransactionalHandler(
            ProductExecutionContextProvider contexts, ProductWriteUnitOfWork unitOfWork) {
        this.contexts = Objects.requireNonNull(contexts);
        this.unitOfWork = Objects.requireNonNull(unitOfWork);
    }

    @Override public Uni<Result<ProductId>> handle(AddProductIdentifierCommand command) {
        Objects.requireNonNull(command);
        return Uni.createFrom().completionStage(contexts.current().thenCompose(
                context -> unitOfWork.execute(context, session -> {
                    final tech.kayys.numou.product.domain.identifier.ProductIdentifier identifier;
                    try { identifier = TransactionalIdentifierSupport.normalize(command.identifier()); }
                    catch (BusinessRuleViolation | IllegalArgumentException e) {
                        return CompletableFuture.completedFuture(Result.failure(INVALID));
                    }
                    var key = TransactionalIdentifierSupport.key(identifier, context);
                    return session.products().findById(command.productId()).thenCompose(found -> {
                        if (found.isEmpty()) return CompletableFuture.completedFuture(Result.failure(NOT_FOUND));
                        var product = found.get();
                        try { product.addIdentifier(identifier); }
                        catch (BusinessRuleViolation e) {
                            return CompletableFuture.completedFuture(Result.failure(INVALID));
                        }
                        return session.identifierClaims().claimProductIdentifier(key, product.id())
                                .thenCompose(claimed -> {
                                    if (!claimed) return CompletableFuture.completedFuture(Result.failure(INVALID));
                                    return session.products().save(product).thenCompose(saved ->
                                            session.appendToOutbox(saved.pullDomainEvents())
                                                    .thenApply(ignored -> Result.success(saved.id())));
                                });
                    });
                })));
    }
}
