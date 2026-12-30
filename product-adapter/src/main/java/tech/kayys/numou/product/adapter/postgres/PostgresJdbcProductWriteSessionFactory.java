package tech.kayys.numou.product.adapter.postgres;

import tech.kayys.numou.product.spi.port.ProductExecutionContext;
import tech.kayys.numou.product.spi.port.ProductTransactionSynchronization;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;

/** Concrete composition root; every adapter shares the UOW connection. */
public final class PostgresJdbcProductWriteSessionFactory implements JdbcProductWriteSessionFactory {
    private final ProductOutboxEventMapper eventMapper;
    public PostgresJdbcProductWriteSessionFactory(ProductOutboxEventMapper eventMapper) {
        this.eventMapper = Objects.requireNonNull(eventMapper, "eventMapper cannot be null");
    }
    @Override public PostgresProductWriteSession create(Connection connection, ProductExecutionContext context)
            throws SQLException {
        Objects.requireNonNull(connection, "connection cannot be null");
        Objects.requireNonNull(context, "context cannot be null");
        ProductTransactionSynchronization synchronization = new JdbcProductTransactionSynchronization();
        return new PostgresProductWriteSession(
                new PostgresProductRepository(connection, context.tenantId(), synchronization),
                new PostgresSkuRepository(connection, context.tenantId(), synchronization),
                new PostgresProductVariantRepository(connection, context.tenantId(), synchronization),
                new PostgresIdentifierUniquenessRepository(connection),
                new PostgresProductOutboxAppender(connection, context, eventMapper),
                synchronization);
    }
}
