package tech.kayys.numou.product.spi.capability;

import tech.kayys.numou.product.domain.capability.CapabilityScope;
import tech.kayys.numou.product.domain.capability.ProductCapabilityId;

import java.net.URI;
import java.util.Objects;
import java.util.Set;

/**
 * Versioned metadata describing a capability contract.
 *
 * <p>The optional schema URI points to an externally governed, immutable
 * configuration schema. The product foundation does not prescribe a schema
 * language or embed arbitrary configuration in its domain model.</p>
 */
public record CapabilityDefinition(
        ProductCapabilityId id,
        CapabilityVersion version,
        String description,
        Set<CapabilityScope> supportedScopes,
        URI configurationSchema
) {
    public CapabilityDefinition {
        Objects.requireNonNull(id, "Capability id cannot be null");
        Objects.requireNonNull(version, "Capability version cannot be null");
        description = Objects.requireNonNull(description, "Description cannot be null").trim();
        if (description.isEmpty()) {
            throw new IllegalArgumentException("Capability description cannot be blank");
        }
        Objects.requireNonNull(supportedScopes, "Supported scopes cannot be null");
        supportedScopes = Set.copyOf(supportedScopes);
        if (supportedScopes.isEmpty()) {
            throw new IllegalArgumentException("At least one capability scope is required");
        }
        if (configurationSchema != null && !configurationSchema.isAbsolute()) {
            throw new IllegalArgumentException("Configuration schema URI must be absolute");
        }
    }

    public boolean supports(CapabilityScope scope) {
        return supportedScopes.contains(Objects.requireNonNull(scope, "Scope cannot be null"));
    }
}
