package tech.kayys.numou.product.application.capability;
/** Raised when a capability assignment violates its registered contract. */
public final class CapabilityAssignmentValidationException extends RuntimeException {
    public enum Reason { DEFINITION_NOT_FOUND, SCOPE_NOT_SUPPORTED, DEFINITION_NOT_ASSIGNABLE }
    private final Reason reason;
    public CapabilityAssignmentValidationException(Reason reason, String message) {
        super(message);
        this.reason = java.util.Objects.requireNonNull(reason, "Reason cannot be null");
    }
    public Reason reason() { return reason; }
}
