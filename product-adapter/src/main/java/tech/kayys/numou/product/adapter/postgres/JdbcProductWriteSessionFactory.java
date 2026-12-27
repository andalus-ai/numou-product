package tech.kayys.numou.product.adapter.postgres;

import tech.kayys.numou.product.spi.port.ProductExecutionContext;
import tech.kayys.numou.product.spi.port.ProductWriteSession;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Builds a Product write session using the connection owned by the enclosing
 * JDBC unit of work.
 *
 * <p>Implementations must bind every repository, identifier claim adapter and
 * outbox writer to this exact connection. They must not open or close another
 * connection, commit, or roll back.</p>
 */
@FunctionalInterface
public interface JdbcProductWriteSessionFactory {

    ProductWriteSession create(Connection connection, ProductExecutionContext context)
            throws SQLException;
}
