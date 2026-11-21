package com.example.fundtransfer.adapter.out.persistence;

import com.example.fundtransfer.application.port.out.TransferRepository;
import com.example.fundtransfer.domain.AccountId;
import com.example.fundtransfer.domain.BusinessDay;
import com.example.fundtransfer.domain.Currency;
import com.example.fundtransfer.domain.Money;
import com.example.fundtransfer.domain.Transfer;
import java.math.BigDecimal;

/**
 * Implements the {@link TransferRepository} out port with Spring Data JPA, mapping between domain and JPA entity.
 */
public class TransferPersistenceAdapter implements TransferRepository {

    private static final int MONEY_SCALE = 2;

    private final SpringDataTransferRepository jpaRepository;

    TransferPersistenceAdapter(SpringDataTransferRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public void save(Transfer transfer) {
        jpaRepository.save(new TransferJpaEntity(
                transfer.id().value(),
                transfer.requestId().value(),
                transfer.source().value(),
                transfer.destination().value(),
                transfer.amount().amount(),
                transfer.amount().currency(),
                transfer.executedAt()));
    }

    /** The query sums [start, end), the same bounds as {@link BusinessDay#contains}. COALESCE gives 0 with scale 0. */
    @Override
    public Money totalSentOn(AccountId source, BusinessDay day, Currency currency) {
        BigDecimal total = jpaRepository.sumSentBetween(source.value(), currency, day.start(), day.end());
        return new Money(total.setScale(MONEY_SCALE), currency);
    }
}
