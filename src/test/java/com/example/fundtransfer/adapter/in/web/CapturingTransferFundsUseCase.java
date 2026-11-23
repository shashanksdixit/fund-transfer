package com.example.fundtransfer.adapter.in.web;

import com.example.fundtransfer.application.port.in.TransferFundsCommand;
import com.example.fundtransfer.application.port.in.TransferFundsUseCase;
import com.example.fundtransfer.application.port.in.TransferResult;
import com.example.fundtransfer.domain.AccountId;
import com.example.fundtransfer.domain.Currency;
import com.example.fundtransfer.domain.Money;
import com.example.fundtransfer.domain.RequestId;
import com.example.fundtransfer.domain.TransferId;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Fake use case for web slice tests: remembers the last command and answers with a preset result or exception.
 * Without a preset it answers with an accepted R7-E1 outcome, so a test that only inspects the command does not
 * end in an unexpected 500 (and an ERROR log) from a null result.
 */
class CapturingTransferFundsUseCase implements TransferFundsUseCase {

    private static final TransferResult DEFAULT_RESULT = new TransferResult(
            new TransferId(UUID.fromString("00000000-0000-4000-8000-000000000061")),
            new RequestId("REQ-0061"),
            new AccountId("ACC-1001"),
            new AccountId("ACC-2001"),
            new Money(new BigDecimal("1234.56"), Currency.INR),
            Instant.parse("2026-11-15T04:30:00Z"),
            false);

    private TransferFundsCommand lastCommand;
    private TransferResult result;
    private RuntimeException failure;

    /** The fake is a singleton bean of the slice context: forget everything between tests. */
    void reset() {
        lastCommand = null;
        result = DEFAULT_RESULT;
        failure = null;
    }

    void willReturn(TransferResult result) {
        this.result = result;
    }

    void willThrow(RuntimeException failure) {
        this.failure = failure;
    }

    TransferFundsCommand lastCommand() {
        return lastCommand;
    }

    @Override
    public TransferResult transfer(TransferFundsCommand command) {
        this.lastCommand = command;
        if (failure != null) {
            throw failure;
        }
        return result;
    }
}
