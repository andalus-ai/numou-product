package tech.kayys.numou.product.adapter.postgres;

import tech.kayys.numou.product.domain.product.ProductId;
import tech.kayys.numou.product.domain.sku.Sku;
import tech.kayys.numou.product.domain.sku.SkuId;
import tech.kayys.numou.product.domain.sku.SkuIdentifier;
import tech.kayys.numou.product.domain.sku.SkuIdentifierType;
import tech.kayys.numou.product.domain.sku.SkuStatus;
import tech.kayys.numou.product.domain.variant.ProductVariantId;
import tech.kayys.numou.product.spi.port.SkuRepository;
import tech.kayys.numou.product.spi.port.ProductTransactionSynchronization;
import tech.kayys.numou.product.spi.exception.ProductAggregateConcurrentModificationException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/** Tenant-bound PostgreSQL SKU repository using a caller-owned transaction connection. */
public final class PostgresSkuRepository implements SkuRepository {
    private final Connection connection;
    private final String tenantId;
    private final ProductTransactionSynchronization synchronization;

    public PostgresSkuRepository(Connection connection, String tenantId,
            ProductTransactionSynchronization synchronization) {
        this.connection = Objects.requireNonNull(connection, "connection cannot be null");
        if (tenantId == null || tenantId.isBlank()) throw new IllegalArgumentException("tenantId cannot be blank");
        this.tenantId = tenantId.trim();
        this.synchronization = Objects.requireNonNull(synchronization, "synchronization cannot be null");
    }

    @Override
    public CompletionStage<Sku> save(Sku sku) {
        return call(() -> {
            Objects.requireNonNull(sku, "sku cannot be null");
            boolean insert = !sku.isPersisted();
            String sql = insert ? """
                    INSERT INTO numou_sku
                    (tenant_id,id,product_id,variant_id,code,name,status,version,updated_at)
                    VALUES (?,?,?,?,?,?,?,0,now())
                    """ : """
                    UPDATE numou_sku SET product_id=?,variant_id=?,code=?,name=?,
                    status=?,version=version+1,updated_at=now()
                    WHERE tenant_id=? AND id=? AND version=?
                    """;
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                if (insert) {
                    ps.setString(1, tenantId);
                    ps.setObject(2, sku.id().value());
                    ps.setObject(3, sku.productId().value());
                    if (sku.variantId() == null) ps.setObject(4, null);
                    else ps.setObject(4, sku.variantId().value());
                    ps.setString(5, sku.code());
                    ps.setString(6, sku.name());
                    ps.setString(7, sku.status().name());
                } else {
                    ps.setObject(1, sku.productId().value());
                    if (sku.variantId() == null) ps.setObject(2, null);
                    else ps.setObject(2, sku.variantId().value());
                    ps.setString(3, sku.code());
                    ps.setString(4, sku.name());
                    ps.setString(5, sku.status().name());
                    ps.setString(6, tenantId);
                    ps.setObject(7, sku.id().value());
                    ps.setLong(8, sku.persistenceVersion());
                }
                if (ps.executeUpdate() != 1) {
                    throw new ProductAggregateConcurrentModificationException(
                            "SKU", sku.id().toString(), sku.persistenceVersion());
                }
            }
            try (PreparedStatement delete = connection.prepareStatement(
                    "DELETE FROM numou_sku_identifier WHERE tenant_id=? AND sku_id=?")) {
                delete.setString(1, tenantId);
                delete.setObject(2, sku.id().value());
                delete.executeUpdate();
            }
            try (PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO numou_sku_identifier
                    (tenant_id,sku_id,identifier_type,identifier_value) VALUES (?,?,?,?)
                    """)) {
                for (SkuIdentifier identifier : sku.identifiers()) {
                    ps.setString(1, tenantId);
                    ps.setObject(2, sku.id().value());
                    ps.setString(3, identifier.type().name());
                    ps.setString(4, identifier.value());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            synchronization.afterCommit(insert ? sku::markPersistedInsert : sku::markPersistedUpdate);
            return sku;
        });
    }

    @Override
    public CompletionStage<Optional<Sku>> findById(SkuId id) {
        return call(() -> {
            String sql = """
                    SELECT id,product_id,variant_id,code,name,status,version
                    FROM numou_sku WHERE tenant_id=? AND id=?
                    """;
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setString(1, tenantId);
                ps.setObject(2, Objects.requireNonNull(id, "id cannot be null").value());
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(readSku(rs)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public CompletionStage<Optional<Sku>> findByCode(String code) {
        return call(() -> {
            String sql = """
                    SELECT id,product_id,variant_id,code,name,status,version
                    FROM numou_sku WHERE tenant_id=? AND code=? ORDER BY id LIMIT 1
                    """;
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setString(1, tenantId);
                ps.setString(2, Objects.requireNonNull(code, "code cannot be null").trim());
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(readSku(rs)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public CompletionStage<Boolean> existsByCode(String code) {
        return call(() -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT 1 FROM numou_sku WHERE tenant_id=? AND code=?")) {
                ps.setString(1, tenantId);
                ps.setString(2, Objects.requireNonNull(code, "code cannot be null").trim());
                try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
            }
        });
    }

    @Override
    public CompletionStage<List<Sku>> findByProductId(ProductId productId) {
        return call(() -> {
            List<Sku> skus = new ArrayList<>();
            try (PreparedStatement ps = connection.prepareStatement("""
                    SELECT id,product_id,variant_id,code,name,status,version FROM numou_sku
                    WHERE tenant_id=? AND product_id=? ORDER BY id
                    """)) {
                ps.setString(1, tenantId);
                ps.setObject(2, Objects.requireNonNull(productId, "productId cannot be null").value());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) skus.add(readSku(rs));
                }
            }
            return List.copyOf(skus);
        });
    }

    @Override
    public CompletionStage<Boolean> existsById(SkuId id) {
        return call(() -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT 1 FROM numou_sku WHERE tenant_id=? AND id=?")) {
                ps.setString(1, tenantId);
                ps.setObject(2, Objects.requireNonNull(id, "id cannot be null").value());
                try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
            }
        });
    }

    @Override
    public CompletionStage<Void> delete(Sku sku) {
        return deleteById(Objects.requireNonNull(sku, "sku cannot be null").id());
    }

    @Override
    public CompletionStage<Void> deleteById(SkuId id) {
        return call(() -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "DELETE FROM numou_sku WHERE tenant_id=? AND id=?")) {
                ps.setString(1, tenantId);
                ps.setObject(2, Objects.requireNonNull(id, "id cannot be null").value());
                ps.executeUpdate();
            }
            return null;
        });
    }

    private Sku readSku(ResultSet rs) throws SQLException {
        SkuId id = SkuId.of(rs.getObject("id", java.util.UUID.class));
        java.util.UUID variantUuid = rs.getObject("variant_id", java.util.UUID.class);
        List<SkuIdentifier> identifiers = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement("""
                SELECT identifier_type,identifier_value FROM numou_sku_identifier
                WHERE tenant_id=? AND sku_id=? ORDER BY identifier_type,identifier_value
                """)) {
            ps.setString(1, tenantId);
            ps.setObject(2, id.value());
            try (ResultSet rows = ps.executeQuery()) {
                while (rows.next()) identifiers.add(new SkuIdentifier(
                        SkuIdentifierType.valueOf(rows.getString(1)), rows.getString(2)));
            }
        }
        return Sku.reconstitute(id,
                ProductId.of(rs.getObject("product_id", java.util.UUID.class)),
                variantUuid == null ? null : ProductVariantId.of(variantUuid),
                rs.getString("code"), rs.getString("name"),
                SkuStatus.valueOf(rs.getString("status")), identifiers, rs.getLong("version"));
    }

    @FunctionalInterface private interface SqlSupplier<T> { T get() throws SQLException; }
    private static <T> CompletionStage<T> call(SqlSupplier<T> supplier) {
        try { return CompletableFuture.completedFuture(supplier.get()); }
        catch (Throwable failure) { return CompletableFuture.failedFuture(failure); }
    }
}
