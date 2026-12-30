package tech.kayys.numou.product.application.capability;

import tech.kayys.numou.product.spi.capability.CapabilityDefinitionLifecycleRegistry;
import tech.kayys.numou.product.spi.capability.CapabilityDefinitionRegistry;
import tech.kayys.numou.product.spi.capability.CapabilityDefinitionStatus;
import java.util.Objects;
import java.util.Optional;

/** Validates assignments against an explicitly pinned definition and its lifecycle. */
public final class CapabilityAssignmentValidator {
    private final CapabilityDefinitionRegistry definitions;
    private final CapabilityDefinitionLifecycleRegistry lifecycles;
    private final DeprecatedCapabilityAssignmentPolicy deprecatedPolicy;

    /** Missing lifecycle metadata is treated as ACTIVE for backward compatibility. */
    public CapabilityAssignmentValidator(CapabilityDefinitionRegistry definitions) {
        this(definitions, (id, version) -> Optional.empty(),
                DeprecatedCapabilityAssignmentPolicy.REJECT_NEW_ASSIGNMENTS);
    }

    public CapabilityAssignmentValidator(CapabilityDefinitionRegistry definitions,
            CapabilityDefinitionLifecycleRegistry lifecycles,
            DeprecatedCapabilityAssignmentPolicy deprecatedPolicy) {
        this.definitions = Objects.requireNonNull(definitions, "Capability definition registry cannot be null");
        this.lifecycles = Objects.requireNonNull(lifecycles, "Capability lifecycle registry cannot be null");
        this.deprecatedPolicy = Objects.requireNonNull(deprecatedPolicy, "Deprecated assignment policy cannot be null");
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
        var lifecycle = lifecycles.find(assignment.capabilityId(), assignment.version());
        if (lifecycle.isPresent()) {
            var status = lifecycle.get().status();
            if (status == CapabilityDefinitionStatus.RETIRED
                    || (status == CapabilityDefinitionStatus.DEPRECATED
                    && deprecatedPolicy == DeprecatedCapabilityAssignmentPolicy.REJECT_NEW_ASSIGNMENTS)) {
                throw new CapabilityAssignmentValidationException(
                        CapabilityAssignmentValidationException.Reason.DEFINITION_NOT_ASSIGNABLE,
                        "Capability " + assignment.capabilityId().value() + " version "
                                + assignment.version() + " is " + status + " and cannot be newly assigned");
            }
        }
        return assignment;
    }
}
