package tech.kayys.numou.product.application.command;

import tech.kayys.numou.foundation.application.command.Command;
import tech.kayys.numou.product.domain.variant.ProductVariantId;

import java.util.Objects;

/** Updates the canonical code and/or name of a Product Variant. */
public record UpdateVariantDetailsCommand(
        ProductVariantId variantId,
        String code,
        String name
) implements Command {
    public UpdateVariantDetailsCommand {
        Objects.requireNonNull(variantId, "variantId cannot be null");
        Objects.requireNonNull(code, "code cannot be null");
        Objects.requireNonNull(name, "name cannot be null");
    }
}
