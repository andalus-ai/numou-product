package tech.kayys.numou.product.adapter.postgres;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.product.spi.port.ProductExecutionContext;
import tech.kayys.numou.product.spi.port.ProductWriteSession;
import tech.kayys.numou.product.spi.port.ProductTransactionSynchronization;

import javax.sql.DataSource;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class JdbcProductWriteUnitOfWorkTest {

    @Test
    void commitsAndClosesAfterSuccessfulWork() {
        TransactionProbe probe = new TransactionProbe();
        JdbcProductWriteUnitOfWork unitOfWork = unitOfWork(probe);

        String value = unitOfWork.execute(new ProductExecutionContext("tenant-a"),
                session -> CompletableFuture.completedFuture("saved"))
                .toCompletableFuture().join();

        assertEquals("saved", value);
        assertEquals(1, probe.commits.get());
        assertEquals(0, probe.rollbacks.get());
        assertEquals(1, probe.closes.get());
        assertEquals(Connection.TRANSACTION_READ_COMMITTED, probe.isolation);
        assertFalse(probe.autoCommit);
    }

    @Test
    void rollsBackAndClosesAfterFailedWork() {
        TransactionProbe probe = new TransactionProbe();
        JdbcProductWriteUnitOfWork unitOfWork = unitOfWork(probe);

        CompletionException failure = assertThrows(CompletionException.class,
                () -> unitOfWork.execute(new ProductExecutionContext("tenant-a"),
                        session -> CompletableFuture.failedFuture(
                                new IllegalStateException("write failed")))
                        .toCompletableFuture().join());

        assertInstanceOf(IllegalStateException.class, failure.getCause());
        assertEquals(0, probe.commits.get());
        assertEquals(1, probe.rollbacks.get());
        assertEquals(1, probe.closes.get());
    }

    @Test
    void rollsBackAndClosesWhenCallbackThrowsSynchronously() {
        TransactionProbe probe = new TransactionProbe();
        JdbcProductWriteUnitOfWork unitOfWork = unitOfWork(probe);

        CompletionException failure = assertThrows(CompletionException.class,
                () -> unitOfWork.execute(new ProductExecutionContext("tenant-a"),
                        session -> { throw new IllegalArgumentException("bad command"); })
                        .toCompletableFuture().join());

        assertInstanceOf(IllegalArgumentException.class, failure.getCause());
        assertEquals(0, probe.commits.get());
        assertEquals(1, probe.rollbacks.get());
        assertEquals(1, probe.closes.get());
    }

    @Test
    void closesConnectionWhenSessionFactoryFails() {
        TransactionProbe probe = new TransactionProbe();
        JdbcProductWriteUnitOfWork unitOfWork = new JdbcProductWriteUnitOfWork(
                probe.dataSource(), (connection, context) -> {
                    throw new java.sql.SQLException("session setup failed");
                });

        assertThrows(CompletionException.class,
                () -> unitOfWork.execute(new ProductExecutionContext("tenant-a"),
                        session -> CompletableFuture.completedFuture(null))
                        .toCompletableFuture().join());

        assertEquals(0, probe.commits.get());
        assertEquals(0, probe.rollbacks.get());
        assertEquals(1, probe.closes.get());
    }

    private static JdbcProductWriteUnitOfWork unitOfWork(TransactionProbe probe) {
        ProductWriteSession session = new ProductWriteSession() {
            @Override public tech.kayys.numou.product.spi.port.ProductRepository products() { return null; }
            @Override public tech.kayys.numou.product.spi.port.SkuRepository skus() { return null; }
            @Override public tech.kayys.numou.product.spi.port.ProductVariantRepository variants() { return null; }
            @Override public ProductTransactionSynchronization synchronization() { return new JdbcProductTransactionSynchronization(); }
            @Override public tech.kayys.numou.product.spi.port.IdentifierUniquenessRepository identifierClaims() { return null; }
            @Override public CompletionStage<Void> appendToOutbox(
                    java.util.List<tech.kayys.numou.foundation.domain.event.DomainEvent> events) {
                return CompletableFuture.completedFuture(null);
            }
        };
        return new JdbcProductWriteUnitOfWork(
                probe.dataSource(), (connection, context) -> session);
    }

    private static final class TransactionProbe {
        final AtomicInteger commits = new AtomicInteger();
        final AtomicInteger rollbacks = new AtomicInteger();
        final AtomicInteger closes = new AtomicInteger();
        boolean autoCommit = true;
        int isolation;

        DataSource dataSource() {
            return (DataSource) Proxy.newProxyInstance(DataSource.class.getClassLoader(),
                    new Class<?>[]{DataSource.class}, (proxy, method, args) -> {
                        if (method.getName().equals("getConnection")) return connection();
                        return defaultValue(method.getReturnType());
                    });
        }

        Connection connection() {
            return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(),
                    new Class<?>[]{Connection.class}, (proxy, method, args) -> {
                        switch (method.getName()) {
                            case "setAutoCommit" -> { autoCommit = (boolean) args[0]; return null; }
                            case "setTransactionIsolation" -> { isolation = (int) args[0]; return null; }
                            case "commit" -> { commits.incrementAndGet(); return null; }
                            case "rollback" -> { rollbacks.incrementAndGet(); return null; }
                            case "close" -> { closes.incrementAndGet(); return null; }
                            case "isClosed" -> { return closes.get() > 0; }
                            default -> { return defaultValue(method.getReturnType()); }
                        }
                    });
        }

        private static Object defaultValue(Class<?> type) {
            if (!type.isPrimitive() || type == void.class) return null;
            if (type == boolean.class) return false;
            if (type == byte.class) return (byte) 0;
            if (type == short.class) return (short) 0;
            if (type == int.class) return 0;
            if (type == long.class) return 0L;
            if (type == float.class) return 0f;
            if (type == double.class) return 0d;
            if (type == char.class) return '\\0';
            return null;
        }
    }
}
