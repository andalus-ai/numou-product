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

public final class RemoveProductIdentifierTransactionalHandler
        implements CommandHandler<RemoveProductIdentifierCommand, Result<ProductId>> {
    private static final ApplicationError NOT_FOUND =
            ApplicationError.of("PRODUCT_NOT_FOUND", "Product does not exist");
    private static final ApplicationError INVALID =
            ApplicationError.of("BUSINESS_RULE_VIOLATION", "Identifier is invalid or not attached");
    private static final ApplicationError CLAIM_MISSING =
            ApplicationError.of("IDENTIFIER_CLAIM_NOT_FOUND", "Identifier claim is not owned by this Product");
    private final ProductExecutionContextProvider contexts;
    private final ProductWriteUnitOfWork unitOfWork;

    public RemoveProductIdentifierTransactionalHandler(
            ProductExecutionContextProvider contexts, ProductWriteUnitOfWork unitOfWork) {
        this.contexts = Objects.requireNonNull(contexts);
        this.unitOfWork = Objects.requireNonNull(unitOfWork);
    }

    @Override public Uni<Result<ProductId>> handle(RemoveProductIdentifierCommand command) {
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
                        try { product.removeIdentifier(identifier); }
                        catch (BusinessRuleViolation e) {
                            return CompletableFuture.completedFuture(Result.failure(INVALID));
                        }
                        return session.identifierClaims().releaseProductIdentifier(key, product.id())
                                .thenCompose(released -> {
                                    if (!released) return CompletableFuture.completedFuture(Result.failure(CLAIM_MISSING));
                                    return session.products().save(product).thenCompose(saved ->
                                            session.appendToOutbox(saved.pullDomainEvents())
                                                    .thenApply(ignored -> Result.success(saved.id())));
                                });
                    });
                })));
    }
}
