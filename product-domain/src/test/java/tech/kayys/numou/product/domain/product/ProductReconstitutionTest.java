package tech.kayys.numou.product.domain.product;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.product.domain.identifier.ProductIdentifier;
import tech.kayys.numou.product.domain.identifier.ProductIdentifierScope;
import tech.kayys.numou.product.domain.identifier.ProductIdentifierType;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ProductReconstitutionTest {
    @Test
    void restoresPersistedStateWithoutChangingIt() {
        ProductId id = ProductId.generate();
        ProductIdentifier identifier = new ProductIdentifier(
                ProductIdentifierType.GTIN, "8991234567890", ProductIdentifierScope.GLOBAL);

        Product product = Product.reconstitute(id, "P-100", "Tea", "Green tea",
                ProductType.PHYSICAL, ProductStatus.ACTIVE, List.of(identifier));

        assertEquals(id, product.id());
        assertEquals("P-100", product.code());
        assertEquals("Tea", product.name());
        assertEquals("Green tea", product.description());
        assertEquals(ProductType.PHYSICAL, product.type());
        assertEquals(ProductStatus.ACTIVE, product.status());
        assertEquals(List.of(identifier), product.identifiers());
    }

    @Test
    void rejectsNullPersistedStatusAndIdentifierCollection() {
        assertThrows(NullPointerException.class, () -> Product.reconstitute(
                ProductId.generate(), "P-1", "Tea", null, ProductType.PHYSICAL,
                null, List.of()));
        assertThrows(NullPointerException.class, () -> Product.reconstitute(
                ProductId.generate(), "P-1", "Tea", null, ProductType.PHYSICAL,
                ProductStatus.DRAFT, null));
    }
}
