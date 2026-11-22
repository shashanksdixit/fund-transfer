package com.example.fundtransfer.acceptance.support;

import com.example.fundtransfer.application.port.out.TransferRepository;
import com.example.fundtransfer.domain.AccountId;
import com.example.fundtransfer.domain.BusinessDay;
import com.example.fundtransfer.domain.Currency;
import com.example.fundtransfer.domain.Money;
import com.example.fundtransfer.domain.RequestId;
import com.example.fundtransfer.domain.Transfer;
import java.util.Optional;

/**
 * T10 / A17 fault injection: delegates to the real transfer adapter, except that saving the transfer of
 * {@link #FAULT_REQUEST_ID} throws an unexpected {@link RuntimeException}. The failure happens after both accounts
 * were changed in the same transaction, so unchanged balances also prove the rollback.
 */
public class FaultInjectingTransferRepository implements TransferRepository {

    /** Matches A3's pattern, so the request passes the contract and reaches the use case. */
    public static final String FAULT_REQUEST_ID = "REQ-FAULT-0001";

    /** Internal detail that must never reach the response body (A17). */
    public static final String FAULT_MESSAGE = "injected fault: internal detail that must not leak";

    private final TransferRepository delegate;

    public FaultInjectingTransferRepository(TransferRepository delegate) {
        this.delegate = delegate;
    }

    @Override
    public void save(Transfer transfer) {
        if (transfer.requestId().value().equals(FAULT_REQUEST_ID)) {
            throw new RuntimeException(FAULT_MESSAGE);
        }
        delegate.save(transfer);
    }

    @Override
    public Money totalSentOn(AccountId source, BusinessDay day, Currency currency) {
        return delegate.totalSentOn(source, day, currency);
    }

    @Override
    public Optional<Transfer> findByRequestId(RequestId requestId) {
        return delegate.findByRequestId(requestId);
    }
}
