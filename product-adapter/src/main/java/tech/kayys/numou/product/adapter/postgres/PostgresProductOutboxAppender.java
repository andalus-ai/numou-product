package tech.kayys.numou.product.adapter.postgres;
import tech.kayys.numou.foundation.domain.event.DomainEvent;
import tech.kayys.numou.product.spi.port.ProductExecutionContext;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Objects;
/** Appends versioned event records using the active Product write connection. */
public final class PostgresProductOutboxAppender {
    private static final String INSERT_SQL = """
            INSERT INTO numou_product_outbox
            (id,tenant_id,aggregate_type,aggregate_id,event_type,event_version,payload,occurred_at)
            VALUES (?,?,?,?,?,?,CAST(? AS jsonb),?)
            """;
    private final Connection connection;
    private final ProductExecutionContext context;
    private final ProductOutboxEventMapper mapper;
    public PostgresProductOutboxAppender(Connection connection, ProductExecutionContext context, ProductOutboxEventMapper mapper) {
        this.connection = Objects.requireNonNull(connection, "connection cannot be null");
        this.context = Objects.requireNonNull(context, "context cannot be null");
        this.mapper = Objects.requireNonNull(mapper, "mapper cannot be null");
    }
    /** Inserts all events in the caller-owned transaction; failures abort that transaction. */
    public void append(List<DomainEvent> events) throws SQLException {
        Objects.requireNonNull(events, "events cannot be null");
        if (events.isEmpty()) return;
        try (PreparedStatement statement = connection.prepareStatement(INSERT_SQL)) {
            for (DomainEvent event : events) {
                Objects.requireNonNull(event, "events cannot contain null");
                ProductOutboxEventDescriptor descriptor = Objects.requireNonNull(mapper.describe(event), "event mapper returned null descriptor");
                statement.setObject(1, Objects.requireNonNull(event.eventId(), "eventId cannot be null"));
                statement.setString(2, context.tenantId());
                statement.setString(3, descriptor.aggregateType());
                statement.setObject(4, descriptor.aggregateId());
                statement.setString(5, requireText(event.eventType(), "eventType"));
                statement.setInt(6, descriptor.eventVersion());
                statement.setString(7, descriptor.payloadJson());
                statement.setTimestamp(8, Timestamp.from(Objects.requireNonNull(event.occurredAt(), "occurredAt cannot be null")));
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }
    private static String requireText(String value, String name) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(name + " cannot be blank");
        return value.trim();
    }
}
