package tech.kayys.numou.product.spi.port;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.product.domain.identifier.ProductIdentifierScope;

import static org.junit.jupiter.api.Assertions.*;

class IdentifierUniquenessKeyTest {
    @Test
    void normalizesWhitespaceAndAllowsGlobalScopeWithoutTenant() {
        var key = new IdentifierUniquenessKey(" GTIN ", " 08991234567890 ",
                ProductIdentifierScope.GLOBAL, null, null);
        assertEquals("GTIN", key.identifierType());
        assertEquals("08991234567890", key.normalizedValue());
    }

    @Test
    void tenantScopeRequiresTenant() {
        assertThrows(IllegalArgumentException.class, () ->
                new IdentifierUniquenessKey("EAN", "12345678",
                        ProductIdentifierScope.TENANT, null, null));
    }

    @Test
    void issuerScopesRequireTenantAndIssuer() {
        assertThrows(IllegalArgumentException.class, () ->
                new IdentifierUniquenessKey("SUPPLIER_CODE", "A-1",
                        ProductIdentifierScope.SUPPLIER, "tenant-1", null));
    }

    @Test
    void tenantAndIssuerDimensionsParticipateInEquality() {
        var first = new IdentifierUniquenessKey("SUPPLIER_CODE", "A-1",
                ProductIdentifierScope.SUPPLIER, "tenant-1", "supplier-1");
        var anotherTenant = new IdentifierUniquenessKey("SUPPLIER_CODE", "A-1",
                ProductIdentifierScope.SUPPLIER, "tenant-2", "supplier-1");
        var anotherIssuer = new IdentifierUniquenessKey("SUPPLIER_CODE", "A-1",
                ProductIdentifierScope.SUPPLIER, "tenant-1", "supplier-2");
        assertNotEquals(first, anotherTenant);
        assertNotEquals(first, anotherIssuer);
    }
}
