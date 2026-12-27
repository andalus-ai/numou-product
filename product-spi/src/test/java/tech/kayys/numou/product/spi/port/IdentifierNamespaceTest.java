package tech.kayys.numou.product.spi.port;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.product.domain.identifier.IdentifierScheme;
import tech.kayys.numou.product.domain.identifier.IdentifierValue;
import tech.kayys.numou.product.domain.identifier.ProductIdentifierScope;

import static org.junit.jupiter.api.Assertions.*;

class IdentifierNamespaceTest {
    @Test void globalNamespaceHasNoTenantOrIssuer() {
        var namespace = IdentifierNamespace.global();
        assertEquals(ProductIdentifierScope.GLOBAL, namespace.scope());
        assertNull(namespace.tenantId());
    }
    @Test void tenantAndIssuerScopesRequireTrustedKeys() {
        assertThrows(IllegalArgumentException.class, () -> IdentifierNamespace.tenant(" "));
        assertThrows(IllegalArgumentException.class,
                () -> IdentifierNamespace.issuer(ProductIdentifierScope.SUPPLIER, "tenant-1", null));
    }
    @Test void createsUniquenessKeyFromSchemeAndNamespace() {
        var value = IdentifierValue.of(IdentifierScheme.GTIN_13, "4006381333931");
        var key = IdentifierUniquenessKeyFactory.create(value, IdentifierNamespace.global());
        assertEquals("GTIN_13", key.identifierType());
        assertEquals("4006381333931", key.normalizedValue());
        assertEquals(ProductIdentifierScope.GLOBAL, key.scope());
    }
    @Test void supplierKeysAreIsolatedByTenantAndIssuer() {
        var value = IdentifierValue.of(IdentifierScheme.SUPPLIER_CODE, "SUP-001");
        var a = IdentifierUniquenessKeyFactory.create(value,
                IdentifierNamespace.issuer(ProductIdentifierScope.SUPPLIER, "tenant-a", "supplier-a"));
        var b = IdentifierUniquenessKeyFactory.create(value,
                IdentifierNamespace.issuer(ProductIdentifierScope.SUPPLIER, "tenant-a", "supplier-b"));
        assertNotEquals(a, b);
    }
}
