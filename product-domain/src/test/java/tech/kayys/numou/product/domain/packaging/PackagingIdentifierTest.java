package tech.kayys.numou.product.domain.packaging;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.product.domain.identifier.IdentifierScheme;
import tech.kayys.numou.product.domain.identifier.IdentifierValue;
import tech.kayys.numou.product.domain.product.ProductId;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PackagingIdentifierTest {

    @Test
    void acceptsGtinForAProductPackagingLevel() {
        ProductId productId = ProductId.of(UUID.randomUUID());
        PackagingIdentifier assignment = new PackagingIdentifier(
                productId, "CASE-12", PackagingLevel.CASE,
                IdentifierValue.of(IdentifierScheme.GTIN_14, "10012345678902"));

        assertEquals(productId, assignment.productId());
        assertEquals("CASE-12", assignment.packagingCode());
        assertEquals(PackagingLevel.CASE, assignment.level());
        assertEquals("10012345678902", assignment.identifier().normalizedValue());
    }

    @Test
    void trimsPackagingCode() {
        PackagingIdentifier assignment = new PackagingIdentifier(
                ProductId.of(UUID.randomUUID()), " CASE-12 ", PackagingLevel.CASE,
                IdentifierValue.of(IdentifierScheme.GTIN_14, "10012345678902"));

        assertEquals("CASE-12", assignment.packagingCode());
    }

    @Test
    void rejectsNonGtinIdentifiers() {
        assertThrows(IllegalArgumentException.class, () -> new PackagingIdentifier(
                ProductId.of(UUID.randomUUID()), "EACH", PackagingLevel.BASE_UNIT,
                IdentifierValue.of(IdentifierScheme.INTERNAL_CODE, "ITEM-1")));
    }

    @Test
    void rejectsBlankPackagingCode() {
        assertThrows(IllegalArgumentException.class, () -> new PackagingIdentifier(
                ProductId.of(UUID.randomUUID()), " ", PackagingLevel.BASE_UNIT,
                IdentifierValue.of(IdentifierScheme.GTIN_13, "4006381333931")));
    }

    @Test
    void requiresProductAndLevel() {
        assertThrows(NullPointerException.class, () -> new PackagingIdentifier(
                null, "EACH", PackagingLevel.BASE_UNIT,
                IdentifierValue.of(IdentifierScheme.GTIN_13, "4006381333931")));
    }
}
