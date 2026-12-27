package tech.kayys.numou.product.domain.variant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.foundation.domain.exception.BusinessRuleViolation;
import tech.kayys.numou.foundation.domain.exception.InvalidStateException;
import tech.kayys.numou.product.domain.event.ProductVariantActivated;
import tech.kayys.numou.product.domain.event.ProductVariantCreated;
import tech.kayys.numou.product.domain.event.ProductVariantAttributeChanged;
import tech.kayys.numou.product.domain.event.ProductVariantAttributeRemoved;
import tech.kayys.numou.product.domain.event.ProductVariantDiscontinued;
import tech.kayys.numou.product.domain.event.ProductVariantDetailsChanged;
import tech.kayys.numou.product.domain.product.ProductId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Product variant aggregate")
class ProductVariantTest {

    private static ProductVariant newVariant(ProductId productId) {
        return ProductVariant.create(
                ProductVariantId.generate(),
                productId,
                "COFFEE-M",
                "Coffee Medium"
        );
    }

    @Test
    void createsVariantLinkedToProduct() {
        ProductId productId = ProductId.generate();

        var variant = newVariant(productId);

        assertEquals(productId, variant.productId());
        assertEquals("COFFEE-M", variant.code());
        assertEquals("Coffee Medium", variant.name());
        assertEquals(VariantStatus.DRAFT, variant.status());
        assertEquals(0L, variant.version());
        assertFalse(variant.isPersisted());

        var created = assertInstanceOf(
                ProductVariantCreated.class,
                variant.pullDomainEvents().getFirst()
        );

        assertEquals(productId, created.productId());
        assertEquals("product.product-variant-created",
                created.eventType());
    }

    @Test
    void changesCanonicalCodeAndNameWithDomainEvent() {
        var variant = newVariant(ProductId.generate());
        variant.pullDomainEvents();

        variant.changeDetails(" COFFEE-L ", " Coffee Large ");

        assertEquals("COFFEE-L", variant.code());
        assertEquals("Coffee Large", variant.name());
        var changed = assertInstanceOf(
                ProductVariantDetailsChanged.class,
                variant.pullDomainEvents().getFirst());
        assertEquals("COFFEE-M", changed.previousCode());
        assertEquals("COFFEE-L", changed.newCode());
        assertEquals("Coffee Medium", changed.previousName());
        assertEquals("Coffee Large", changed.newName());
    }

    @Test
    void changingVariantDetailsToSameValuesIsNoOp() {
        var variant = newVariant(ProductId.generate());
        variant.pullDomainEvents();

        variant.changeDetails("COFFEE-M", "Coffee Medium");

        assertTrue(variant.pullDomainEvents().isEmpty());
    }

    @Test
    void archivedVariantCannotChangeCanonicalDetails() {
        var variant = newVariant(ProductId.generate());
        variant.activate();
        variant.discontinue();
        variant.archive();

        assertThrows(InvalidStateException.class,
                () -> variant.changeDetails("COFFEE-X", "Coffee X"));
    }

    @Test
    void reconstitutesPersistedStateWithoutRaisingDomainEvents() {
        ProductId productId = ProductId.generate();
        ProductVariantId variantId = ProductVariantId.generate();
        var attributes = java.util.List.of(new VariantAttribute("color", "BLACK"));

        var variant = ProductVariant.reconstitute(
                variantId, productId, "COFFEE-BLK", "Black Coffee",
                VariantStatus.DISCONTINUED, attributes);

        assertEquals(variantId, variant.id());
        assertEquals(productId, variant.productId());
        assertEquals(VariantStatus.DISCONTINUED, variant.status());
        assertEquals(attributes, variant.attributes());
        assertTrue(variant.isPersisted());
        assertTrue(variant.pullDomainEvents().isEmpty());
    }

    @Test
    void preservesAndAdvancesOptimisticLockRevision() {
        ProductVariantId variantId = ProductVariantId.generate();
        ProductId productId = ProductId.generate();

        var variant = ProductVariant.reconstitute(
                variantId, productId, "COFFEE-M", "Coffee Medium",
                VariantStatus.DRAFT, java.util.List.of(), 7L);

        assertEquals(7L, variant.version());
        assertTrue(variant.pullDomainEvents().isEmpty());

        variant.markPersistedUpdate();

        assertEquals(8L, variant.version());
    }

    @Test
    void rejectsNegativeOptimisticLockRevision() {
        assertThrows(IllegalArgumentException.class, () ->
                ProductVariant.reconstitute(
                        ProductVariantId.generate(), ProductId.generate(),
                        "COFFEE-M", "Coffee Medium", VariantStatus.DRAFT,
                        java.util.List.of(), -1L));
    }

    @Test
    void followsVariantLifecycle() {
        var variant = newVariant(ProductId.generate());

        variant.pullDomainEvents();

        variant.activate();
        assertEquals(VariantStatus.ACTIVE, variant.status());
        assertInstanceOf(
                ProductVariantActivated.class,
                variant.pullDomainEvents().getFirst()
        );

        variant.discontinue();
        assertEquals(VariantStatus.DISCONTINUED, variant.status());
        assertInstanceOf(
                ProductVariantDiscontinued.class,
                variant.pullDomainEvents().getFirst()
        );

        variant.archive();
        assertEquals(VariantStatus.ARCHIVED, variant.status());
    }

    @Test
    void rejectsActivatingTwice() {
        var variant = newVariant(ProductId.generate());

        variant.activate();

        assertThrows(InvalidStateException.class, variant::activate);
    }

    @Test
    void changesAndReplacesAttributes() {
        var variant = newVariant(ProductId.generate());

        variant.changeAttribute("color", "BLACK");
        variant.changeAttribute("size", "M");
        variant.changeAttribute("size", "L");

        assertEquals(2, variant.attributes().size());

        assertTrue(
                variant.attributes().stream().anyMatch(attribute ->
                        attribute.code().equals("size")
                                && attribute.value().equals("L"))
        );

        var events = variant.pullDomainEvents();
        assertEquals(3, events.size());
        var changed = assertInstanceOf(
                ProductVariantAttributeChanged.class,
                events.getLast()
        );
        assertEquals("M", changed.previousValue());
        assertEquals("L", changed.newValue());
    }

    @Test
    void removesAttribute() {
        var variant = newVariant(ProductId.generate());

        variant.changeAttribute("color", "BLACK");
        variant.pullDomainEvents();

        variant.removeAttribute("color");

        assertTrue(variant.attributes().isEmpty());
        var removed = assertInstanceOf(
                ProductVariantAttributeRemoved.class,
                variant.pullDomainEvents().getFirst()
        );
        assertEquals("BLACK", removed.previousValue());
    }

    @Test
    void changingAttributeToSameValueIsNoOp() {
        var variant = newVariant(ProductId.generate());
        variant.changeAttribute("color", "BLACK");
        variant.pullDomainEvents();

        variant.changeAttribute("color", "BLACK");

        assertTrue(variant.pullDomainEvents().isEmpty());
    }

    @Test
    void rejectsRemovingUnknownAttribute() {
        var variant = newVariant(ProductId.generate());

        assertThrows(
                BusinessRuleViolation.class,
                () -> variant.removeAttribute("color")
        );
    }

    @Test
    void archivedVariantCannotBeModified() {
        var variant = newVariant(ProductId.generate());

        variant.activate();
        variant.discontinue();
        variant.archive();

        assertThrows(
                InvalidStateException.class,
                () -> variant.changeAttribute("color", "BLACK")
        );
    }
}