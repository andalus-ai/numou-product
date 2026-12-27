package tech.kayys.numou.product.adapter.postgres;

import tech.kayys.numou.product.domain.product.ProductId;
import tech.kayys.numou.product.domain.variant.ProductVariant;
import tech.kayys.numou.product.domain.variant.ProductVariantId;
import tech.kayys.numou.product.domain.variant.VariantAttribute;
import tech.kayys.numou.product.domain.variant.VariantStatus;
import tech.kayys.numou.product.spi.port.ProductVariantRepository;
import tech.kayys.numou.product.spi.exception.ProductVariantConcurrentModificationException;
import tech.kayys.numou.product.spi.exception.ProductVariantCodeAlreadyExistsException;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

/** Tenant-bound ProductVariant repository using the caller's transaction connection. */
public final class PostgresProductVariantRepository implements ProductVariantRepository {
    private final Connection connection;
    private final String tenantId;

    public PostgresProductVariantRepository(Connection connection, String tenantId) {
        this.connection = Objects.requireNonNull(connection, "connection cannot be null");
        if (tenantId == null || tenantId.isBlank()) {
            throw new IllegalArgumentException("tenantId cannot be blank");
        }
        this.tenantId = tenantId.trim();
    }

    @Override
    public CompletionStage<ProductVariant> save(ProductVariant variant) {
        return call(() -> {
            Objects.requireNonNull(variant, "variant cannot be null");
            try {
                boolean inserting = !variant.isPersisted();
                if (inserting) {
                    String insert = """
                            INSERT INTO numou_product_variant
                            (tenant_id,id,product_id,code,name,status,version,updated_at)
                            VALUES (?,?,?,?,?,?,0,now())
                            """;
                    try (PreparedStatement ps = connection.prepareStatement(insert)) {
                        ps.setString(1, tenantId);
                        ps.setObject(2, variant.id().value());
                        ps.setObject(3, variant.productId().value());
                        ps.setString(4, variant.code());
                        ps.setString(5, variant.name());
                        ps.setString(6, variant.status().name());
                        ps.executeUpdate();
                    }
                } else {
                    String update = """
                            UPDATE numou_product_variant
                            SET product_id=?,code=?,name=?,status=?,version=version+1,updated_at=now()
                            WHERE tenant_id=? AND id=? AND version=?
                            """;
                    try (PreparedStatement ps = connection.prepareStatement(update)) {
                        ps.setObject(1, variant.productId().value());
                        ps.setString(2, variant.code());
                        ps.setString(3, variant.name());
                        ps.setString(4, variant.status().name());
                        ps.setString(5, tenantId);
                        ps.setObject(6, variant.id().value());
                        ps.setLong(7, variant.version());
                        if (ps.executeUpdate() != 1) {
                            throw new ProductVariantConcurrentModificationException(
                                    "Product variant was changed or removed by another transaction");
                        }
                    }
                }
                try (PreparedStatement ps = connection.prepareStatement(
                        "DELETE FROM numou_product_variant_attribute WHERE tenant_id=? AND variant_id=?")) {
                    ps.setString(1, tenantId);
                    ps.setObject(2, variant.id().value());
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = connection.prepareStatement("""
                        INSERT INTO numou_product_variant_attribute
                        (tenant_id,variant_id,attribute_code,attribute_value)
                        VALUES (?,?,?,?)
                        """)) {
                    for (VariantAttribute attribute : variant.attributes()) {
                        ps.setString(1, tenantId);
                        ps.setObject(2, variant.id().value());
                        ps.setString(3, attribute.code());
                        ps.setString(4, attribute.value());
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
                if (inserting) {
                    variant.markPersistedInsert();
                } else {
                    variant.markPersistedUpdate();
                }
                return variant;
            } catch (SQLException failure) {
                if (isVariantCodeConflict(failure)) {
                    throw new ProductVariantCodeAlreadyExistsException(
                            "Variant code already exists for this Product", failure);
                }
                throw failure;
            }
        });
    }

    private static boolean isVariantCodeConflict(SQLException failure) {
        for (SQLException current = failure; current != null; current = current.getNextException()) {
            if ("23505".equals(current.getSQLState())
                    && "uq_numou_product_variant_product_code_ci".equals(current.getMessage() == null
                    ? "" : extractConstraintName(current.getMessage()))) {
                return true;
            }
        }
        return false;
    }

    private static String extractConstraintName(String message) {
        String marker = "constraint \"";
        int start = message.indexOf(marker);
        if (start < 0) return "";
        start += marker.length();
        int end = message.indexOf('"', start);
        return end < 0 ? "" : message.substring(start, end);
    }

    @Override
    public CompletionStage<Optional<ProductVariant>> findById(ProductVariantId id) {
        return call(() -> {
            String sql = """
                    SELECT id,product_id,code,name,status,version
                    FROM numou_product_variant WHERE tenant_id=? AND id=?
                    """;
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setString(1, tenantId);
                ps.setObject(2, Objects.requireNonNull(id, "id cannot be null").value());
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next() ? Optional.of(readVariant(rs)) : Optional.empty();
                }
            }
        });
    }

    @Override
    public CompletionStage<List<ProductVariant>> findByProductId(ProductId productId) {
        return call(() -> {
            List<ProductVariant> variants = new ArrayList<>();
            try (PreparedStatement ps = connection.prepareStatement("""
                    SELECT id,product_id,code,name,status,version FROM numou_product_variant
                    WHERE tenant_id=? AND product_id=? ORDER BY code,id
                    """)) {
                ps.setString(1, tenantId);
                ps.setObject(2, Objects.requireNonNull(productId, "productId cannot be null").value());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) variants.add(readVariant(rs));
                }
            }
            return List.copyOf(variants);
        });
    }

    @Override
    public CompletionStage<Boolean> existsById(ProductVariantId id) {
        return call(() -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT 1 FROM numou_product_variant WHERE tenant_id=? AND id=?")) {
                ps.setString(1, tenantId);
                ps.setObject(2, Objects.requireNonNull(id, "id cannot be null").value());
                try (ResultSet rs = ps.executeQuery()) { return rs.next(); }
            }
        });
    }

    @Override
    public CompletionStage<Void> delete(ProductVariant variant) {
        return deleteById(Objects.requireNonNull(variant, "variant cannot be null").id());
    }

    @Override
    public CompletionStage<Void> deleteById(ProductVariantId id) {
        return call(() -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "DELETE FROM numou_product_variant WHERE tenant_id=? AND id=?")) {
                ps.setString(1, tenantId);
                ps.setObject(2, Objects.requireNonNull(id, "id cannot be null").value());
                ps.executeUpdate();
            }
            return null;
        });
    }

    private ProductVariant readVariant(ResultSet rs) throws SQLException {
        ProductVariantId id = ProductVariantId.of(rs.getObject("id", UUID.class));
        List<VariantAttribute> attributes = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement("""
                SELECT attribute_code,attribute_value
                FROM numou_product_variant_attribute
                WHERE tenant_id=? AND variant_id=? ORDER BY attribute_code
                """)) {
            ps.setString(1, tenantId);
            ps.setObject(2, id.value());
            try (ResultSet rows = ps.executeQuery()) {
                while (rows.next()) {
                    attributes.add(new VariantAttribute(rows.getString(1), rows.getString(2)));
                }
            }
        }
        return ProductVariant.reconstitute(
                id,
                ProductId.of(rs.getObject("product_id", UUID.class)),
                rs.getString("code"),
                rs.getString("name"),
                VariantStatus.valueOf(rs.getString("status")),
                attributes,
                rs.getLong("version"));
    }

    @FunctionalInterface
    private interface SqlSupplier<T> { T get() throws SQLException; }

    private static <T> CompletionStage<T> call(SqlSupplier<T> supplier) {
        try {
            return CompletableFuture.completedFuture(supplier.get());
        } catch (Throwable failure) {
            return CompletableFuture.failedFuture(failure);
        }
    }
}
