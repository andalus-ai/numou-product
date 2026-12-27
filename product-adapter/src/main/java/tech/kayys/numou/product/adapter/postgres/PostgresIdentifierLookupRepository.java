package tech.kayys.numou.product.adapter.postgres;

import tech.kayys.numou.product.domain.identifier.ProductIdentifierScope;
import tech.kayys.numou.product.spi.port.IdentifierLookupRepository;
import tech.kayys.numou.product.spi.port.IdentifierOwnerReference;
import tech.kayys.numou.product.spi.port.IdentifierOwnerType;
import tech.kayys.numou.product.spi.port.IdentifierUniquenessKey;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/**
 * Read adapter for the existing Product and SKU identifier claim tables.
 * It does not create a second identifier registry and does not load aggregates.
 */
public final class PostgresIdentifierLookupRepository implements IdentifierLookupRepository {
    private static final String LOOKUP_SQL = """
            SELECT 'PRODUCT' AS owner_type, product_id AS owner_id
              FROM product_identifier_claim
             WHERE scope = ? AND tenant_key = ? AND issuer_key = ?
               AND identifier_type = ? AND normalized_value = ?
            UNION ALL
            SELECT 'SKU' AS owner_type, sku_id AS owner_id
              FROM sku_identifier_claim
             WHERE scope = ? AND tenant_key = ? AND issuer_key = ?
               AND identifier_type = ? AND normalized_value = ?
            ORDER BY owner_type, owner_id
            """;

    private final Connection connection;

    public PostgresIdentifierLookupRepository(Connection connection) {
        this.connection = Objects.requireNonNull(connection, "connection cannot be null");
    }

    @Override
    public CompletionStage<List<IdentifierOwnerReference>> findOwners(IdentifierUniquenessKey key) {
        Objects.requireNonNull(key, "key cannot be null");
        try (PreparedStatement statement = connection.prepareStatement(LOOKUP_SQL)) {
            bind(statement, 1, key);
            bind(statement, 6, key);
            try (ResultSet rows = statement.executeQuery()) {
                List<IdentifierOwnerReference> owners = new ArrayList<>();
                while (rows.next()) {
                    owners.add(new IdentifierOwnerReference(
                            IdentifierOwnerType.valueOf(rows.getString("owner_type")),
                            rows.getObject("owner_id", java.util.UUID.class)));
                }
                return CompletableFuture.completedFuture(List.copyOf(owners));
            }
        } catch (SQLException | RuntimeException failure) {
            return CompletableFuture.failedFuture(failure);
        }
    }

    private static void bind(PreparedStatement statement, int offset, IdentifierUniquenessKey key)
            throws SQLException {
        statement.setString(offset, key.scope().name());
        statement.setString(offset + 1, key.scope() == ProductIdentifierScope.GLOBAL
                ? "" : valueOrEmpty(key.tenantId()));
        statement.setString(offset + 2,
                key.scope() == ProductIdentifierScope.GLOBAL || key.scope() == ProductIdentifierScope.TENANT
                        ? "" : valueOrEmpty(key.issuerId()));
        statement.setString(offset + 3, key.identifierType());
        statement.setString(offset + 4, key.normalizedValue());
    }

    private static String valueOrEmpty(String value) {
        return value == null ? "" : value;
    }
}
