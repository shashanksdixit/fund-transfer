package com.example.fundtransfer.adapter.out.persistence;

import com.example.fundtransfer.domain.Currency;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/**
 * Persistence model of an accepted transfer. The request id is unique (D25): of two simultaneous requests with the
 * same request id, only one can be stored.
 * <p>
 * The id is assigned, so {@link #isNew()} tells Spring Data to persist (insert, failing on an existing id)
 * instead of merge (silently overwriting the row). isNew is cleared once the entity is stored ({@link PostPersist})
 * or read ({@link PostLoad}), so a saved or loaded instance can be merged or deleted.
 */
@Entity
@Table(name = "transfer",
        uniqueConstraints = @UniqueConstraint(name = TransferJpaEntity.UNIQUE_REQUEST_ID, columnNames = "request_id"))
class TransferJpaEntity implements Persistable<UUID> {

    static final String UNIQUE_REQUEST_ID = "uk_transfer_request_id";

    @Id
    private UUID id;

    @Column(nullable = false)
    private String requestId;

    @Column(nullable = false)
    private String sourceAccountId;

    @Column(nullable = false)
    private String destinationAccountId;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Currency currency;

    @Column(nullable = false)
    private Instant executedAt;

    @Transient
    private boolean isNew = true;

    protected TransferJpaEntity() {
    }

    TransferJpaEntity(UUID id, String requestId, String sourceAccountId, String destinationAccountId,
            BigDecimal amount, Currency currency, Instant executedAt) {
        this.id = id;
        this.requestId = requestId;
        this.sourceAccountId = sourceAccountId;
        this.destinationAccountId = destinationAccountId;
        this.amount = amount;
        this.currency = currency;
        this.executedAt = executedAt;
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        isNew = false;
    }

    String getRequestId() {
        return requestId;
    }

    String getSourceAccountId() {
        return sourceAccountId;
    }

    String getDestinationAccountId() {
        return destinationAccountId;
    }

    BigDecimal getAmount() {
        return amount;
    }

    Currency getCurrency() {
        return currency;
    }

    Instant getExecutedAt() {
        return executedAt;
    }
}
