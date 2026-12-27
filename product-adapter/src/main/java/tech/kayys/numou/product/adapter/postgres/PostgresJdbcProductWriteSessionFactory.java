package tech.kayys.numou.product.adapter.postgres;
import tech.kayys.numou.product.spi.port.ProductExecutionContext;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;
/**
 * Concrete composition root. Every persistence capability is bound to the
 * exact connection owned by JdbcProductWriteUnitOfWork.
 */
public final class PostgresJdbcProductWriteSessionFactory implements JdbcProductWriteSessionFactory {
    private final ProductOutboxEventMapper eventMapper;
    public PostgresJdbcProductWriteSessionFactory(ProductOutboxEventMapper eventMapper) {
        this.eventMapper = Objects.requireNonNull(eventMapper, "eventMapper cannot be null");
    }
    @Override public PostgresProductWriteSession create(Connection connection, ProductExecutionContext context) throws SQLException {
        Objects.requireNonNull(connection, "connection cannot be null");
        Objects.requireNonNull(context, "context cannot be null");
        return new PostgresProductWriteSession(
                new PostgresProductRepository(connection, context.tenantId()),
                new PostgresSkuRepository(connection, context.tenantId()),
                new PostgresProductVariantRepository(connection, context.tenantId()),
                new PostgresIdentifierUniquenessRepository(connection),
                new PostgresProductOutboxAppender(connection, context, eventMapper));
    }
}
