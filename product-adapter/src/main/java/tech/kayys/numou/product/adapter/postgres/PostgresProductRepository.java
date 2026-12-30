package tech.kayys.numou.product.adapter.postgres;

import tech.kayys.numou.product.domain.identifier.ProductIdentifier;
import tech.kayys.numou.product.domain.identifier.ProductIdentifierScope;
import tech.kayys.numou.product.domain.identifier.ProductIdentifierType;
import tech.kayys.numou.product.domain.product.Product;
import tech.kayys.numou.product.domain.product.ProductId;
import tech.kayys.numou.product.domain.product.ProductStatus;
import tech.kayys.numou.product.domain.product.ProductType;
import tech.kayys.numou.product.spi.port.ProductRepository;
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

/** Tenant-bound PostgreSQL Product repository using a caller-owned transaction connection. */
public final class PostgresProductRepository implements ProductRepository {
    private final Connection connection;
    private final String tenantId;
    private final ProductTransactionSynchronization synchronization;

    public PostgresProductRepository(Connection connection, String tenantId,
            ProductTransactionSynchronization synchronization) {
        this.connection = Objects.requireNonNull(connection, "connection cannot be null");
        this.tenantId = requireTenant(tenantId);
        this.synchronization = Objects.requireNonNull(synchronization, "synchronization cannot be null");
    }

    @Override
    public CompletionStage<Product> save(Product product) {
        return call(() -> {
            Objects.requireNonNull(product, "product cannot be null");
            boolean insert = !product.isPersisted();
            String sql = insert ? """
                    INSERT INTO numou_product
                    (tenant_id,id,code,name,description,product_type,status,version,updated_at)
                    VALUES (?,?,?,?,?,?,?,0,now())
                    """ : """
                    UPDATE numou_product SET code=?,name=?,description=?,product_type=?,
                    status=?,version=version+1,updated_at=now()
                    WHERE tenant_id=? AND id=? AND version=?
                    """;
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                if (insert) {
                    ps.setString(1, tenantId);
                    ps.setObject(2, product.id().value());
                    ps.setString(3, product.code());
                    ps.setString(4, product.name());
                    ps.setString(5, product.description());
                    ps.setString(6, product.type().name());
                    ps.setString(7, product.status().name());
                } else {
                    ps.setString(1, product.code());
                    ps.setString(2, product.name());
                    ps.setString(3, product.description());
                    ps.setString(4, product.type().name());
                    ps.setString(5, product.status().name());
                    ps.setString(6, tenantId);
                    ps.setObject(7, product.id().value());
                    ps.setLong(8, product.persistenceVersion());
                }
                if (ps.executeUpdate() != 1) {
                    throw new ProductAggregateConcurrentModificationException(
                            "Product", product.id().toString(), product.persistenceVersion());
                }
            }
            try (PreparedStatement delete = connection.prepareStatement(
                    "DELETE FROM numou_product_identifier WHERE tenant_id=? AND product_id=?")) {
                delete.setString(1, tenantId);
                delete.setObject(2, product.id().value());
                delete.executeUpdate();
            }
            String identifierSql = """
                    INSERT INTO numou_product_identifier
                    (tenant_id,product_id,identifier_type,identifier_value,identifier_scope)
                    VALUES (?,?,?,?,?)
                    """;
            try (PreparedStatement ps = connection.prepareStatement(identifierSql)) {
                for (ProductIdentifier identifier : product.identifiers()) {
                    ps.setString(1, tenantId);
                    ps.setObject(2, product.id().value());
                    ps.setString(3, identifier.type().name());
                    ps.setString(4, identifier.value());
                    ps.setString(5, identifier.scope().name());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            synchronization.afterCommit(insert ? product::markPersistedInsert : product::markPersistedUpdate);
            return product;
        });
    }

    @Override
    public CompletionStage<Optional<Product>> findById(ProductId id) {
        return call(() -> {
            Objects.requireNonNull(id, "id cannot be null");
            String sql = """
                    SELECT id,code,name,description,product_type,status,version
                    FROM numou_product WHERE tenant_id=? AND id=?
                    """;
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setString(1, tenantId);
                ps.setObject(2, id.value());
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(readProduct(rs)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public CompletionStage<Optional<Product>> findByCode(String code) {
        return call(() -> {
            String sql = """
                    SELECT id,code,name,description,product_type,status,version
                    FROM numou_product WHERE tenant_id=? AND code=?
                    ORDER BY id LIMIT 1
                    """;
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setString(1, tenantId);
                ps.setString(2, Objects.requireNonNull(code, "code cannot be null").trim());
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(readProduct(rs)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public CompletionStage<Boolean> existsByCode(String code) {
        return call(() -> exists("SELECT 1 FROM numou_product WHERE tenant_id=? AND code=?", code));
    }

    @Override
    public CompletionStage<Boolean> existsById(ProductId id) {
        return call(() -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT 1 FROM numou_product WHERE tenant_id=? AND id=?")) {
                ps.setString(1, tenantId);
                ps.setObject(2, Objects.requireNonNull(id, "id cannot be null").value());
                try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
            }
        });
    }

    @Override
    public CompletionStage<Void> delete(Product product) {
        return deleteById(Objects.requireNonNull(product, "product cannot be null").id());
    }

    @Override
    public CompletionStage<Void> deleteById(ProductId id) {
        return call(() -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "DELETE FROM numou_product WHERE tenant_id=? AND id=?")) {
                ps.setString(1, tenantId);
                ps.setObject(2, Objects.requireNonNull(id, "id cannot be null").value());
                ps.executeUpdate();
            }
            return null;
        });
    }

    private boolean exists(String sql, String code) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, tenantId);
            ps.setString(2, Objects.requireNonNull(code, "code cannot be null").trim());
            try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
        }
    }

    private Product readProduct(ResultSet rs) throws SQLException {
        ProductId id = ProductId.of(rs.getObject("id", java.util.UUID.class));
        List<ProductIdentifier> identifiers = new ArrayList<>();
        String sql = """
                SELECT identifier_type,identifier_value,identifier_scope
                FROM numou_product_identifier WHERE tenant_id=? AND product_id=?
                ORDER BY identifier_type,identifier_value
                """;
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, tenantId);
            ps.setObject(2, id.value());
            try (ResultSet rows = ps.executeQuery()) {
                while (rows.next()) {
                    identifiers.add(new ProductIdentifier(
                            ProductIdentifierType.valueOf(rows.getString(1)),
                            rows.getString(2),
                            ProductIdentifierScope.valueOf(rows.getString(3))));
                }
            }
        }
        return Product.reconstitute(id, rs.getString("code"), rs.getString("name"),
                rs.getString("description"), ProductType.valueOf(rs.getString("product_type")),
                ProductStatus.valueOf(rs.getString("status")), identifiers, rs.getLong("version"));
    }

    private static String requireTenant(String tenantId) {
        if (tenantId == null || tenantId.isBlank()) throw new IllegalArgumentException("tenantId cannot be blank");
        return tenantId.trim();
    }

    private static <T> CompletionStage<T> call(SqlSupplier<T> supplier) {
        try { return CompletableFuture.completedFuture(supplier.get()); }
        catch (Throwable failure) { return CompletableFuture.failedFuture(failure); }
    }

    @FunctionalInterface private interface SqlSupplier<T> { T get() throws SQLException; }
}
