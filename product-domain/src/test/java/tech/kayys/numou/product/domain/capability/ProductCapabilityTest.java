package tech.kayys.numou.product.domain.capability;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.product.domain.product.ProductNature;

import static org.junit.jupiter.api.Assertions.*;

class ProductCapabilityTest {

    @Test
    void capabilityIdNormalizesCaseAndWhitespace() {
        ProductCapabilityId id = ProductCapabilityId.of(" Core ", "Perishable");

        assertEquals("core", id.namespace());
        assertEquals("perishable", id.name());
        assertEquals("core.perishable", id.value());
    }

    @Test
    void capabilityIdRejectsInvalidTokens() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> ProductCapabilityId.of("Core.Domain", "perishable")),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> ProductCapabilityId.of("core", "has spaces")),
                () -> assertThrows(NullPointerException.class,
                        () -> ProductCapabilityId.of(null, "perishable"))
        );
    }

    @Test
    void capabilityIsScopedAndRequiresIdentityAndScope() {
        ProductCapability capability = new ProductCapability(
                ProductCapabilityId.of("core", "serializable"),
                CapabilityScope.SKU
        );

        assertEquals("core.serializable", capability.id().value());
        assertEquals(CapabilityScope.SKU, capability.scope());
        assertThrows(NullPointerException.class,
                () -> new ProductCapability(null, CapabilityScope.PRODUCT));
        assertThrows(NullPointerException.class,
                () -> new ProductCapability(
                        ProductCapabilityId.of("core", "perishable"), null));
    }

    @Test
    void productNatureContainsOnlyIntrinsicOfferingNatures() {
        assertArrayEquals(
                new ProductNature[] {
                        ProductNature.PHYSICAL,
                        ProductNature.DIGITAL,
                        ProductNature.SERVICE
                },
                ProductNature.values()
        );
    }
}
