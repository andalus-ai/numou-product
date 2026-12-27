package tech.kayys.numou.product.spi.capability;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.product.domain.capability.CapabilityScope;
import tech.kayys.numou.product.domain.capability.ProductCapabilityId;

import java.net.URI;
import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.*;

class CapabilityDefinitionTest {

    @Test
    void createsImmutableVersionedDefinition() {
        var scopes = EnumSet.of(CapabilityScope.PRODUCT, CapabilityScope.SKU);
        var definition = new CapabilityDefinition(
                ProductCapabilityId.of("core", "perishable"),
                new CapabilityVersion(1, 2, 0),
                "Tracks perishability requirements",
                scopes,
                URI.create("https://schemas.example.org/product/perishable/1.2.0")
        );

        scopes.clear();

        assertEquals("1.2.0", definition.version().toString());
        assertTrue(definition.supports(CapabilityScope.PRODUCT));
        assertTrue(definition.supports(CapabilityScope.SKU));
        assertFalse(definition.supports(CapabilityScope.VARIANT));
        assertEquals(2, definition.supportedScopes().size());
        assertThrows(UnsupportedOperationException.class,
                () -> definition.supportedScopes().clear());
    }

    @Test
    void rejectsInvalidDefinitionsAndVersions() {
        var id = ProductCapabilityId.of("core", "measurable");
        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new CapabilityVersion(-1, 0, 0)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new CapabilityDefinition(id, new CapabilityVersion(1, 0, 0),
                                " ", EnumSet.of(CapabilityScope.PRODUCT), null)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new CapabilityDefinition(id, new CapabilityVersion(1, 0, 0),
                                "Measurement", EnumSet.noneOf(CapabilityScope.class), null)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new CapabilityDefinition(id, new CapabilityVersion(1, 0, 0),
                                "Measurement", EnumSet.of(CapabilityScope.PRODUCT),
                                URI.create("/relative/schema")))
        );
    }

    @Test
    void comparesSemanticVersionsNumerically() {
        assertTrue(new CapabilityVersion(1, 10, 0)
                .compareTo(new CapabilityVersion(1, 2, 99)) > 0);
        assertEquals(0, new CapabilityVersion(2, 0, 1)
                .compareTo(new CapabilityVersion(2, 0, 1)));
    }
}
