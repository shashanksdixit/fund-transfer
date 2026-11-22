package com.example.fundtransfer.adapter.out.persistence;

import com.example.fundtransfer.application.port.out.DuplicateRequestIdException;
import com.example.fundtransfer.application.port.out.TransferRepository;
import com.example.fundtransfer.domain.AccountId;
import com.example.fundtransfer.domain.BusinessDay;
import com.example.fundtransfer.domain.Currency;
import com.example.fundtransfer.domain.Money;
import com.example.fundtransfer.domain.RequestId;
import com.example.fundtransfer.domain.Transfer;
import com.example.fundtransfer.domain.TransferId;
import java.math.BigDecimal;
import java.util.Locale;
import java.util.Optional;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Implements the {@link TransferRepository} out port with Spring Data JPA, mapping between domain and JPA entity.
 */
public class TransferPersistenceAdapter implements TransferRepository {

    private static final int MONEY_SCALE = 2;

    private final SpringDataTransferRepository jpaRepository;

    TransferPersistenceAdapter(SpringDataTransferRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    /**
     * D25: flushed at once, so a request id stored meanwhile by a simultaneous request fails here, as the port's
     * {@link DuplicateRequestIdException}. Every other integrity violation propagates unchanged.
     */
    @Override
    public void save(Transfer transfer) {
        try {
            jpaRepository.saveAndFlush(toEntity(transfer));
        } catch (DataIntegrityViolationException e) {
            if (violatesUniqueRequestId(e)) {
                throw new DuplicateRequestIdException(e);
            }
            throw e;
        }
    }

    /** H2 reports the constraint name in upper case, possibly with an index suffix. */
    private static boolean violatesUniqueRequestId(DataIntegrityViolationException e) {
        return e.getCause() instanceof ConstraintViolationException violation
                && violation.getConstraintName() != null
                && violation.getConstraintName().toLowerCase(Locale.ROOT)
                        .contains(TransferJpaEntity.UNIQUE_REQUEST_ID);
    }

    private static TransferJpaEntity toEntity(Transfer transfer) {
        return new TransferJpaEntity(
                transfer.id().value(),
                transfer.requestId().value(),
                transfer.source().value(),
                transfer.destination().value(),
                transfer.amount().amount(),
                transfer.amount().currency(),
                transfer.executedAt());
    }

    /** The query sums [start, end), the same bounds as {@link BusinessDay#contains}. COALESCE gives 0 with scale 0. */
    @Override
    public Money totalSentOn(AccountId source, BusinessDay day, Currency currency) {
        BigDecimal total = jpaRepository.sumSentBetween(source.value(), currency, day.start(), day.end());
        return new Money(total.setScale(MONEY_SCALE), currency);
    }

    @Override
    public Optional<Transfer> findByRequestId(RequestId requestId) {
        return jpaRepository.findByRequestId(requestId.value()).map(TransferPersistenceAdapter::toDomain);
    }

    private static Transfer toDomain(TransferJpaEntity entity) {
        return new Transfer(
                new TransferId(entity.getId()),
                new RequestId(entity.getRequestId()),
                new AccountId(entity.getSourceAccountId()),
                new AccountId(entity.getDestinationAccountId()),
                new Money(entity.getAmount(), entity.getCurrency()),
                entity.getExecutedAt());
    }
}
