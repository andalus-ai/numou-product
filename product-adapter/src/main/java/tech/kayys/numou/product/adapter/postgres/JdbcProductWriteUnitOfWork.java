package tech.kayys.numou.product.adapter.postgres;

import tech.kayys.numou.product.spi.port.ProductExecutionContext;
import tech.kayys.numou.product.spi.port.ProductWriteSession;
import tech.kayys.numou.product.spi.port.ProductWriteUnitOfWork;
import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;

/** Owns one JDBC transaction and its commit/rollback synchronization lifecycle. */
public final class JdbcProductWriteUnitOfWork implements ProductWriteUnitOfWork {
    private final DataSource dataSource;
    private final JdbcProductWriteSessionFactory sessionFactory;

    public JdbcProductWriteUnitOfWork(DataSource dataSource, JdbcProductWriteSessionFactory sessionFactory) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource cannot be null");
        this.sessionFactory = Objects.requireNonNull(sessionFactory, "sessionFactory cannot be null");
    }

    @Override public <T> CompletionStage<T> execute(ProductExecutionContext context,
            Function<ProductWriteSession, CompletionStage<T>> work) {
        Objects.requireNonNull(context, "context cannot be null");
        Objects.requireNonNull(work, "work cannot be null");
        Connection connection = null;
        final ProductWriteSession session;
        final JdbcProductTransactionSynchronization synchronization;
        try {
            connection = dataSource.getConnection();
            if (connection == null) throw new SQLException("DataSource returned a null connection");
            connection.setAutoCommit(false);
            connection.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            session = Objects.requireNonNull(sessionFactory.create(connection, context),
                    "sessionFactory returned a null session");
            if (!(session.synchronization() instanceof JdbcProductTransactionSynchronization jdbcSync)) {
                throw new IllegalStateException("JDBC Product session must expose JDBC transaction synchronization");
            }
            synchronization = jdbcSync;
        } catch (Throwable failure) {
            return failedAfterClosing(connection, failure);
        }

        final CompletionStage<T> operation;
        try {
            operation = Objects.requireNonNull(work.apply(session), "Product write work returned a null stage");
        } catch (Throwable failure) {
            return finish(connection, synchronization, null, failure);
        }

        final Connection transactionConnection = connection;
        CompletableFuture<T> result = new CompletableFuture<>();
        AtomicBoolean finished = new AtomicBoolean();
        operation.whenComplete((value, failure) -> {
            if (finished.compareAndSet(false, true)) {
                completeTransaction(transactionConnection, synchronization, value, failure, result);
            }
        });
        return result;
    }

    private <T> CompletionStage<T> finish(Connection connection,
            JdbcProductTransactionSynchronization synchronization, T value, Throwable failure) {
        CompletableFuture<T> result = new CompletableFuture<>();
        completeTransaction(connection, synchronization, value, failure, result);
        return result;
    }

    private <T> void completeTransaction(Connection connection,
            JdbcProductTransactionSynchronization synchronization, T value,
            Throwable operationFailure, CompletableFuture<T> result) {
        Throwable failure = unwrap(operationFailure);
        boolean committed = false;
        try {
            if (failure == null) {
                connection.commit();
                committed = true;
                // Commit is durable now. Callback failure must never trigger rollback.
                synchronization.committed();
            } else {
                rollback(connection, failure);
                synchronization.rolledBack();
            }
        } catch (Throwable transactionFailure) {
            if (!committed) {
                if (failure == null) failure = transactionFailure;
                else failure.addSuppressed(transactionFailure);
                rollback(connection, failure);
                try { synchronization.rolledBack(); }
                catch (Throwable callbackFailure) { failure.addSuppressed(callbackFailure); }
            } else {
                failure = transactionFailure;
            }
        } finally {
            try { connection.close(); }
            catch (Throwable closeFailure) {
                if (failure == null) failure = closeFailure;
                else failure.addSuppressed(closeFailure);
            }
        }
        if (failure == null) result.complete(value);
        else result.completeExceptionally(failure);
    }

    private static void rollback(Connection connection, Throwable originalFailure) {
        try { connection.rollback(); }
        catch (Throwable rollbackFailure) { originalFailure.addSuppressed(rollbackFailure); }
    }

    private static <T> CompletionStage<T> failedAfterClosing(Connection connection, Throwable failure) {
        if (connection != null) {
            rollback(connection, failure);
            try { connection.close(); }
            catch (Throwable closeFailure) { failure.addSuppressed(closeFailure); }
        }
        return CompletableFuture.failedFuture(failure);
    }

    private static Throwable unwrap(Throwable failure) {
        if (failure instanceof CompletionException && failure.getCause() != null) return failure.getCause();
        return failure;
    }
}
