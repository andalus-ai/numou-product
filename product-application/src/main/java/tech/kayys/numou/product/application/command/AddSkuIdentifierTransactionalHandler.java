package tech.kayys.numou.product.application.command;

import io.smallrye.mutiny.Uni;
import tech.kayys.numou.foundation.application.command.CommandHandler;
import tech.kayys.numou.foundation.application.result.ApplicationError;
import tech.kayys.numou.foundation.application.result.Result;
import tech.kayys.numou.foundation.domain.exception.BusinessRuleViolation;
import tech.kayys.numou.product.domain.sku.SkuId;
import tech.kayys.numou.product.spi.port.*;

import java.util.Objects;
import java.util.concurrent.CompletableFuture;

public final class AddSkuIdentifierTransactionalHandler
        implements CommandHandler<AddSkuIdentifierCommand, Result<SkuId>> {
    private static final ApplicationError NOT_FOUND =
            ApplicationError.of("SKU_NOT_FOUND", "SKU does not exist");
    private static final ApplicationError INVALID =
            ApplicationError.of("BUSINESS_RULE_VIOLATION", "Identifier is invalid or already exists");
    private final ProductExecutionContextProvider contexts;
    private final ProductWriteUnitOfWork unitOfWork;

    public AddSkuIdentifierTransactionalHandler(
            ProductExecutionContextProvider contexts, ProductWriteUnitOfWork unitOfWork) {
        this.contexts = Objects.requireNonNull(contexts);
        this.unitOfWork = Objects.requireNonNull(unitOfWork);
    }

    @Override public Uni<Result<SkuId>> handle(AddSkuIdentifierCommand command) {
        Objects.requireNonNull(command);
        return Uni.createFrom().completionStage(contexts.current().thenCompose(
                context -> unitOfWork.execute(context, session -> {
                    final tech.kayys.numou.product.domain.sku.SkuIdentifier identifier;
                    try { identifier = TransactionalIdentifierSupport.normalize(command.identifier()); }
                    catch (BusinessRuleViolation | IllegalArgumentException e) {
                        return CompletableFuture.completedFuture(Result.failure(INVALID));
                    }
                    var key = TransactionalIdentifierSupport.key(identifier, context);
                    return session.skus().findById(command.skuId()).thenCompose(found -> {
                        if (found.isEmpty()) return CompletableFuture.completedFuture(Result.failure(NOT_FOUND));
                        var sku = found.get();
                        try { sku.addIdentifier(identifier); }
                        catch (BusinessRuleViolation e) {
                            return CompletableFuture.completedFuture(Result.failure(INVALID));
                        }
                        return session.identifierClaims().claimSkuIdentifier(key, sku.id())
                                .thenCompose(claimed -> {
                                    if (!claimed) return CompletableFuture.completedFuture(Result.failure(INVALID));
                                    return session.skus().save(sku).thenCompose(saved ->
                                            session.appendToOutbox(saved.pullDomainEvents())
                                                    .thenApply(ignored -> Result.success(saved.id())));
                                });
                    });
                })));
    }
}
