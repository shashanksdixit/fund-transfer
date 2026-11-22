package com.example.fundtransfer.application.port.out;

import com.example.fundtransfer.domain.AccountId;
import com.example.fundtransfer.domain.BusinessDay;
import com.example.fundtransfer.domain.Currency;
import com.example.fundtransfer.domain.Money;
import com.example.fundtransfer.domain.RequestId;
import com.example.fundtransfer.domain.Transfer;
import java.util.Optional;

/** Stores accepted transfers. */
public interface TransferRepository {

    void save(Transfer transfer);

    /** R6: the total of transfers sent from {@code source} during {@code day}; zero when there are none. */
    Money totalSentOn(AccountId source, BusinessDay day, Currency currency);

    /** R8, D12: the accepted transfer with this request id, looked up across the whole bank. */
    Optional<Transfer> findByRequestId(RequestId requestId);
}
