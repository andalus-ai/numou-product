package tech.kayys.numou.product.spi.port;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class IdentifierOwnerReferenceTest {
    @Test
    void representsProductAndSkuOwnersWithoutAggregateGraphs() {
        UUID productId = UUID.randomUUID();
        UUID skuId = UUID.randomUUID();

        assertEquals(IdentifierOwnerType.PRODUCT,
                new IdentifierOwnerReference(IdentifierOwnerType.PRODUCT, productId).ownerType());
        assertEquals(skuId,
                new IdentifierOwnerReference(IdentifierOwnerType.SKU, skuId).ownerId());
    }

    @Test
    void rejectsIncompleteOwnerReferences() {
        assertThrows(NullPointerException.class,
                () -> new IdentifierOwnerReference(null, UUID.randomUUID()));
        assertThrows(NullPointerException.class,
                () -> new IdentifierOwnerReference(IdentifierOwnerType.PRODUCT, null));
    }
}
