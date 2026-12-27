package tech.kayys.numou.product.spi.exception;

/** Raised when PostgreSQL rejects a duplicate case-insensitive variant code. */
public final class ProductVariantCodeAlreadyExistsException extends RuntimeException {
    public ProductVariantCodeAlreadyExistsException(String message, Throwable cause) {
        super(message, cause);
    }
}
