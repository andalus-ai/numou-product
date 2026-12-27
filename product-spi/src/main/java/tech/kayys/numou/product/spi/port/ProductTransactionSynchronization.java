package tech.kayys.numou.product.spi.port;

/**
 * Transaction-scoped synchronization callbacks.
 *
 * <p>Callbacks are registered while the write transaction is active. They run
 * once, in registration order, after the database commit or rollback outcome
 * is known. This is infrastructure state synchronization, not domain events.</p>
 */
public interface ProductTransactionSynchronization {
    void afterCommit(Runnable callback);
    void afterRollback(Runnable callback);
}
