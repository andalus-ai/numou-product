package tech.kayys.numou.product.domain.capability;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TraceabilityCapabilitiesTest {
    @Test
    void exposesStableNamespacedTraceabilityCapabilityIds() {
        assertEquals("traceability.lot-tracked", TraceabilityCapabilities.LOT_TRACKED.value());
        assertEquals("traceability.serial-tracked", TraceabilityCapabilities.SERIAL_TRACKED.value());
        assertEquals("traceability.expiry-dated", TraceabilityCapabilities.EXPIRY_DATED.value());
        assertEquals("traceability.origin-tracked", TraceabilityCapabilities.ORIGIN_TRACKED.value());
    }

    @Test
    void capabilitiesCanBeScopedAtSkuOrVariant() {
        ProductCapability skuSerial = new ProductCapability(
                TraceabilityCapabilities.SERIAL_TRACKED, CapabilityScope.SKU);
        ProductCapability variantLot = new ProductCapability(
                TraceabilityCapabilities.LOT_TRACKED, CapabilityScope.VARIANT);
        assertEquals(CapabilityScope.SKU, skuSerial.scope());
        assertEquals(CapabilityScope.VARIANT, variantLot.scope());
    }
}
