package tech.kayys.numou.product.adapter.postgres;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ProductOutboxEventDescriptorTest {

    @Test
    void acceptsExplicitAggregateAndVersionedJsonContract() {
        UUID aggregateId = UUID.randomUUID();

        ProductOutboxEventDescriptor descriptor = new ProductOutboxEventDescriptor(
                "Product", aggregateId, 2, "{\"productCode\":\"P-100\"}");

        assertEquals("Product", descriptor.aggregateType());
        assertEquals(aggregateId, descriptor.aggregateId());
        assertEquals(2, descriptor.eventVersion());
        assertEquals("{\"productCode\":\"P-100\"}", descriptor.payloadJson());
    }

    @Test
    void rejectsMissingAggregateIdentityAndInvalidVersion() {
        assertThrows(NullPointerException.class, () ->
                new ProductOutboxEventDescriptor("Product", null, 1, "{}"));
        assertThrows(IllegalArgumentException.class, () ->
                new ProductOutboxEventDescriptor(" ", UUID.randomUUID(), 1, "{}"));
        assertThrows(IllegalArgumentException.class, () ->
                new ProductOutboxEventDescriptor("Product", UUID.randomUUID(), 0, "{}"));
        assertThrows(IllegalArgumentException.class, () ->
                new ProductOutboxEventDescriptor("Product", UUID.randomUUID(), 1, " "));
    }
}
