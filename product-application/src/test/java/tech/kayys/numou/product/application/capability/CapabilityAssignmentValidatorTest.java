package tech.kayys.numou.product.application.capability;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.product.domain.capability.CapabilityScope;
import tech.kayys.numou.product.domain.capability.ProductCapabilityId;
import tech.kayys.numou.product.spi.capability.CapabilityDefinition;
import tech.kayys.numou.product.spi.capability.CapabilityDefinitionRegistry;
import tech.kayys.numou.product.spi.capability.CapabilityVersion;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class CapabilityAssignmentValidatorTest {
    private static final ProductCapabilityId ID = ProductCapabilityId.of("core", "perishable");
    private static final CapabilityVersion VERSION = new CapabilityVersion(1, 0, 0);

    @Test void acceptsExactVersionWhenScopeIsSupported() {
        var assignment = assignment(CapabilityScope.SKU);
        var validator = new CapabilityAssignmentValidator(registry(
                new CapabilityDefinition(ID, VERSION, "Perishability", Set.of(CapabilityScope.SKU), null)));
        assertSame(assignment, validator.validate(assignment));
    }

    @Test void rejectsUnknownExactVersionInsteadOfSelectingLatest() {
        var validator = new CapabilityAssignmentValidator(registry());
        var error = assertThrows(CapabilityAssignmentValidationException.class,
                () -> validator.validate(assignment(CapabilityScope.PRODUCT)));
        assertEquals(CapabilityAssignmentValidationException.Reason.DEFINITION_NOT_FOUND, error.reason());
    }

    @Test void rejectsUnsupportedScope() {
        var validator = new CapabilityAssignmentValidator(registry(
                new CapabilityDefinition(ID, VERSION, "Perishability", Set.of(CapabilityScope.SKU), null)));
        var error = assertThrows(CapabilityAssignmentValidationException.class,
                () -> validator.validate(assignment(CapabilityScope.PRODUCT)));
        assertEquals(CapabilityAssignmentValidationException.Reason.SCOPE_NOT_SUPPORTED, error.reason());
    }

    @Test void assignmentKeyPreventsParallelVersionsAtSameTargetAndScope() {
        var first = assignment(CapabilityScope.SKU);
        var second = new CapabilityAssignment("sku:123", ID, new CapabilityVersion(2, 0, 0), CapabilityScope.SKU);
        assertEquals(first.key(), second.key());
    }

    @Test void assignmentRequiresStableTargetReference() {
        assertThrows(IllegalArgumentException.class,
                () -> new CapabilityAssignment(" ", ID, VERSION, CapabilityScope.PRODUCT));
    }

    private static CapabilityAssignment assignment(CapabilityScope scope) {
        return new CapabilityAssignment("sku:123", ID, VERSION, scope);
    }

    private static CapabilityDefinitionRegistry registry(CapabilityDefinition... definitions) {
        List<CapabilityDefinition> registered = List.of(definitions);
        return new CapabilityDefinitionRegistry() {
            @Override public Optional<CapabilityDefinition> find(ProductCapabilityId id, CapabilityVersion version) {
                return registered.stream().filter(d -> d.id().equals(id))
                        .filter(d -> d.version().equals(version)).findFirst();
            }
            @Override public List<CapabilityDefinition> findAll(ProductCapabilityId id) {
                return registered.stream().filter(d -> d.id().equals(id)).toList();
            }
            @Override public void register(CapabilityDefinition definition) {
                throw new UnsupportedOperationException("Test registry is read-only");
            }
        };
    }
}
