package tech.kayys.numou.product.domain.capability;

import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Stable, namespaced identity for a product capability.
 *
 * <p>Examples include {@code core.perishable}, {@code core.serializable},
 * {@code core.measurable}, and {@code software.licensable}. The identifier
 * does not define capability configuration or execution behavior.</p>
 */
public record ProductCapabilityId(String namespace, String name) {

    private static final Pattern TOKEN = Pattern.compile("[a-z][a-z0-9-]{0,62}");

    public ProductCapabilityId {
        namespace = normalize(namespace, "namespace");
        name = normalize(name, "name");
    }

    public static ProductCapabilityId of(String namespace, String name) {
        return new ProductCapabilityId(namespace, name);
    }

    public String value() {
        return namespace + "." + name;
    }

    private static String normalize(String value, String field) {
        Objects.requireNonNull(value, "Capability " + field + " cannot be null");
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        if (!TOKEN.matcher(normalized).matches()) {
            throw new IllegalArgumentException(
                    "Capability " + field + " must match " + TOKEN.pattern()
            );
        }
        return normalized;
    }
}
