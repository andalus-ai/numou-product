package tech.kayys.numou.product.domain.capability;

public final class TraceabilityCapabilities {
    public static final ProductCapabilityId LOT_TRACKED =
            ProductCapabilityId.of("traceability", "lot-tracked");
    public static final ProductCapabilityId SERIAL_TRACKED =
            ProductCapabilityId.of("traceability", "serial-tracked");
    public static final ProductCapabilityId EXPIRY_DATED =
            ProductCapabilityId.of("traceability", "expiry-dated");
    public static final ProductCapabilityId ORIGIN_TRACKED =
            ProductCapabilityId.of("traceability", "origin-tracked");

    private TraceabilityCapabilities() {
        throw new AssertionError("No instances");
    }
}
