package com.example.fundtransfer.application.port.in;

import com.example.fundtransfer.domain.AccountId;
import com.example.fundtransfer.domain.Money;
import com.example.fundtransfer.domain.RequestId;
import com.example.fundtransfer.domain.TransferId;
import java.time.Instant;

public record TransferResult(TransferId transferId, RequestId requestId, AccountId sourceAccountId,
        AccountId destinationAccountId, Money amount, Instant executedAt) {
}
