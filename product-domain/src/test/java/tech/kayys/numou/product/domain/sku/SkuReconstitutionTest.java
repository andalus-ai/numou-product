package tech.kayys.numou.product.domain.sku;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.product.domain.product.ProductId;
import tech.kayys.numou.product.domain.variant.ProductVariantId;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SkuReconstitutionTest {
    @Test
    void restoresPersistedStateAndOptionalVariant() {
        SkuId id = SkuId.generate();
        ProductId productId = ProductId.generate();
        ProductVariantId variantId = ProductVariantId.generate();
        SkuIdentifier identifier = new SkuIdentifier(SkuIdentifierType.EAN, "8991234567890");

        Sku sku = Sku.reconstitute(id, productId, variantId, "SKU-1", "Tea 100g",
                SkuStatus.ACTIVE, List.of(identifier));

        assertEquals(id, sku.id());
        assertEquals(productId, sku.productId());
        assertEquals(variantId, sku.variantId());
        assertEquals("SKU-1", sku.code());
        assertEquals("Tea 100g", sku.name());
        assertEquals(SkuStatus.ACTIVE, sku.status());
        assertEquals(List.of(identifier), sku.identifiers());
    }

    @Test
    void restoresSkuWithoutVariant() {
        Sku sku = Sku.reconstitute(SkuId.generate(), ProductId.generate(), null,
                "SKU-2", "Tea 200g", SkuStatus.DRAFT, List.of());
        assertNull(sku.variantId());
        assertTrue(sku.identifiers().isEmpty());
    }
}
