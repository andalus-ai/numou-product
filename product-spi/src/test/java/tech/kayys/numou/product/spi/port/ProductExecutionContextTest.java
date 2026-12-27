package tech.kayys.numou.product.spi.port;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ProductExecutionContextTest {

    @Test
    void trimsTrustedScopeIdentifiers() {
        var context = new ProductExecutionContext(" tenant-a ", " issuer-1 ");

        assertEquals("tenant-a", context.tenantId());
        assertEquals("issuer-1", context.issuerId());
    }

    @Test
    void supportsTenantScopeWithoutIssuer() {
        var context = new ProductExecutionContext("tenant-a");

        assertEquals("tenant-a", context.tenantId());
        assertNull(context.issuerId());
    }

    @Test
    void rejectsMissingTenant() {
        assertThrows(NullPointerException.class,
                () -> new ProductExecutionContext(null, null));
    }

    @Test
    void rejectsBlankTenant() {
        assertThrows(IllegalArgumentException.class,
                () -> new ProductExecutionContext("  ", null));
    }

    @Test
    void rejectsBlankIssuerWhenProvided() {
        assertThrows(IllegalArgumentException.class,
                () -> new ProductExecutionContext("tenant-a", "  "));
    }
}
