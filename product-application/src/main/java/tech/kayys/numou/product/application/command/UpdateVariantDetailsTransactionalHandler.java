package tech.kayys.numou.product.application.command;

import io.smallrye.mutiny.Uni;
import tech.kayys.numou.foundation.application.command.CommandHandler;
import tech.kayys.numou.foundation.application.result.Result;
import tech.kayys.numou.product.domain.variant.ProductVariantId;
import tech.kayys.numou.product.spi.port.ProductExecutionContextProvider;
import tech.kayys.numou.product.spi.port.ProductWriteUnitOfWork;

import java.util.Objects;

/** Transactionally updates a variant's canonical code and name. */
public final class UpdateVariantDetailsTransactionalHandler
        implements CommandHandler<UpdateVariantDetailsCommand, Result<ProductVariantId>> {
    private final ProductExecutionContextProvider contexts;
    private final ProductWriteUnitOfWork unitOfWork;

    public UpdateVariantDetailsTransactionalHandler(
            ProductExecutionContextProvider contexts, ProductWriteUnitOfWork unitOfWork) {
        this.contexts = Objects.requireNonNull(contexts);
        this.unitOfWork = Objects.requireNonNull(unitOfWork);
    }

    @Override
    public Uni<Result<ProductVariantId>> handle(UpdateVariantDetailsCommand command) {
        Objects.requireNonNull(command);
        return TransactionalVariantMutation.execute(
                command.variantId(), contexts, unitOfWork,
                variant -> variant.changeDetails(command.code(), command.name()));
    }
}
