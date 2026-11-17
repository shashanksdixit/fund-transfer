package com.example.fundtransfer.application.port.in;

import com.example.fundtransfer.domain.AccountId;
import com.example.fundtransfer.domain.Money;
import com.example.fundtransfer.domain.RequestId;

public record TransferFundsCommand(RequestId requestId, AccountId sourceAccountId, AccountId destinationAccountId,
        Money amount) {
}
