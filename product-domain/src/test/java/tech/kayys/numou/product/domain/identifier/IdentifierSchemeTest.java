package tech.kayys.numou.product.domain.identifier;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IdentifierSchemeTest {
    @Test void preservesLeadingZeroesAndValidatesGtin14() {
        var value = IdentifierValue.of(IdentifierScheme.GTIN_14, "008991234567890");
        assertEquals("008991234567890", value.normalizedValue());
    }
    @Test void rejectsInvalidGtinCheckDigit() {
        assertThrows(IllegalArgumentException.class, () -> IdentifierValue.of(IdentifierScheme.GTIN_13, "4006381333932"));
    }
    @Test void normalizesIsbnHyphensAndValidatesCheckDigit() {
        var value = IdentifierValue.of(IdentifierScheme.ISBN_13, "978-0-306-40615-7");
        assertEquals("9780306406157", value.normalizedValue());
    }
    @Test void validatesIsbn10WithXCheckCharacter() {
        var value = IdentifierValue.of(IdentifierScheme.ISBN_10, "0-306-40615-X");
        assertEquals("030640615X", value.normalizedValue());
    }
    @Test void rejectsWrongLengthAndNonDigitGtin() {
        assertThrows(IllegalArgumentException.class, () -> IdentifierValue.of(IdentifierScheme.GTIN_13, "12345"));
        assertThrows(IllegalArgumentException.class, () -> IdentifierValue.of(IdentifierScheme.GTIN_13, "12345678901A2"));
    }
    @Test void mapsExistingTypesAdditively() {
        assertEquals(IdentifierScheme.GTIN_13, IdentifierSchemeMapping.from(ProductIdentifierType.EAN));
        assertEquals(IdentifierScheme.SUPPLIER_CODE, IdentifierSchemeMapping.from(ProductIdentifierType.SUPPLIER_CODE));
    }
}
