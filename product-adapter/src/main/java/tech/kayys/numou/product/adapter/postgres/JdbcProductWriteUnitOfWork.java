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

/**
 * JDBC transaction owner for Product write operations.
 *
 * <p>The supplied session factory must bind all persistence capabilities to
 * the connection passed to it. This class owns connection acquisition,
 * transaction begin, commit/rollback and close; it does not implement the
 * aggregate repositories or outbox serialization itself.</p>
 *
 * <p>JDBC work is blocking. Invoke this unit of work from a bounded blocking
 * worker, never an event-loop thread. A single transaction/session must not be
 * used concurrently: compose repository calls sequentially and do not launch
 * parallel operations against its connection.</p>
 */
public final class JdbcProductWriteUnitOfWork implements ProductWriteUnitOfWork {

    private final DataSource dataSource;
    private final JdbcProductWriteSessionFactory sessionFactory;

    public JdbcProductWriteUnitOfWork(
            DataSource dataSource,
            JdbcProductWriteSessionFactory sessionFactory) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource cannot be null");
        this.sessionFactory = Objects.requireNonNull(sessionFactory, "sessionFactory cannot be null");
    }

    @Override
    public <T> CompletionStage<T> execute(
            ProductExecutionContext context,
            Function<ProductWriteSession, CompletionStage<T>> work) {
        Objects.requireNonNull(context, "context cannot be null");
        Objects.requireNonNull(work, "work cannot be null");

        Connection opened = null;
        final ProductWriteSession session;
        try {
            opened = dataSource.getConnection();
            if (opened == null) {
                throw new SQLException("DataSource returned a null connection");
            }
            opened.setAutoCommit(false);
            opened.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            session = Objects.requireNonNull(
                    sessionFactory.create(opened, context),
                    "sessionFactory returned a null session");
        } catch (Throwable failure) {
            return failedAfterClosing(opened, failure);
        }
        final Connection connection = opened;

        final CompletionStage<T> operation;
        try {
            operation = Objects.requireNonNull(
                    work.apply(session), "Product write work returned a null stage");
        } catch (Throwable failure) {
            return finish(connection, null, failure);
        }

        CompletableFuture<T> result = new CompletableFuture<>();
        AtomicBoolean finished = new AtomicBoolean();
        operation.whenComplete((value, failure) -> {
            if (!finished.compareAndSet(false, true)) {
                return;
            }
            completeTransaction(connection, value, failure, result);
        });
        return result;
    }

    private <T> CompletionStage<T> finish(
            Connection connection, T value, Throwable failure) {
        CompletableFuture<T> result = new CompletableFuture<>();
        completeTransaction(connection, value, failure, result);
        return result;
    }

    private <T> void completeTransaction(
            Connection connection,
            T value,
            Throwable operationFailure,
            CompletableFuture<T> result) {
        Throwable failure = unwrap(operationFailure);
        try {
            if (failure == null) {
                connection.commit();
            } else {
                rollback(connection, failure);
            }
        } catch (Throwable transactionFailure) {
            if (failure == null) {
                failure = transactionFailure;
                rollback(connection, failure);
            } else {
                failure.addSuppressed(transactionFailure);
            }
        } finally {
            try {
                connection.close();
            } catch (Throwable closeFailure) {
                if (failure == null) {
                    failure = closeFailure;
                } else {
                    failure.addSuppressed(closeFailure);
                }
            }
        }

        if (failure == null) {
            result.complete(value);
        } else {
            result.completeExceptionally(failure);
        }
    }

    private static void rollback(Connection connection, Throwable originalFailure) {
        try {
            connection.rollback();
        } catch (Throwable rollbackFailure) {
            originalFailure.addSuppressed(rollbackFailure);
        }
    }

    private <T> CompletionStage<T> failedAfterClosing(Connection connection, Throwable failure) {
        if (connection != null) {
            rollback(connection, failure);
            try {
                connection.close();
            } catch (Throwable closeFailure) {
                failure.addSuppressed(closeFailure);
            }
        }
        return CompletableFuture.failedFuture(failure);
    }

    private static Throwable unwrap(Throwable failure) {
        if (failure instanceof CompletionException && failure.getCause() != null) {
            return failure.getCause();
        }
        return failure;
    }
}
