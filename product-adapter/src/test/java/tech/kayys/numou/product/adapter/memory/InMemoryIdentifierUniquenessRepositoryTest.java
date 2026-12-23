package tech.kayys.numou.product.adapter.memory;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.product.domain.identifier.ProductIdentifierScope;
import tech.kayys.numou.product.domain.product.ProductId;
import tech.kayys.numou.product.domain.sku.SkuId;
import tech.kayys.numou.product.spi.port.IdentifierUniquenessKey;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

import static org.junit.jupiter.api.Assertions.*;

class InMemoryIdentifierUniquenessRepositoryTest {

    private final InMemoryIdentifierUniquenessRepository repository =
            new InMemoryIdentifierUniquenessRepository();

    @Test
    void onlyOneDistinctProductCanClaimSameKeyConcurrently() throws Exception {
        var key = key(ProductIdentifierScope.GLOBAL, null, null);
        var pool = Executors.newFixedThreadPool(12);
        try {
            List<java.util.concurrent.Future<Boolean>> claims = new ArrayList<>();
            for (int i = 0; i < 48; i++) {
                ProductId owner = ProductId.generate();
                claims.add(pool.submit(() -> repository
                        .claimProductIdentifier(key, owner).toCompletableFuture().join()));
            }
            long winners = 0;
            for (var claim : claims) {
                if (claim.get()) winners++;
            }
            assertEquals(1, winners);
            assertTrue(repository.existsProductIdentifier(key).toCompletableFuture().join());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void claimIsIdempotentForSameOwnerAndReleaseIsOwnerSafe() {
        var key = key(ProductIdentifierScope.TENANT, "tenant-a", null);
        var owner = ProductId.generate();
        var other = ProductId.generate();

        assertTrue(repository.claimProductIdentifier(key, owner).toCompletableFuture().join());
        assertTrue(repository.claimProductIdentifier(key, owner).toCompletableFuture().join());
        assertFalse(repository.claimProductIdentifier(key, other).toCompletableFuture().join());
        assertFalse(repository.releaseProductIdentifier(key, other).toCompletableFuture().join());
        assertTrue(repository.existsProductIdentifier(key).toCompletableFuture().join());
        assertTrue(repository.releaseProductIdentifier(key, owner).toCompletableFuture().join());
        assertFalse(repository.existsProductIdentifier(key).toCompletableFuture().join());
    }

    @Test
    void productAndSkuIdentifiersUseSeparateNamespaces() {
        var key = key(ProductIdentifierScope.GLOBAL, null, null);
        assertTrue(repository.claimProductIdentifier(key, ProductId.generate()).toCompletableFuture().join());
        assertTrue(repository.claimSkuIdentifier(key, SkuId.generate()).toCompletableFuture().join());
    }

    @Test
    void tenantScopeAllowsSameValueInDifferentTenants() {
        var tenantA = key(ProductIdentifierScope.TENANT, "tenant-a", null);
        var tenantB = key(ProductIdentifierScope.TENANT, "tenant-b", null);
        assertTrue(repository.claimProductIdentifier(tenantA, ProductId.generate()).toCompletableFuture().join());
        assertTrue(repository.claimProductIdentifier(tenantB, ProductId.generate()).toCompletableFuture().join());
    }

    @Test
    void productAndSkuCodesAreTenantScopedAndOwnerSafe() {
        var key = new tech.kayys.numou.product.spi.port.TenantScopedCodeKey("tenant-a", "product-001");
        var otherTenant = new tech.kayys.numou.product.spi.port.TenantScopedCodeKey("tenant-b", "product-001");
        var owner = ProductId.generate();
        assertTrue(repository.claimProductCode(key, owner).toCompletableFuture().join());
        assertFalse(repository.claimProductCode(key, ProductId.generate()).toCompletableFuture().join());
        assertTrue(repository.claimProductCode(otherTenant, ProductId.generate()).toCompletableFuture().join());
        assertTrue(repository.claimSkuCode(key, SkuId.generate()).toCompletableFuture().join());
        assertFalse(repository.releaseProductCode(key, ProductId.generate()).toCompletableFuture().join());
        assertTrue(repository.releaseProductCode(key, owner).toCompletableFuture().join());
    }

    private static IdentifierUniquenessKey key(
            ProductIdentifierScope scope, String tenant, String issuer) {
        return new IdentifierUniquenessKey("GTIN", "00012345678905", scope, tenant, issuer);
    }
}
