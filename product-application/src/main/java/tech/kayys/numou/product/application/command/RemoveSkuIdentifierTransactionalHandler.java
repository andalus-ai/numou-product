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

public final class RemoveSkuIdentifierTransactionalHandler
        implements CommandHandler<RemoveSkuIdentifierCommand, Result<SkuId>> {
    private static final ApplicationError NOT_FOUND =
            ApplicationError.of("SKU_NOT_FOUND", "SKU does not exist");
    private static final ApplicationError INVALID =
            ApplicationError.of("BUSINESS_RULE_VIOLATION", "Identifier is invalid or not attached");
    private static final ApplicationError CLAIM_MISSING =
            ApplicationError.of("IDENTIFIER_CLAIM_NOT_FOUND", "Identifier claim is not owned by this SKU");
    private final ProductExecutionContextProvider contexts;
    private final ProductWriteUnitOfWork unitOfWork;

    public RemoveSkuIdentifierTransactionalHandler(
            ProductExecutionContextProvider contexts, ProductWriteUnitOfWork unitOfWork) {
        this.contexts = Objects.requireNonNull(contexts);
        this.unitOfWork = Objects.requireNonNull(unitOfWork);
    }

    @Override public Uni<Result<SkuId>> handle(RemoveSkuIdentifierCommand command) {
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
                        try { sku.removeIdentifier(identifier); }
                        catch (BusinessRuleViolation e) {
                            return CompletableFuture.completedFuture(Result.failure(INVALID));
                        }
                        return session.identifierClaims().releaseSkuIdentifier(key, sku.id())
                                .thenCompose(released -> {
                                    if (!released) return CompletableFuture.completedFuture(Result.failure(CLAIM_MISSING));
                                    return session.skus().save(sku).thenCompose(saved ->
                                            session.appendToOutbox(saved.pullDomainEvents())
                                                    .thenApply(ignored -> Result.success(saved.id())));
                                });
                    });
                })));
    }
}
