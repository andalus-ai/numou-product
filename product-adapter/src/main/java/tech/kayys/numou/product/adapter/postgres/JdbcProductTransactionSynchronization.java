package tech.kayys.numou.product.adapter.postgres;

import tech.kayys.numou.product.spi.port.ProductTransactionSynchronization;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Single-transaction callback registry; not thread-safe by design. */
final class JdbcProductTransactionSynchronization implements ProductTransactionSynchronization {
    private enum State { ACTIVE, COMMITTED, ROLLED_BACK }
    private State state = State.ACTIVE;
    private final List<Runnable> commits = new ArrayList<>();
    private final List<Runnable> rollbacks = new ArrayList<>();

    @Override public void afterCommit(Runnable callback) {
        ensureActive();
        commits.add(Objects.requireNonNull(callback, "callback cannot be null"));
    }

    @Override public void afterRollback(Runnable callback) {
        ensureActive();
        rollbacks.add(Objects.requireNonNull(callback, "callback cannot be null"));
    }

    void committed() {
        ensureActive();
        state = State.COMMITTED;
        runAll(commits);
        commits.clear();
        rollbacks.clear();
    }

    void rolledBack() {
        if (state != State.ACTIVE) return;
        state = State.ROLLED_BACK;
        runAll(rollbacks);
        commits.clear();
        rollbacks.clear();
    }

    private void ensureActive() {
        if (state != State.ACTIVE) {
            throw new IllegalStateException("Transaction synchronization is no longer active");
        }
    }

    private static void runAll(List<Runnable> callbacks) {
        RuntimeException failure = null;
        for (Runnable callback : callbacks) {
            try {
                callback.run();
            } catch (RuntimeException callbackFailure) {
                if (failure == null) failure = new IllegalStateException("Transaction synchronization callback failed");
                failure.addSuppressed(callbackFailure);
            }
        }
        if (failure != null) throw failure;
    }
}
