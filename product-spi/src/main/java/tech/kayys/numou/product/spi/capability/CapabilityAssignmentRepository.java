package tech.kayys.numou.product.spi.capability;

import java.util.List;
import java.util.Optional;
import tech.kayys.numou.product.domain.capability.CapabilityScope;
import tech.kayys.numou.product.domain.capability.ProductCapabilityId;

/**
 * Persistence port for capability assignments.
 *
 * <p>The natural key is (tenantId, targetReference, capabilityId, scope).
 * Version is intentionally excluded so two versions cannot be assigned to
 * the same target and scope within one tenant.</p>
 *
 * <p>{@link #createIfAbsent(CapabilityAssignmentRecord)} must be atomic.
 * Implementations must enforce uniqueness in the persistence layer; a
 * read-before-write check is not sufficient under concurrent requests.</p>
 */
public interface CapabilityAssignmentRepository {

    /**
     * Atomically creates an assignment if its tenant-scoped natural key is free.
     *
     * @return CREATED only for the call that inserted the row; otherwise
     *         ALREADY_EXISTS. Implementations must not silently overwrite or
     *         upgrade an existing assignment.
     */
    CapabilityAssignmentCreateResult createIfAbsent(CapabilityAssignmentRecord assignment);

    /** Finds one assignment using its complete tenant-scoped natural key. */
    Optional<CapabilityAssignmentRecord> find(
            String tenantId,
            String targetReference,
            ProductCapabilityId capabilityId,
            CapabilityScope scope);

    /**
     * Lists assignments for one target within one tenant.
     * The result must not contain records belonging to another tenant.
     */
    List<CapabilityAssignmentRecord> findByTarget(String tenantId, String targetReference);
}
