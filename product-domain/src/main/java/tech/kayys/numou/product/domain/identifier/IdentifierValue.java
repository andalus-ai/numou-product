package tech.kayys.numou.product.domain.identifier;

import java.util.Objects;

/** Validated identifier preserving submitted form and canonical comparison value. */
public record IdentifierValue(IdentifierScheme scheme, String submittedValue, String normalizedValue) {
    public IdentifierValue {
        Objects.requireNonNull(scheme, "Identifier scheme cannot be null");
        if (submittedValue == null || submittedValue.isBlank()) throw new IllegalArgumentException("Identifier value cannot be blank");
        if (!scheme.normalize(submittedValue).equals(normalizedValue))
            throw new IllegalArgumentException("Normalized value does not match scheme normalization");
        scheme.validate(submittedValue);
    }

    public static IdentifierValue of(IdentifierScheme scheme, String submittedValue) {
        Objects.requireNonNull(scheme, "Identifier scheme cannot be null");
        return new IdentifierValue(scheme, submittedValue, scheme.normalize(submittedValue));
    }
}
