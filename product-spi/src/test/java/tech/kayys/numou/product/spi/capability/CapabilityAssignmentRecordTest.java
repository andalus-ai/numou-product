package tech.kayys.numou.product.spi.capability;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.product.domain.capability.CapabilityScope;
import tech.kayys.numou.product.domain.capability.ProductCapabilityId;

class CapabilityAssignmentRecordTest {
    @Test
    void normalizesRequiredTextFields() {
        var record = new CapabilityAssignmentRecord(
                " tenant-a ", " sku:123 ", ProductCapabilityId.of("core", "perishable"),
                new CapabilityVersion(1, 0, 0), CapabilityScope.SKU,
                Instant.parse("2026-01-01T00:00:00Z"), " operator ");

        assertEquals("tenant-a", record.tenantId());
        assertEquals("sku:123", record.targetReference());
        assertEquals("operator", record.createdBy());
    }

    @Test
    void rejectsBlankTenant() {
        assertThrows(IllegalArgumentException.class, () -> new CapabilityAssignmentRecord(
                " ", "sku:123", ProductCapabilityId.of("core", "perishable"),
                new CapabilityVersion(1, 0, 0), CapabilityScope.SKU, Instant.now(), "operator"));
    }
}
