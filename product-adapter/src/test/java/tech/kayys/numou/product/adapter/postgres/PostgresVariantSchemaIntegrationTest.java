package tech.kayys.numou.product.adapter.postgres;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Opt-in PostgreSQL contract tests for migrations V1-V5.
 *
 * Set NUMOU_PRODUCT_PG_URL (and optionally NUMOU_PRODUCT_PG_USER /
 * NUMOU_PRODUCT_PG_PASSWORD) and provide the PostgreSQL JDBC driver on the
 * test runtime classpath. Each test class uses a private schema.
 */
class PostgresVariantSchemaIntegrationTest {
    private static final String URL = System.getenv("NUMOU_PRODUCT_PG_URL");
    private static final String USER = System.getenv().getOrDefault("NUMOU_PRODUCT_PG_USER", "");
    private static final String PASSWORD = System.getenv().getOrDefault("NUMOU_PRODUCT_PG_PASSWORD", "");
    private static final String SCHEMA = "numou_product_it_" + UUID.randomUUID().toString().replace("-", "");
    private static boolean enabled;

    @BeforeAll
    static void migrateIsolatedSchema() throws Exception {
        enabled = URL != null && !URL.isBlank();
        org.junit.jupiter.api.Assumptions.assumeTrue(enabled,
                "Set NUMOU_PRODUCT_PG_URL to run PostgreSQL integration tests");
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA " + SCHEMA);
            statement.execute("SET search_path TO " + SCHEMA);
            for (String migration : List.of(
                    "V1__product_claims_and_outbox.sql",
                    "V2__product_and_sku_aggregates.sql",
                    "V3__product_variants.sql",
                    "V4__variant_code_case_insensitive_uniqueness.sql",
                    "V5__product_variant_optimistic_locking.sql")) {
                executeScript(connection, migration);
            }
        }
    }

    @AfterAll
    static void dropIsolatedSchema() throws Exception {
        if (!enabled) return;
        try (Connection connection = connect(); Statement statement = connection.createStatement()) {
            statement.execute("DROP SCHEMA " + SCHEMA + " CASCADE");
        }
    }

    @Test
    void migrationsCreateTenantBoundVariantAndRevisionSchema() throws Exception {
        try (Connection connection = scopedConnection(); Statement statement = connection.createStatement()) {
            statement.execute("INSERT INTO numou_product(tenant_id,id,code,name,product_type,status) "
                    + "VALUES ('tenant-a','" + UUID.randomUUID() + "','P-1','Product','PHYSICAL','DRAFT')");
            assertTrue(statement.executeQuery(
                    "SELECT version FROM numou_product_variant WHERE false").next() == false);
        }
    }

    @Test
    void caseInsensitiveVariantCodeIsEnforcedByNamedIndex() throws Exception {
        UUID productId = insertProduct("tenant-a");
        try (Connection connection = scopedConnection(); Statement statement = connection.createStatement()) {
            statement.executeUpdate(variantInsert("tenant-a", UUID.randomUUID(), productId, "Blue"));
            SQLException failure = assertThrows(SQLException.class, () ->
                    statement.executeUpdate(variantInsert("tenant-a", UUID.randomUUID(), productId, "bLuE")));
            assertEquals("23505", failure.getSQLState());
            assertTrue(failure.getMessage().contains("uq_numou_product_variant_product_code_ci"),
                    "Expected the named case-insensitive unique index, got: " + failure.getMessage());
        }
    }

    @Test
    void optimisticRevisionAllowsOnlyOneWriterFromSameSnapshot() throws Exception {
        UUID productId = insertProduct("tenant-a");
        UUID variantId = UUID.randomUUID();
        try (Connection seed = scopedConnection(); Statement statement = seed.createStatement()) {
            statement.executeUpdate(variantInsert("tenant-a", variantId, productId, "Revision"));
        }

        try (Connection first = scopedConnection(); Connection second = scopedConnection()) {
            int firstRows = updateRevision(first, variantId, "First");
            int staleRows = updateRevision(second, variantId, "Second");
            assertEquals(1, firstRows);
            assertEquals(0, staleRows);
        }
    }

    @Test
    void concurrentDuplicateVariantCreatesHaveExactlyOneWinner() throws Exception {
        UUID productId = insertProduct("tenant-a");
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Boolean> first = executor.submit(() -> concurrentInsert(productId, ready, start));
            Future<Boolean> second = executor.submit(() -> concurrentInsert(productId, ready, start));
            ready.await();
            start.countDown();
            assertNotEquals(first.get(), second.get(), "Exactly one insert should win");
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void aggregateAttributesAndOutboxRollbackTogetherOnOneConnection() throws Exception {
        UUID productId = insertProduct("tenant-a");
        UUID variantId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        try (Connection connection = scopedConnection()) {
            connection.setAutoCommit(false);
            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate(variantInsert("tenant-a", variantId, productId, "Rollback"));
                statement.executeUpdate("INSERT INTO numou_product_variant_attribute "
                        + "(tenant_id,variant_id,attribute_code,attribute_value) "
                        + "VALUES ('tenant-a','" + variantId + "','COLOR','Red')");
                statement.executeUpdate("INSERT INTO numou_product_outbox "
                        + "(id,tenant_id,aggregate_type,aggregate_id,event_type,event_version,payload,occurred_at) "
                        + "VALUES ('" + eventId + "','tenant-a','ProductVariant','" + variantId
                        + "','VariantCreated',1,'{}'::jsonb,now())");
            }
            connection.rollback();
        }
        try (Connection connection = scopedConnection(); Statement statement = connection.createStatement()) {
            assertEquals(0, count(statement, "numou_product_variant", "id", variantId));
            assertEquals(0, count(statement, "numou_product_variant_attribute", "variant_id", variantId));
            assertEquals(0, count(statement, "numou_product_outbox", "id", eventId));
        }
    }

    private static boolean concurrentInsert(UUID productId, CountDownLatch ready, CountDownLatch start)
            throws Exception {
        try (Connection connection = scopedConnection()) {
            connection.setAutoCommit(false);
            ready.countDown();
            start.await();
            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate(variantInsert("tenant-a", UUID.randomUUID(), productId, "Concurrent"));
                connection.commit();
                return true;
            } catch (SQLException conflict) {
                connection.rollback();
                if ("23505".equals(conflict.getSQLState())) return false;
                throw conflict;
            }
        }
    }

    private static int updateRevision(Connection connection, UUID id, String name) throws SQLException {
        try (var statement = connection.prepareStatement(
                "UPDATE numou_product_variant SET name=?,version=version+1 "
                        + "WHERE tenant_id='tenant-a' AND id=? AND version=0")) {
            statement.setString(1, name);
            statement.setObject(2, id);
            return statement.executeUpdate();
        }
    }

    private static UUID insertProduct(String tenant) throws Exception {
        UUID id = UUID.randomUUID();
        try (Connection connection = scopedConnection(); var statement = connection.prepareStatement(
                "INSERT INTO numou_product(tenant_id,id,code,name,product_type,status) "
                        + "VALUES (?,?,'P-' || ?, 'Product','PHYSICAL','DRAFT')")) {
            statement.setString(1, tenant);
            statement.setObject(2, id);
            statement.setString(3, id.toString());
            statement.executeUpdate();
        }
        return id;
    }

    private static String variantInsert(String tenant, UUID id, UUID productId, String code) {
        return "INSERT INTO numou_product_variant(tenant_id,id,product_id,code,name,status) VALUES ('"
                + tenant + "','" + id + "','" + productId + "','" + code + "','Variant','DRAFT')";
    }

    private static int count(Statement statement, String table, String column, UUID id) throws SQLException {
        try (var rs = statement.executeQuery(
                "SELECT count(*) FROM " + table + " WHERE " + column + "='" + id + "'")) {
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

    private static void executeScript(Connection connection, String resource) throws Exception {
        try (var stream = PostgresVariantSchemaIntegrationTest.class.getResourceAsStream(
                "/db/postgresql/" + resource)) {
            assertNotNull(stream, "Missing migration resource " + resource);
            String sql = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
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
}
