package com.example.fundtransfer.application.port.in;

import com.example.fundtransfer.domain.AccountId;
import com.example.fundtransfer.domain.Currency;
import com.example.fundtransfer.domain.RequestId;
import java.math.BigDecimal;

/**
 * The transfer request as received: the amount is raw input, checked by the use case (R1) via
 * {@link com.example.fundtransfer.domain.TransferAmount#of(BigDecimal, Currency)}.
 */
public record TransferFundsCommand(RequestId requestId, AccountId sourceAccountId, AccountId destinationAccountId,
        BigDecimal amount, Currency currency) {
}
