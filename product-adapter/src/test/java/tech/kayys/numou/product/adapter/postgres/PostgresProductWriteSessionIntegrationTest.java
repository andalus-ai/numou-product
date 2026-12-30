package tech.kayys.numou.product.adapter.postgres;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Assumptions;
import tech.kayys.numou.foundation.domain.entity.AbstractAggregateRoot;
import tech.kayys.numou.foundation.domain.event.DomainEvent;
import tech.kayys.numou.product.domain.product.Product;
import tech.kayys.numou.product.domain.product.ProductId;
import tech.kayys.numou.product.domain.product.ProductType;
import tech.kayys.numou.product.domain.sku.Sku;
import tech.kayys.numou.product.domain.sku.SkuId;
import tech.kayys.numou.product.domain.variant.ProductVariant;
import tech.kayys.numou.product.domain.variant.ProductVariantId;
import tech.kayys.numou.product.spi.port.ProductExecutionContext;
import tech.kayys.numou.product.spi.port.ProductWriteSession;
import java.util.concurrent.CompletionStage;

import javax.sql.DataSource;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end tests for the production JDBC write-session composition.
 * Requires NUMOU_PRODUCT_PG_URL and a PostgreSQL JDBC driver on the test classpath.
 */
class PostgresProductWriteSessionIntegrationTest {
    private static final String URL = System.getenv("NUMOU_PRODUCT_PG_URL");
    private static final String USER = System.getenv().getOrDefault("NUMOU_PRODUCT_PG_USER", "");
    private static final String PASSWORD = System.getenv().getOrDefault("NUMOU_PRODUCT_PG_PASSWORD", "");
    private static final String SCHEMA = "numou_product_e2e_" + UUID.randomUUID().toString().replace("-", "");
    private static boolean enabled;

    @BeforeAll
    static void migrate() throws Exception {
        enabled = URL != null && !URL.isBlank();
        Assumptions.assumeTrue(enabled, "Set NUMOU_PRODUCT_PG_URL to run PostgreSQL integration tests");
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA " + SCHEMA);
            statement.execute("SET search_path TO " + SCHEMA);
            for (String migration : List.of(
                    "V1__product_claims_and_outbox.sql",
                    "V2__product_and_sku_aggregates.sql",
                    "V3__product_variants.sql",
                    "V4__variant_code_case_insensitive_uniqueness.sql",
                    "V5__product_variant_optimistic_locking.sql",
                    "V6__product_sku_optimistic_locking.sql")) {
                executeMigration(connection, migration);
            }
        }
    }

    @AfterAll
    static void cleanup() throws Exception {
        if (!enabled) return;
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("DROP SCHEMA " + SCHEMA + " CASCADE");
        }
    }

    @Test
    void productionSessionCommitsAggregateAttributesAndOutboxTogether() throws Exception {
        Product product = Product.create(ProductId.generate(), "E2E-1", "E2E Product", null, ProductType.PHYSICAL);
        ProductVariant variant = ProductVariant.create(
                ProductVariantId.generate(), product.id(), "E2E-1-BLUE", "Blue");
        variant.changeAttribute("COLOR", "Blue");

        var unitOfWork = unitOfWork(event -> new ProductOutboxEventDescriptor(
                event.eventType().contains("Variant") ? "ProductVariant" : "Product",
                event.eventType().contains("Variant") ? variant.id().value() : product.id().value(),
                1, "{}"));

        unitOfWork.execute(new ProductExecutionContext("tenant-e2e"), session ->
                session.products().save(product).thenCompose(saved ->
                        appendEvents(session, product).thenCompose(ignored ->
                                session.variants().save(variant).thenCompose(savedVariant ->
                                        appendEvents(session, variant)))))
                .toCompletableFuture().join();

        assertTrue(product.isPersisted());
        assertEquals(0L, product.persistenceVersion());
        assertTrue(product.isPersisted());
        assertEquals(0L, product.persistenceVersion());
        assertTrue(variant.isPersisted());
        assertEquals(0L, variant.version());
        try (Connection connection = scopedConnection(); Statement statement = connection.createStatement()) {
            assertEquals(1, count(statement, "numou_product", "id", product.id().value()));
            assertEquals(1, count(statement, "numou_product_variant", "id", variant.id().value()));
            assertEquals(1, count(statement, "numou_product_variant_attribute", "variant_id", variant.id().value()));
            assertEquals(3, count(statement, "numou_product_outbox", "tenant_id", "tenant-e2e"));
        }
    }

    @Test
    void productionUnitOfWorkRollsBackEarlierOutboxAndAggregatesWhenLaterAppendFails() throws Exception {
        Product product = Product.create(ProductId.generate(), "ROLLBACK-1", "Rollback Product", null, ProductType.PHYSICAL);
        Sku sku = Sku.create(SkuId.generate(), product.id(), null, "ROLLBACK-SKU-1", "Rollback SKU");
        ProductVariant variant = ProductVariant.create(
                ProductVariantId.generate(), product.id(), "ROLLBACK-1-BLUE", "Blue");
        variant.changeAttribute("COLOR", "Blue");

        var failingUnitOfWork = unitOfWork(event -> new ProductOutboxEventDescriptor(
                event.eventType().contains("Variant") ? "ProductVariant"
                        : event.eventType().contains("Sku") ? "Sku" : "Product",
                event.eventType().contains("Variant") ? variant.id().value()
                        : event.eventType().contains("Sku") ? sku.id().value() : product.id().value(),
                1, event.eventType().contains("Variant") ? "{invalid-json" : "{}"));

        assertThrows(Exception.class, () -> failingUnitOfWork.execute(
                new ProductExecutionContext("tenant-e2e"), session ->
                        session.products().save(product)
                                .thenCompose(saved -> appendEvents(session, product))
                                .thenCompose(ignored -> session.skus().save(sku))
                                .thenCompose(savedSku -> appendEvents(session, sku))
                                .thenCompose(ignored -> session.variants().save(variant))
                                .thenCompose(savedVariant -> appendEvents(session, variant)))
                .toCompletableFuture().join());

        assertFalse(product.isPersisted(), "rolled-back Product insert must not mark the aggregate persisted");
        assertEquals(0L, product.persistenceVersion());
        assertEquals(1, product.pendingDomainEvents().size(), "Product events must survive rollback");
        assertFalse(sku.isPersisted(), "rolled-back SKU insert must not mark the aggregate persisted");
        assertEquals(0L, sku.persistenceVersion());
        assertEquals(1, sku.pendingDomainEvents().size(), "SKU events must survive rollback");
        assertFalse(variant.isPersisted(), "rolled-back Variant insert must not mark the aggregate persisted");
        assertEquals(0L, variant.version());
        assertEquals(2, variant.pendingDomainEvents().size(), "Variant events must survive rollback");

        try (Connection connection = scopedConnection(); Statement statement = connection.createStatement()) {
            assertEquals(0, count(statement, "numou_product", "id", product.id().value()));
            assertEquals(0, count(statement, "numou_sku", "id", sku.id().value()));
            assertEquals(0, count(statement, "numou_product_variant", "id", variant.id().value()));
            assertEquals(0, count(statement, "numou_product_variant_attribute", "variant_id", variant.id().value()));
            assertEquals(0, count(statement, "numou_product_outbox", "tenant_id", "tenant-e2e"));
        }

        // Retry the same newly-created instances. Failed inserts did not advance their persistence markers.
        var retryUnitOfWork = unitOfWork(event -> new ProductOutboxEventDescriptor(
                event.eventType().contains("Variant") ? "ProductVariant"
                        : event.eventType().contains("Sku") ? "Sku" : "Product",
                event.eventType().contains("Variant") ? variant.id().value()
                        : event.eventType().contains("Sku") ? sku.id().value() : product.id().value(),
                1, "{}"));
        retryUnitOfWork.execute(new ProductExecutionContext("tenant-e2e"), session ->
                session.products().save(product)
                        .thenCompose(saved -> appendEvents(session, product))
                        .thenCompose(ignored -> session.skus().save(sku))
                        .thenCompose(savedSku -> appendEvents(session, sku))
                        .thenCompose(ignored -> session.variants().save(variant))
                        .thenCompose(savedVariant -> appendEvents(session, variant)))
                .toCompletableFuture().join();

        assertTrue(product.isPersisted());
        assertTrue(sku.isPersisted());
        assertTrue(variant.isPersisted());
        assertTrue(product.pendingDomainEvents().isEmpty());
        assertTrue(sku.pendingDomainEvents().isEmpty());
        assertTrue(variant.pendingDomainEvents().isEmpty());
        assertEquals(0L, product.persistenceVersion());
        assertEquals(0L, sku.persistenceVersion());
        assertEquals(0L, variant.version());

        try (Connection connection = scopedConnection(); Statement statement = connection.createStatement()) {
            assertEquals(1, count(statement, "numou_product", "id", product.id().value()));
            assertEquals(1, count(statement, "numou_sku", "id", sku.id().value()));
            assertEquals(1, count(statement, "numou_product_variant", "id", variant.id().value()));
            assertEquals(1, count(statement, "numou_product_variant_attribute", "variant_id", variant.id().value()));
            assertEquals(4, count(statement, "numou_product_outbox", "tenant_id", "tenant-e2e"));
        }
    }

    @Test
    void productAndSkuUpdatesRejectStaleAggregateRevisions() {
        Product product = Product.create(ProductId.generate(), "LOCK-1", "Lock Product", null, ProductType.PHYSICAL);
        Sku sku = Sku.create(SkuId.generate(), product.id(), null, "LOCK-SKU-1", "Lock SKU");
        var mapper = (ProductOutboxEventMapper) event -> new ProductOutboxEventDescriptor(
                "Product", product.id().value(), 1, "{}");
        var unit = unitOfWork(mapper);

        unit.execute(new ProductExecutionContext("tenant-e2e"), session ->
                session.products().save(product).thenCompose(ignored -> session.skus().save(sku)))
                .toCompletableFuture().join();
        assertTrue(product.isPersisted());
        assertTrue(sku.isPersisted());

        Product staleProduct = unit.execute(new ProductExecutionContext("tenant-e2e"),
                session -> session.products().findById(product.id()).thenApply(java.util.Optional::orElseThrow))
                .toCompletableFuture().join();
        Product currentProduct = unit.execute(new ProductExecutionContext("tenant-e2e"),
                session -> session.products().findById(product.id()).thenApply(java.util.Optional::orElseThrow))
                .toCompletableFuture().join();
        staleProduct.rename("Stale Product");
        currentProduct.rename("Current Product");
        unit.execute(new ProductExecutionContext("tenant-e2e"),
                session -> session.products().save(currentProduct))
                .toCompletableFuture().join();
        assertEquals(1L, currentProduct.persistenceVersion());
        assertThrows(Exception.class, () -> unit.execute(new ProductExecutionContext("tenant-e2e"),
                session -> session.products().save(staleProduct)).toCompletableFuture().join());

        Sku staleSku = unit.execute(new ProductExecutionContext("tenant-e2e"),
                session -> session.skus().findById(sku.id()).thenApply(java.util.Optional::orElseThrow))
                .toCompletableFuture().join();
        Sku currentSku = unit.execute(new ProductExecutionContext("tenant-e2e"),
                session -> session.skus().findById(sku.id()).thenApply(java.util.Optional::orElseThrow))
                .toCompletableFuture().join();
        staleSku.rename("Stale SKU");
        currentSku.rename("Current SKU");
        unit.execute(new ProductExecutionContext("tenant-e2e"),
                session -> session.skus().save(currentSku))
                .toCompletableFuture().join();
        assertEquals(1L, currentSku.persistenceVersion());
        assertThrows(Exception.class, () -> unit.execute(new ProductExecutionContext("tenant-e2e"),
                session -> session.skus().save(staleSku)).toCompletableFuture().join());
    }

    private static CompletionStage<Void> appendEvents(
            ProductWriteSession session, AbstractAggregateRoot<?> aggregate) {
        List<DomainEvent> snapshot = aggregate.pendingDomainEvents();
        if (snapshot.isEmpty()) return java.util.concurrent.CompletableFuture.completedFuture(null);
        return session.appendToOutbox(snapshot).thenRun(() ->
                session.synchronization().afterCommit(() -> aggregate.acknowledgeDomainEvents(snapshot)));
    }

    private static JdbcProductWriteUnitOfWork unitOfWork(ProductOutboxEventMapper mapper) {
        return new JdbcProductWriteUnitOfWork(new SchemaDataSource(), new PostgresJdbcProductWriteSessionFactory(mapper));
    }

    private static int count(Statement statement, String table, String column, Object value) throws SQLException {
        String escaped = String.valueOf(value).replace("'", "''");
        try (var rs = statement.executeQuery(
                "SELECT count(*) FROM " + table + " WHERE " + column + "='" + escaped + "'")) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private static Connection scopedConnection() throws SQLException {
        Connection connection = connect();
        try (Statement statement = connection.createStatement()) {
            statement.execute("SET search_path TO " + SCHEMA);
        }
        return connection;
    }

    private static Connection connect() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASSWORD);
    }

    private static void executeMigration(Connection connection, String resource) throws Exception {
        try (var stream = PostgresProductWriteSessionIntegrationTest.class.getResourceAsStream(
                "/db/postgresql/" + resource)) {
            assertNotNull(stream, "Missing migration " + resource);
            String sql = new String(stream.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            for (String command : sql.split(";")) {
                String executable = command.lines()
                        .filter(line -> !line.stripLeading().startsWith("--"))
                        .reduce("", (left, right) -> left + "\n" + right).trim();
                if (!executable.isEmpty()) {
                    try (Statement statement = connection.createStatement()) {
                        statement.execute(executable);
                    }
                }
            }
        }
    }

    private static final class SchemaDataSource implements DataSource {
        @Override public Connection getConnection() throws SQLException { return scopedConnection(); }
        @Override public Connection getConnection(String username, String password) throws SQLException {
            Connection connection = DriverManager.getConnection(URL, username, password);
            try (Statement statement = connection.createStatement()) {
                statement.execute("SET search_path TO " + SCHEMA);
            }
            return connection;
        }
        @Override public PrintWriter getLogWriter() { return null; }
        @Override public void setLogWriter(PrintWriter out) { }
        @Override public void setLoginTimeout(int seconds) { }
        @Override public int getLoginTimeout() { return 0; }
        @Override public Logger getParentLogger() { return Logger.getLogger("numou-product-test"); }
        @Override public <T> T unwrap(Class<T> iface) throws SQLException {
            if (iface.isInstance(this)) return iface.cast(this);
            throw new SQLException("Not a wrapper for " + iface);
        }
        @Override public boolean isWrapperFor(Class<?> iface) { return iface.isInstance(this); }
    }
}
