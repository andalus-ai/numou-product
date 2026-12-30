package tech.kayys.numou.product.spi.exception;

/** Raised when a Product or SKU update loses its optimistic-lock race. */
public final class ProductAggregateConcurrentModificationException extends RuntimeException {
    private final String aggregateType;
    private final String aggregateId;
    private final long expectedVersion;

    public ProductAggregateConcurrentModificationException(
            String aggregateType, String aggregateId, long expectedVersion) {
        super(aggregateType + " " + aggregateId
                + " was modified by another transaction (expected version "
                + expectedVersion + ")");
        this.aggregateType = aggregateType;
        this.aggregateId = aggregateId;
        this.expectedVersion = expectedVersion;
    }

    public String aggregateType() { return aggregateType; }
    public String aggregateId() { return aggregateId; }
    public long expectedVersion() { return expectedVersion; }
}
