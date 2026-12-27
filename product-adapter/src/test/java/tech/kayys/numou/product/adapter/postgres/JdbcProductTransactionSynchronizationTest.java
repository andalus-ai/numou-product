package tech.kayys.numou.product.adapter.postgres;

import org.junit.jupiter.api.Test;
import java.util.ArrayList;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class JdbcProductTransactionSynchronizationTest {
    @Test void runsCommitCallbacksOnceInRegistrationOrder() {
        JdbcProductTransactionSynchronization sync = new JdbcProductTransactionSynchronization();
        List<Integer> order = new ArrayList<>();
        sync.afterCommit(() -> order.add(1));
        sync.afterCommit(() -> order.add(2));
        sync.afterRollback(() -> fail("rollback callback must not run"));
        sync.committed();
        assertEquals(List.of(1, 2), order);
        assertThrows(IllegalStateException.class, () -> sync.afterCommit(() -> {}));
        assertThrows(IllegalStateException.class, sync::committed);
    }

    @Test void runsRollbackCallbacksAndDoesNotRunCommitCallbacks() {
        JdbcProductTransactionSynchronization sync = new JdbcProductTransactionSynchronization();
        List<Integer> order = new ArrayList<>();
        sync.afterCommit(() -> fail("commit callback must not run"));
        sync.afterRollback(() -> order.add(1));
        sync.afterRollback(() -> order.add(2));
        sync.rolledBack();
        sync.rolledBack();
        assertEquals(List.of(1, 2), order);
        assertThrows(IllegalStateException.class, () -> sync.afterRollback(() -> {}));
    }

    @Test void attemptsAllCallbacksAndReportsCallbackFailures() {
        JdbcProductTransactionSynchronization sync = new JdbcProductTransactionSynchronization();
        List<Integer> order = new ArrayList<>();
        sync.afterCommit(() -> { order.add(1); throw new IllegalArgumentException("callback"); });
        sync.afterCommit(() -> order.add(2));
        IllegalStateException failure = assertThrows(IllegalStateException.class, sync::committed);
        assertEquals(List.of(1, 2), order);
        assertEquals(1, failure.getSuppressed().length);
    }
}
