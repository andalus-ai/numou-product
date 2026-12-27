package tech.kayys.numou.product.domain.identifier;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class IdentifierCarrierTest {
    @Test
    void keepsCarrierSeparateFromIdentifierScheme() {
        assertEquals("uri", IdentifierCarrier.GS1_DIGITAL_LINK.carrierFamily());
        assertEquals("matrix-barcode", IdentifierCarrier.QR_CODE.carrierFamily());
        assertEquals("radio-frequency", IdentifierCarrier.RFID_EPC.carrierFamily());
        assertEquals("GTIN", IdentifierScheme.GTIN.name());
    }
}
