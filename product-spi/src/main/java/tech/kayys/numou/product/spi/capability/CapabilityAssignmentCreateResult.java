package tech.kayys.numou.product.spi.capability;

/** Outcome of an atomic capability-assignment insert. */
public enum CapabilityAssignmentCreateResult {
    /** The assignment was inserted by this operation. */
    CREATED,
    /** An assignment already occupies the tenant-scoped natural key. */
    ALREADY_EXISTS
}
