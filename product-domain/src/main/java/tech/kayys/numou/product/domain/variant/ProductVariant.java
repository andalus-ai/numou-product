package tech.kayys.numou.product.domain.variant;

import tech.kayys.numou.foundation.domain.entity.AbstractAggregateRoot;
import tech.kayys.numou.foundation.domain.exception.BusinessRuleViolation;
import tech.kayys.numou.foundation.domain.exception.InvalidStateException;
import tech.kayys.numou.product.domain.event.ProductVariantActivated;
import tech.kayys.numou.product.domain.event.ProductVariantArchived;
import tech.kayys.numou.product.domain.event.ProductVariantCreated;
import tech.kayys.numou.product.domain.event.ProductVariantAttributeChanged;
import tech.kayys.numou.product.domain.event.ProductVariantAttributeRemoved;
import tech.kayys.numou.product.domain.event.ProductVariantDiscontinued;
import tech.kayys.numou.product.domain.event.ProductVariantDetailsChanged;
import tech.kayys.numou.product.domain.product.ProductId;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * An independently identifiable version of a product (P1.0).
 *
 * The variant references its product by ID only and owns its own
 * lifecycle - a product can be ACTIVE while one variant is already
 * DISCONTINUED.
 */
public final class ProductVariant
        extends AbstractAggregateRoot<ProductVariantId> {

    private final ProductId productId;

    private String code;

    private String name;

    private final List<VariantAttribute> attributes = new ArrayList<>();

    private VariantStatus status;

    /** Persistence revision used to reject stale concurrent writes. */
    private long version;

    private boolean persisted;

    private ProductVariant(
            ProductVariantId id,
            ProductId productId,
            String code,
            String name
    ) {
        super(id);

        this.productId = Objects.requireNonNull(
                productId,
                "Product id cannot be null"
        );

        this.code = requireText(code, "Variant code");
        this.name = requireText(name, "Variant name");
        this.status = VariantStatus.DRAFT;
    }

    /** Rehydrates persisted state without raising a creation event. */
    public static ProductVariant reconstitute(
            ProductVariantId id,
            ProductId productId,
            String code,
            String name,
            VariantStatus status,
            List<VariantAttribute> attributes
    ) {
        return reconstitute(id, productId, code, name, status, attributes, 0L);
    }

    /** Rehydrates persisted state including its optimistic-lock revision. */
    public static ProductVariant reconstitute(
            ProductVariantId id,
            ProductId productId,
            String code,
            String name,
            VariantStatus status,
            List<VariantAttribute> attributes,
            long version
    ) {
        if (version < 0) {
            throw new IllegalArgumentException("version cannot be negative");
        }
        ProductVariant variant = new ProductVariant(id, productId, code, name);
        variant.status = Objects.requireNonNull(status, "status cannot be null");
        variant.attributes.addAll(List.copyOf(
                Objects.requireNonNull(attributes, "attributes cannot be null")));
        variant.version = version;
        variant.persisted = true;
        return variant;
    }

    public static ProductVariant create(
            ProductVariantId id,
            ProductId productId,
            String code,
            String name
    ) {
        ProductVariant variant = new ProductVariant(
                id,
                productId,
                code,
                name
        );

        variant.raise(
                new ProductVariantCreated(
                        UUID.randomUUID(),
                        Instant.now(),
                        id,
                        productId,
                        code,
                        name
                )
        );

        return variant;
    }

    /** Updates canonical variant identity while preserving its stable ID. */
    public void changeDetails(String newCode, String newName) {
        ensureMutable();
        String normalizedCode = requireText(newCode, "Variant code");
        String normalizedName = requireText(newName, "Variant name");
        if (normalizedCode.equals(code) && normalizedName.equals(name)) {
            return;
        }
        String previousCode = code;
        String previousName = name;
        code = normalizedCode;
        name = normalizedName;
        raise(new ProductVariantDetailsChanged(
                UUID.randomUUID(), Instant.now(), id(),
                previousCode, normalizedCode, previousName, normalizedName));
    }

    public void activate() {
        requireStatus(VariantStatus.DRAFT);

        status = VariantStatus.ACTIVE;

        raise(
                new ProductVariantActivated(
                        UUID.randomUUID(),
                        Instant.now(),
                        id(),
                        productId
                )
        );
    }

    public void discontinue() {
        requireStatus(VariantStatus.ACTIVE);

        status = VariantStatus.DISCONTINUED;

        raise(
                new ProductVariantDiscontinued(
                        UUID.randomUUID(),
                        Instant.now(),
                        id(),
                        productId
                )
        );
    }

    public void archive() {
        requireStatus(VariantStatus.DISCONTINUED);

        status = VariantStatus.ARCHIVED;

        raise(
                new ProductVariantArchived(
                        UUID.randomUUID(),
                        Instant.now(),
                        id(),
                        productId
                )
        );
    }

    /**
     * Sets or replaces one attribute by code. Attributes describe
     * what the variant IS - they are not a customer's temporary
     * configuration (that belongs to commerce configuration).
     */
    public void changeAttribute(String code, String value) {
        ensureMutable();

        String normalizedCode = requireText(code, "Attribute code");
        String normalizedValue = requireText(
                value,
                "Attribute value"
        );

        VariantAttribute previous = attributes.stream()
                .filter(existing -> existing.code().equals(normalizedCode))
                .findFirst()
                .orElse(null);

        if (previous != null && previous.value().equals(normalizedValue)) {
            return;
        }

        attributes.removeIf(existing ->
                existing.code().equals(normalizedCode));
        attributes.add(new VariantAttribute(normalizedCode, normalizedValue));

        raise(new ProductVariantAttributeChanged(
                UUID.randomUUID(),
                Instant.now(),
                id(),
                normalizedCode,
                previous == null ? null : previous.value(),
                normalizedValue
        ));
    }

    public void removeAttribute(String code) {
        ensureMutable();

        String normalizedCode = requireText(code, "Attribute code");

        VariantAttribute previous = attributes.stream()
                .filter(existing -> existing.code().equals(normalizedCode))
                .findFirst()
                .orElse(null);

        if (previous == null) {
            throw new BusinessRuleViolation(
                    "Variant attribute not found: " + normalizedCode
            );
        }

        attributes.remove(previous);
        raise(new ProductVariantAttributeRemoved(
                UUID.randomUUID(),
                Instant.now(),
                id(),
                normalizedCode,
                previous.value()
        ));
    }

    private void ensureMutable() {
        if (status == VariantStatus.ARCHIVED) {
            throw new InvalidStateException(
                    "Archived variant cannot be modified"
            );
        }
    }

    private void requireStatus(VariantStatus expected) {
        if (status != expected) {
            throw new InvalidStateException(
                    "Variant must be in " + expected
                            + " state but was " + status
            );
        }
    }

    private static String requireText(String value, String field) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(
                    field + " cannot be blank"
            );
        }

        return value.trim();
    }

    public ProductVariantId variantId() {
        return id();
    }

    public ProductId productId() {
        return productId;
    }

    public String code() {
        return code;
    }

    public String name() {
        return name;
    }

    public List<VariantAttribute> attributes() {
        return List.copyOf(attributes);
    }

    public VariantStatus status() {
        return status;
    }

    public long version() {
        return version;
    }

    public boolean isPersisted() {
        return persisted;
    }

    /** Marks a successful first insert at revision zero. */
    public void markPersistedInsert() {
        if (persisted) {
            throw new IllegalStateException("Variant is already persisted");
        }
        persisted = true;
    }

    /** Advances the revision after a successful conditional update. */
    public void markPersistedUpdate() {
        if (!persisted) {
            throw new IllegalStateException("Variant must be inserted before it is updated");
        }
        version = Math.addExact(version, 1L);
    }
}