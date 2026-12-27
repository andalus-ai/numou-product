package tech.kayys.numou.product.application.capability;

import tech.kayys.numou.product.spi.capability.CapabilityDefinitionRegistry;
import java.util.Objects;

/** Validates assignments against an explicitly pinned capability definition. */
public final class CapabilityAssignmentValidator {
    private final CapabilityDefinitionRegistry definitions;

    public CapabilityAssignmentValidator(CapabilityDefinitionRegistry definitions) {
        this.definitions = Objects.requireNonNull(definitions, "Capability definition registry cannot be null");
    }

    public CapabilityAssignment validate(CapabilityAssignment assignment) {
        Objects.requireNonNull(assignment, "Assignment cannot be null");
        var definition = definitions.find(assignment.capabilityId(), assignment.version())
                .orElseThrow(() -> new CapabilityAssignmentValidationException(
                        CapabilityAssignmentValidationException.Reason.DEFINITION_NOT_FOUND,
                        "No definition is registered for capability " + assignment.capabilityId().value()
                                + " version " + assignment.version()));
        if (!definition.supports(assignment.scope())) {
            throw new CapabilityAssignmentValidationException(
                    CapabilityAssignmentValidationException.Reason.SCOPE_NOT_SUPPORTED,
                    "Capability " + assignment.capabilityId().value() + " version "
                            + assignment.version() + " does not support scope " + assignment.scope());
        }
        return assignment;
    }
}
