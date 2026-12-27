package tech.kayys.numou.product.application.command;

import tech.kayys.numou.foundation.application.command.Command;
import tech.kayys.numou.product.domain.variant.ProductVariantId;

import java.util.Objects;

/** Removes one intrinsic Product Variant attribute. */
public record RemoveVariantAttributeCommand(ProductVariantId variantId, String code)
        implements Command {
    public RemoveVariantAttributeCommand {
        Objects.requireNonNull(variantId, "variantId cannot be null");
        Objects.requireNonNull(code, "code cannot be null");
    }
}
