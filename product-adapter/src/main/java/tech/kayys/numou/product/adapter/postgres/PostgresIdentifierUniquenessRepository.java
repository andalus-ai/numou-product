package tech.kayys.numou.product.adapter.postgres;

import tech.kayys.numou.product.domain.product.ProductId;
import tech.kayys.numou.product.domain.sku.SkuId;
import tech.kayys.numou.product.spi.port.IdentifierUniquenessKey;
import tech.kayys.numou.product.spi.port.IdentifierUniquenessRepository;
import tech.kayys.numou.product.spi.port.TenantScopedCodeKey;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;

/**
 * PostgreSQL uniqueness adapter bound to a caller-owned JDBC connection.
 *
 * <p>The connection must belong to the active Product write transaction and
 * use READ COMMITTED isolation. This adapter never opens, commits, rolls back,
 * or closes the connection. The enclosing transaction owner is responsible
 * for all of those operations, ensuring claims commit with aggregate writes
 * and outbox append.</p>
 *
 * <p>Use one instance per transaction/session; do not share it across threads.</p>
 */
public final class PostgresIdentifierUniquenessRepository
        implements IdentifierUniquenessRepository {

    private final Connection connection;

    public PostgresIdentifierUniquenessRepository(Connection connection) {
        if (connection == null) {
            throw new IllegalArgumentException("Connection cannot be null");
        }
        this.connection = connection;
    }

    @Override
    public CompletionStage<Boolean> existsProductIdentifier(IdentifierUniquenessKey key) {
        return completed(() -> existsIdentifier("product_identifier_claim", key));
    }

    @Override
    public CompletionStage<Boolean> existsSkuIdentifier(IdentifierUniquenessKey key) {
        return completed(() -> existsIdentifier("sku_identifier_claim", key));
    }

    @Override
    public CompletionStage<Boolean> claimProductIdentifier(IdentifierUniquenessKey key, ProductId owner) {
        return completed(() -> claimIdentifier("product_identifier_claim", "product_id", key, owner.value()));
    }

    @Override
    public CompletionStage<Boolean> releaseProductIdentifier(IdentifierUniquenessKey key, ProductId owner) {
        return completed(() -> releaseIdentifier("product_identifier_claim", "product_id", key, owner.value()));
    }

    @Override
    public CompletionStage<Boolean> claimSkuIdentifier(IdentifierUniquenessKey key, SkuId owner) {
        return completed(() -> claimIdentifier("sku_identifier_claim", "sku_id", key, owner.value()));
    }

    @Override
    public CompletionStage<Boolean> releaseSkuIdentifier(IdentifierUniquenessKey key, SkuId owner) {
        return completed(() -> releaseIdentifier("sku_identifier_claim", "sku_id", key, owner.value()));
    }

    @Override
    public CompletionStage<Boolean> claimProductCode(TenantScopedCodeKey key, ProductId owner) {
        return completed(() -> claimCode("product_code_claim", "product_id", key, owner.value()));
    }

    @Override
    public CompletionStage<Boolean> releaseProductCode(TenantScopedCodeKey key, ProductId owner) {
        return completed(() -> releaseCode("product_code_claim", "product_id", key, owner.value()));
    }

    @Override
    public CompletionStage<Boolean> claimSkuCode(TenantScopedCodeKey key, SkuId owner) {
        return completed(() -> claimCode("sku_code_claim", "sku_id", key, owner.value()));
    }

    @Override
    public CompletionStage<Boolean> releaseSkuCode(TenantScopedCodeKey key, SkuId owner) {
        return completed(() -> releaseCode("sku_code_claim", "sku_id", key, owner.value()));
    }

    private boolean existsIdentifier(String table, IdentifierUniquenessKey key) throws SQLException {
        String sql = "SELECT 1 FROM " + table
                + " WHERE scope = ? AND tenant_key = ? AND issuer_key = ?"
                + " AND identifier_type = ? AND normalized_value = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bindIdentifier(statement, key);
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    private boolean claimIdentifier(String table, String ownerColumn,
                                    IdentifierUniquenessKey key, UUID owner) throws SQLException {
        String insert = "INSERT INTO " + table
                + " (scope, tenant_key, issuer_key, identifier_type, normalized_value, " + ownerColumn + ")"
                + " VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT DO NOTHING";
        try (PreparedStatement statement = connection.prepareStatement(insert)) {
            bindIdentifier(statement, key);
            statement.setObject(6, owner);
            statement.executeUpdate();
        }
        String select = "SELECT " + ownerColumn + " FROM " + table
                + " WHERE scope = ? AND tenant_key = ? AND issuer_key = ?"
                + " AND identifier_type = ? AND normalized_value = ?";
        try (PreparedStatement statement = connection.prepareStatement(select)) {
            bindIdentifier(statement, key);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() && owner.equals(result.getObject(1, UUID.class));
            }
        }
    }

    private boolean releaseIdentifier(String table, String ownerColumn,
                                      IdentifierUniquenessKey key, UUID owner) throws SQLException {
        String sql = "DELETE FROM " + table
                + " WHERE scope = ? AND tenant_key = ? AND issuer_key = ?"
                + " AND identifier_type = ? AND normalized_value = ? AND " + ownerColumn + " = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bindIdentifier(statement, key);
            statement.setObject(6, owner);
            return statement.executeUpdate() == 1;
        }
    }

    private boolean claimCode(String table, String ownerColumn,
                              TenantScopedCodeKey key, UUID owner) throws SQLException {
        String insert = "INSERT INTO " + table
                + " (tenant_id, normalized_code, " + ownerColumn + ")"
                + " VALUES (?, ?, ?) ON CONFLICT DO NOTHING";
        try (PreparedStatement statement = connection.prepareStatement(insert)) {
            statement.setString(1, key.tenantId());
            statement.setString(2, key.normalizedCode());
            statement.setObject(3, owner);
            statement.executeUpdate();
        }
        String select = "SELECT " + ownerColumn + " FROM " + table
                + " WHERE tenant_id = ? AND normalized_code = ?";
        try (PreparedStatement statement = connection.prepareStatement(select)) {
            statement.setString(1, key.tenantId());
            statement.setString(2, key.normalizedCode());
            try (ResultSet result = statement.executeQuery()) {
                return result.next() && owner.equals(result.getObject(1, UUID.class));
            }
        }
    }

    private boolean releaseCode(String table, String ownerColumn,
                                TenantScopedCodeKey key, UUID owner) throws SQLException {
        String sql = "DELETE FROM " + table
                + " WHERE tenant_id = ? AND normalized_code = ? AND " + ownerColumn + " = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, key.tenantId());
            statement.setString(2, key.normalizedCode());
            statement.setObject(3, owner);
            return statement.executeUpdate() == 1;
        }
    }

    private static void bindIdentifier(PreparedStatement statement,
                                       IdentifierUniquenessKey key) throws SQLException {
        statement.setString(1, key.scope().name());
        statement.setString(2, key.scope() == tech.kayys.numou.product.domain.identifier.ProductIdentifierScope.GLOBAL
                ? "" : valueOrEmpty(key.tenantId()));
        statement.setString(3, key.scope() == tech.kayys.numou.product.domain.identifier.ProductIdentifierScope.GLOBAL
                || key.scope() == tech.kayys.numou.product.domain.identifier.ProductIdentifierScope.TENANT
                ? "" : valueOrEmpty(key.issuerId()));
        statement.setString(4, key.identifierType());
        statement.setString(5, key.normalizedValue());
    }

    private static String valueOrEmpty(String value) {
        return value == null ? "" : value;
    }

    private static CompletionStage<Boolean> completed(SqlBooleanOperation operation) {
        try {
            return CompletableFuture.completedFuture(operation.run());
        } catch (SQLException failure) {
            return CompletableFuture.failedFuture(new CompletionException(
                    "PostgreSQL uniqueness operation failed", failure));
        }
    }

    @FunctionalInterface
    private interface SqlBooleanOperation {
        boolean run() throws SQLException;
    }
}
