package tech.kayys.numou.product.application.command;

import tech.kayys.numou.foundation.application.command.Command;
import tech.kayys.numou.product.domain.variant.ProductVariantId;

import java.util.Objects;

/** Adds or replaces one intrinsic Product Variant attribute. */
public record ChangeVariantAttributeCommand(ProductVariantId variantId, String code, String value)
        implements Command {
    public ChangeVariantAttributeCommand {
        Objects.requireNonNull(variantId, "variantId cannot be null");
        Objects.requireNonNull(code, "code cannot be null");
        Objects.requireNonNull(value, "value cannot be null");
    }
}
