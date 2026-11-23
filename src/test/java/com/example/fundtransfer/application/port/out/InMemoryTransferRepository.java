package com.example.fundtransfer.application.port.out;

import com.example.fundtransfer.domain.AccountId;
import com.example.fundtransfer.domain.BusinessDay;
import com.example.fundtransfer.domain.Currency;
import com.example.fundtransfer.domain.Money;
import com.example.fundtransfer.domain.RequestId;
import com.example.fundtransfer.domain.Transfer;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * In-memory fake of {@link TransferRepository} for service tests; verified by {@link InMemoryTransferRepositoryTest}.
 */
public class InMemoryTransferRepository implements TransferRepository {

    private final List<Transfer> transfers = new ArrayList<>();

    /**
     * Known difference from the JPA adapter, not pinned by the contract: a transfer that collides on both its
     * transfer id and its request id fails here as {@link DuplicateRequestIdException} (the request id is checked
     * first), while H2 reports whichever constraint it hits first. Unreachable in practice: every attempt gets a
     * fresh UUID, so a transfer id never collides together with a D25 request id race.
     */
    @Override
    public void save(Transfer transfer) {
        if (findByRequestId(transfer.requestId()).isPresent()) {
            throw new DuplicateRequestIdException();
        }
        if (transfers.stream().anyMatch(stored -> stored.id().equals(transfer.id()))) {
            throw new IllegalStateException("a transfer with this transfer id is already stored");
        }
        transfers.add(transfer);
    }

    @Override
    public Money totalSentOn(AccountId source, BusinessDay day, Currency currency) {
        return transfers.stream()
                .filter(transfer -> transfer.source().equals(source))
                .filter(transfer -> day.contains(transfer.executedAt()))
                .filter(transfer -> transfer.amount().currency() == currency)
                .map(Transfer::amount)
                .reduce(new Money(new BigDecimal("0.00"), currency), Money::plus);
    }

    @Override
    public Optional<Transfer> findByRequestId(RequestId requestId) {
        return transfers.stream()
                .filter(transfer -> transfer.requestId().equals(requestId))
                .findFirst();
    }
}
