package tech.kayys.numou.product.application.capability;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.product.domain.capability.CapabilityScope;
import tech.kayys.numou.product.domain.capability.ProductCapabilityId;
import tech.kayys.numou.product.spi.capability.*;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class CapabilityDefinitionLifecyclePolicyTest {
    private static final ProductCapabilityId ID = ProductCapabilityId.of("core", "perishable");
    private static final CapabilityVersion VERSION = new CapabilityVersion(1, 0, 0);
    private static final Instant T0 = Instant.parse("2026-01-01T00:00:00Z");
    private static final CapabilityDefinition DEFINITION =
            new CapabilityDefinition(ID, VERSION, "Perishability", Set.of(CapabilityScope.SKU), null);
    private static final CapabilityAssignment ASSIGNMENT =
            new CapabilityAssignment("sku:123", ID, VERSION, CapabilityScope.SKU);

    @Test void absentLifecycleMetadataPreservesLegacyActiveBehavior() {
        assertDoesNotThrow(() -> validator(Optional.empty(), DeprecatedCapabilityAssignmentPolicy.REJECT_NEW_ASSIGNMENTS).validate(ASSIGNMENT));
    }
    @Test void deprecatedDefinitionIsRejectedByDefaultPolicy() {
        var error = assertThrows(CapabilityAssignmentValidationException.class,
                () -> validator(Optional.of(lifecycle(CapabilityDefinitionStatus.DEPRECATED)),
                        DeprecatedCapabilityAssignmentPolicy.REJECT_NEW_ASSIGNMENTS).validate(ASSIGNMENT));
        assertEquals(CapabilityAssignmentValidationException.Reason.DEFINITION_NOT_ASSIGNABLE, error.reason());
    }
    @Test void deprecatedDefinitionCanBeAllowedByExplicitPolicy() {
        assertDoesNotThrow(() -> validator(Optional.of(lifecycle(CapabilityDefinitionStatus.DEPRECATED)),
                DeprecatedCapabilityAssignmentPolicy.ALLOW_NEW_ASSIGNMENTS).validate(ASSIGNMENT));
    }
    @Test void retiredDefinitionCannotReceiveNewAssignments() {
        var error = assertThrows(CapabilityAssignmentValidationException.class,
                () -> validator(Optional.of(lifecycle(CapabilityDefinitionStatus.RETIRED)),
                        DeprecatedCapabilityAssignmentPolicy.ALLOW_NEW_ASSIGNMENTS).validate(ASSIGNMENT));
        assertEquals(CapabilityAssignmentValidationException.Reason.DEFINITION_NOT_ASSIGNABLE, error.reason());
    }
    @Test void lifecycleAllowsOnlyForwardTransitions() {
        var deprecated = lifecycle(CapabilityDefinitionStatus.ACTIVE).transitionTo(CapabilityDefinitionStatus.DEPRECATED, T0.plusSeconds(1));
        assertEquals(CapabilityDefinitionStatus.DEPRECATED, deprecated.status());
        assertThrows(IllegalStateException.class, () -> deprecated.transitionTo(CapabilityDefinitionStatus.ACTIVE, T0.plusSeconds(2)));
        assertThrows(IllegalStateException.class, () -> deprecated.transitionTo(CapabilityDefinitionStatus.DEPRECATED, T0.plusSeconds(2)));
    }
    @Test void lifecycleRejectsBackdatedTransitions() {
        assertThrows(IllegalArgumentException.class,
                () -> lifecycle(CapabilityDefinitionStatus.ACTIVE).transitionTo(CapabilityDefinitionStatus.RETIRED, T0.minusSeconds(1)));
    }

    private static CapabilityDefinitionLifecycle lifecycle(CapabilityDefinitionStatus status) {
        return new CapabilityDefinitionLifecycle(ID, VERSION, status, T0);
    }
    private static CapabilityAssignmentValidator validator(Optional<CapabilityDefinitionLifecycle> lifecycle,
            DeprecatedCapabilityAssignmentPolicy policy) {
        CapabilityDefinitionRegistry definitions = new CapabilityDefinitionRegistry() {
            @Override public Optional<CapabilityDefinition> find(ProductCapabilityId id, CapabilityVersion version) {
                return id.equals(ID) && version.equals(VERSION) ? Optional.of(DEFINITION) : Optional.empty();
            }
            @Override public List<CapabilityDefinition> findAll(ProductCapabilityId id) {
                return id.equals(ID) ? List.of(DEFINITION) : List.of();
            }
            @Override public void register(CapabilityDefinition definition) { throw new UnsupportedOperationException(); }
        };
        CapabilityDefinitionLifecycleRegistry registry = (id, version) ->
                id.equals(ID) && version.equals(VERSION) ? lifecycle : Optional.empty();
        return new CapabilityAssignmentValidator(definitions, registry, policy);
    }
}
